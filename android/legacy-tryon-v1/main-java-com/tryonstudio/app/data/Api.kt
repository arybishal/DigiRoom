package com.tryonstudio.app.data

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface StudioApi {
    @POST("auth/register") suspend fun register(@Body body: Map<String, String>): Response<AuthResponse>
    @POST("auth/login") suspend fun login(@Body body: Map<String, String>): Response<AuthResponse>
    @GET("me") suspend fun me(): Response<UserDto>
    @DELETE("me") suspend fun deleteMe(): Response<Unit>
    @GET("home") suspend fun home(): Response<HomeResponse>

    @GET("models") suspend fun models(): Response<JsonElement>
    @POST("models") suspend fun createModel(@Body body: Map<String, Any?>): Response<HumanModel>
    @GET("models/{id}") suspend fun model(@Path("id") id: String): Response<HumanModel>
    @PATCH("models/{id}") suspend fun updateModel(@Path("id") id: String, @Body body: Map<String, Any?>): Response<HumanModel>
    @DELETE("models/{id}") suspend fun deleteModel(@Path("id") id: String): Response<Unit>
    @Multipart @POST("models/{id}/images") suspend fun uploadModelImage(@Path("id") id: String, @Part file: MultipartBody.Part, @Part("kind") kind: okhttp3.RequestBody): Response<JsonElement>
    @DELETE("models/{id}/images/{imageId}") suspend fun deleteModelImage(@Path("id") id: String, @Path("imageId") imageId: String): Response<Unit>

    @GET("products") suspend fun products(): Response<JsonElement>
    @POST("products") suspend fun createProduct(@Body body: Map<String, Any?>): Response<Product>
    @GET("products/{id}") suspend fun product(@Path("id") id: String): Response<Product>
    @PATCH("products/{id}") suspend fun updateProduct(@Path("id") id: String, @Body body: Map<String, Any?>): Response<Product>
    @DELETE("products/{id}") suspend fun deleteProduct(@Path("id") id: String): Response<Unit>
    @Multipart @POST("products/{id}/images") suspend fun uploadProductImage(@Path("id") id: String, @Part file: MultipartBody.Part, @Part("kind") kind: okhttp3.RequestBody): Response<JsonElement>
    @DELETE("products/{id}/images/{imageId}") suspend fun deleteProductImage(@Path("id") id: String, @Path("imageId") imageId: String): Response<Unit>

    @GET("providers") suspend fun providers(): Response<JsonElement>
    @POST("providers/{slug}/credentials") suspend fun setCredential(@Path("slug") slug: String, @Body body: Map<String, String>): Response<JsonElement>
    @DELETE("providers/{slug}/credentials") suspend fun deleteCredential(@Path("slug") slug: String): Response<Unit>
    @POST("providers/{slug}/test") suspend fun testProvider(@Path("slug") slug: String): Response<JsonElement>
    @PUT("providers/{slug}/default-model") suspend fun setDefaultModel(@Path("slug") slug: String, @Body body: Map<String, String>): Response<JsonElement>
    @PATCH("providers/{slug}") suspend fun patchProvider(@Path("slug") slug: String, @Body body: Map<String, Boolean>): Response<JsonElement>

    @GET("projects") suspend fun projects(): Response<JsonElement>
    @POST("projects") suspend fun createProject(@Body body: Map<String, String?>): Response<Project>
    @DELETE("projects/{id}") suspend fun deleteProject(@Path("id") id: String): Response<Unit>

    @POST("generation-jobs") suspend fun createJob(@Body body: Map<String, Any?>): Response<Job>
    @GET("generation-jobs") suspend fun jobs(): Response<JsonElement>
    @GET("generation-jobs/{id}") suspend fun job(@Path("id") id: String): Response<Job>
    @POST("generation-jobs/{id}/cancel") suspend fun cancelJob(@Path("id") id: String): Response<Job>
    @POST("generation-jobs/{id}/regenerate") suspend fun regenerateJob(@Path("id") id: String): Response<Job>

    @GET("gallery") suspend fun gallery(): Response<JsonElement>
    @GET("usage") suspend fun usage(): Response<JsonElement>
    @GET("settings/preferences") suspend fun preferences(): Response<JsonElement>
    @PATCH("settings/preferences") suspend fun updatePreferences(@Body body: Map<String, Any?>): Response<JsonElement>
}

class ApiException(val code: String, override val message: String, val http: Int = 0) : Exception(message)

fun normalizeBaseUrl(raw: String): String {
    var u = raw.trim().ifBlank { "http://10.0.2.2:8000" }
    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
    u = u.trimEnd('/')
    if (!u.endsWith("/v1")) u += "/v1"
    return "$u/"
}
fun originOf(raw: String): String = normalizeBaseUrl(raw).removeSuffix("v1/").trimEnd('/')

/** Holds tokens in memory; SessionStore persists them. Refresh is done synchronously in the interceptor. */
class TokenHolder {
    @Volatile var access: String? = null
    @Volatile var refresh: String? = null
    var onTokensChanged: ((String, String) -> Unit)? = null
    var onAuthLost: (() -> Unit)? = null
}

object ApiFactory {
    fun create(baseUrlRaw: String, tokens: TokenHolder): StudioApi {
        val base = normalizeBaseUrl(baseUrlRaw)
        val plain = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
        val authInterceptor = Interceptor { chain ->
            var req = chain.request()
            val isAuthCall = req.url.encodedPath.contains("/auth/")
            tokens.access?.takeIf { it.isNotBlank() && !isAuthCall }?.let {
                req = req.newBuilder().header("Authorization", "Bearer $it").build()
            }
            var resp = chain.proceed(req)
            if (resp.code == 401 && !isAuthCall && !tokens.refresh.isNullOrBlank()) {
                val newAccess = refreshTokens(plain, base, tokens)
                if (newAccess != null) {
                    resp.close()
                    resp = chain.proceed(req.newBuilder().header("Authorization", "Bearer $newAccess").build())
                } else tokens.onAuthLost?.invoke()
            }
            resp
        }
        val client = plain.newBuilder().addInterceptor(authInterceptor).build()
        return Retrofit.Builder().baseUrl(base).client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(StudioApi::class.java)
    }

    private fun refreshTokens(client: OkHttpClient, base: String, tokens: TokenHolder): String? = try {
        val body = Gson().toJson(mapOf("refresh_token" to tokens.refresh))
            .toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(base + "auth/refresh").post(body).build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) null else {
                val parsed = Gson().fromJson(r.body?.string(), RefreshResponse::class.java)
                if (parsed.accessToken.isBlank()) null else {
                    tokens.access = parsed.accessToken
                    parsed.refreshToken?.takeIf { it.isNotBlank() }?.let { tokens.refresh = it }
                    tokens.onTokensChanged?.invoke(tokens.access!!, tokens.refresh ?: "")
                    parsed.accessToken
                }
            }
        }
    } catch (e: Exception) { null }
}

fun <T> Response<T>.unwrap(): T {
    if (isSuccessful) return body() ?: throw ApiException("empty", "Empty response from server", code())
    val raw = try { errorBody()?.string() } catch (e: Exception) { null }
    var code = "http_${code()}"; var msg = "Request failed (${code()})"
    try {
        val err = Gson().fromJson(raw, JsonObject::class.java)?.getAsJsonObject("error")
        err?.get("code")?.asString?.let { code = it }
        err?.get("message")?.asString?.let { msg = it }
    } catch (e: Exception) { if (!raw.isNullOrBlank() && raw.length < 300) msg = raw }
    throw ApiException(code, msg, code())
}
fun Response<Unit>.unwrapUnit() { if (!isSuccessful) unwrap() }

/** Accept either a bare JSON array or an object wrapping the list under a known key. */
fun <T> JsonElement.toList(gson: Gson, type: Class<T>, vararg keys: String): List<T> {
    val arr = when {
        isJsonArray -> asJsonArray
        isJsonObject -> keys.firstNotNullOfOrNull { k -> asJsonObject.get(k)?.takeIf { it.isJsonArray }?.asJsonArray }
            ?: asJsonObject.entrySet().firstOrNull { it.value.isJsonArray }?.value?.asJsonArray
        else -> null
    } ?: return emptyList()
    return arr.mapNotNull { try { gson.fromJson(it, type) } catch (e: Exception) { null } }
}
