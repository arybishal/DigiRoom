package com.tryonstudio.app.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

private val Context.dataStore by preferencesDataStore("session")

data class Session(
    val access: String = "", val refresh: String = "", val email: String = "",
    val displayName: String = "", val baseUrl: String = "http://10.0.2.2:8000",
    val lastModelId: String = "", val lastProductId: String = "",
    val lastProvider: String = "", val lastAiModel: String = "",
    val defaultQuality: String = "high", val defaultRatio: String = "3:4"
) { val loggedIn get() = access.isNotBlank() }

class SessionStore(private val context: Context) {
    private object K {
        val access = stringPreferencesKey("access"); val refresh = stringPreferencesKey("refresh")
        val email = stringPreferencesKey("email"); val name = stringPreferencesKey("name")
        val base = stringPreferencesKey("base_url"); val lm = stringPreferencesKey("last_model")
        val lp = stringPreferencesKey("last_product"); val lprov = stringPreferencesKey("last_provider")
        val lai = stringPreferencesKey("last_ai_model"); val dq = stringPreferencesKey("default_quality")
        val dr = stringPreferencesKey("default_ratio")
    }
    val session: Flow<Session> = context.dataStore.data.map { p ->
        Session(p[K.access] ?: "", p[K.refresh] ?: "", p[K.email] ?: "", p[K.name] ?: "",
            p[K.base] ?: "http://10.0.2.2:8000", p[K.lm] ?: "", p[K.lp] ?: "", p[K.lprov] ?: "",
            p[K.lai] ?: "", p[K.dq] ?: "high", p[K.dr] ?: "3:4")
    }
    suspend fun current(): Session = session.first()
    suspend fun saveAuth(access: String, refresh: String, email: String, name: String) =
        context.dataStore.edit { it[K.access] = access; it[K.refresh] = refresh; it[K.email] = email; it[K.name] = name }
    suspend fun saveTokens(access: String, refresh: String) =
        context.dataStore.edit { it[K.access] = access; if (refresh.isNotBlank()) it[K.refresh] = refresh }
    suspend fun clearAuth() = context.dataStore.edit { it.remove(K.access); it.remove(K.refresh) }
    suspend fun setBaseUrl(url: String) = context.dataStore.edit { it[K.base] = url }
    suspend fun setRecent(modelId: String, productId: String, provider: String, aiModel: String) =
        context.dataStore.edit { it[K.lm] = modelId; it[K.lp] = productId; it[K.lprov] = provider; it[K.lai] = aiModel }
    suspend fun setDefaults(quality: String, ratio: String) =
        context.dataStore.edit { it[K.dq] = quality; it[K.dr] = ratio }
}

interface StudioRepository {
    val session: Flow<Session>
    fun resolveUrl(url: String?): String?
    suspend fun login(email: String, password: String): UserDto
    suspend fun register(email: String, password: String, name: String): UserDto
    suspend fun logout()
    suspend fun me(): UserDto
    suspend fun deleteAccount()
    suspend fun home(): HomeResponse
    suspend fun models(): List<HumanModel>
    suspend fun model(id: String): HumanModel
    suspend fun createModel(name: String, desc: String, gender: String, consent: Boolean): HumanModel
    suspend fun updateModel(id: String, name: String, desc: String, gender: String): HumanModel
    suspend fun deleteModel(id: String)
    suspend fun uploadModelImage(id: String, file: File, kind: String)
    suspend fun deleteModelImage(id: String, imageId: String)
    suspend fun products(): List<Product>
    suspend fun product(id: String): Product
    suspend fun createProduct(name: String, desc: String, category: String, color: String): Product
    suspend fun updateProduct(id: String, name: String, desc: String, category: String, color: String): Product
    suspend fun deleteProduct(id: String)
    suspend fun uploadProductImage(id: String, file: File, kind: String)
    suspend fun deleteProductImage(id: String, imageId: String)
    suspend fun providers(): List<ProviderInfo>
    suspend fun setCredential(slug: String, key: String)
    suspend fun deleteCredential(slug: String)
    suspend fun testProvider(slug: String): String
    suspend fun setDefaultModel(slug: String, modelId: String)
    suspend fun setProviderEnabled(slug: String, enabled: Boolean)
    suspend fun projects(): List<Project>
    suspend fun createProject(name: String, desc: String): Project
    suspend fun deleteProject(id: String)
    suspend fun createJob(body: Map<String, Any?>): Job
    suspend fun jobs(): List<Job>
    suspend fun job(id: String): Job
    suspend fun cancelJob(id: String): Job
    suspend fun regenerateJob(id: String): Job
    suspend fun gallery(): List<Job>
    suspend fun usageText(): String
    suspend fun setBaseUrl(url: String)
    suspend fun setRecent(modelId: String, productId: String, provider: String, aiModel: String)
    suspend fun setDefaults(quality: String, ratio: String)
    suspend fun syncPreferences(quality: String, ratio: String)
    suspend fun copyUriToCache(uri: Uri): File
}

class RemoteRepository(private val context: Context, private val store: SessionStore) : StudioRepository {
    private val gson = Gson()
    private val tokens = TokenHolder()
    @Volatile private var api: StudioApi? = null
    @Volatile private var apiBase: String = ""
    @Volatile private var currentBase: String = "http://10.0.2.2:8000"

    override val session: Flow<Session> = store.session

    init {
        tokens.onTokensChanged = { a, r -> kotlinx.coroutines.runBlocking { store.saveTokens(a, r) } }
    }

    private suspend fun api(): StudioApi {
        val s = store.current()
        currentBase = s.baseUrl
        tokens.access = s.access.ifBlank { null }
        tokens.refresh = s.refresh.ifBlank { null }
        if (api == null || apiBase != s.baseUrl) { api = ApiFactory.create(s.baseUrl, tokens); apiBase = s.baseUrl }
        return api!!
    }

    override fun resolveUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        return originOf(currentBase) + "/" + url.trimStart('/')
    }

    private suspend fun auth(resp: AuthResponse): UserDto {
        val user = resp.user ?: UserDto(email = "")
        store.saveAuth(resp.accessToken, resp.refreshToken, user.email, user.displayName ?: "")
        tokens.access = resp.accessToken; tokens.refresh = resp.refreshToken
        return user
    }
    override suspend fun login(email: String, password: String) =
        auth(api().login(mapOf("email" to email, "password" to password)).unwrap())
    override suspend fun register(email: String, password: String, name: String) =
        auth(api().register(mapOf("email" to email, "password" to password, "display_name" to name)).unwrap())
    override suspend fun logout() { store.clearAuth(); tokens.access = null; tokens.refresh = null }
    override suspend fun me() = api().me().unwrap()
    override suspend fun deleteAccount() { api().deleteMe().unwrapUnit(); logout() }
    override suspend fun home() = api().home().unwrap()

    override suspend fun models() = api().models().unwrap().toList(gson, HumanModel::class.java, "models", "items")
    override suspend fun model(id: String) = api().model(id).unwrap()
    override suspend fun createModel(name: String, desc: String, gender: String, consent: Boolean) =
        api().createModel(mapOf("name" to name, "description" to desc, "gender" to gender, "consent_confirmed" to consent)).unwrap()
    override suspend fun updateModel(id: String, name: String, desc: String, gender: String) =
        api().updateModel(id, mapOf("name" to name, "description" to desc, "gender" to gender)).unwrap()
    override suspend fun deleteModel(id: String) = api().deleteModel(id).unwrapUnit()
    override suspend fun uploadModelImage(id: String, file: File, kind: String) {
        api().uploadModelImage(id, part(file), kind.toRequestBody("text/plain".toMediaTypeOrNull())).unwrap()
    }
    override suspend fun deleteModelImage(id: String, imageId: String) = api().deleteModelImage(id, imageId).unwrapUnit()

    override suspend fun products() = api().products().unwrap().toList(gson, Product::class.java, "products", "items")
    override suspend fun product(id: String) = api().product(id).unwrap()
    override suspend fun createProduct(name: String, desc: String, category: String, color: String) =
        api().createProduct(mapOf("name" to name, "description" to desc, "category" to category, "color" to color)).unwrap()
    override suspend fun updateProduct(id: String, name: String, desc: String, category: String, color: String) =
        api().updateProduct(id, mapOf("name" to name, "description" to desc, "category" to category, "color" to color)).unwrap()
    override suspend fun deleteProduct(id: String) = api().deleteProduct(id).unwrapUnit()
    override suspend fun uploadProductImage(id: String, file: File, kind: String) {
        api().uploadProductImage(id, part(file), kind.toRequestBody("text/plain".toMediaTypeOrNull())).unwrap()
    }
    override suspend fun deleteProductImage(id: String, imageId: String) = api().deleteProductImage(id, imageId).unwrapUnit()

    override suspend fun providers() = api().providers().unwrap().toList(gson, ProviderInfo::class.java, "providers", "items")
    override suspend fun setCredential(slug: String, key: String) { api().setCredential(slug, mapOf("api_key" to key)).unwrap() }
    override suspend fun deleteCredential(slug: String) = api().deleteCredential(slug).unwrapUnit()
    override suspend fun testProvider(slug: String): String {
        val el = api().testProvider(slug).unwrap()
        return try {
            val o = el.asJsonObject
            o.get("message")?.asString ?: o.get("status")?.asString ?: "Connection OK"
        } catch (e: Exception) { "Connection OK" }
    }
    override suspend fun setDefaultModel(slug: String, modelId: String) { api().setDefaultModel(slug, mapOf("model_id" to modelId)).unwrap() }
    override suspend fun setProviderEnabled(slug: String, enabled: Boolean) { api().patchProvider(slug, mapOf("enabled" to enabled)).unwrap() }

    override suspend fun projects() = api().projects().unwrap().toList(gson, Project::class.java, "projects", "items")
    override suspend fun createProject(name: String, desc: String) =
        api().createProject(mapOf("name" to name, "description" to desc)).unwrap()
    override suspend fun deleteProject(id: String) = api().deleteProject(id).unwrapUnit()

    override suspend fun createJob(body: Map<String, Any?>) = api().createJob(body).unwrap()
    override suspend fun jobs() = api().jobs().unwrap().toList(gson, Job::class.java, "jobs", "items", "generation_jobs")
    override suspend fun job(id: String) = api().job(id).unwrap()
    override suspend fun cancelJob(id: String) = api().cancelJob(id).unwrap()
    override suspend fun regenerateJob(id: String) = api().regenerateJob(id).unwrap()
    override suspend fun gallery() = api().gallery().unwrap().toList(gson, Job::class.java, "jobs", "items", "gallery", "results")
    override suspend fun usageText(): String {
        val el = api().usage().unwrap()
        return try {
            val o = el.asJsonObject
            val parts = o.entrySet().take(6).map { "${it.key.replace('_', ' ')}: ${it.value}" }
            if (parts.isEmpty()) "No usage recorded yet." else parts.joinToString("\n")
        } catch (e: Exception) { el.toString() }
    }

    override suspend fun setBaseUrl(url: String) { store.setBaseUrl(url); api = null }
    override suspend fun setRecent(modelId: String, productId: String, provider: String, aiModel: String) =
        store.setRecent(modelId, productId, provider, aiModel)
    override suspend fun setDefaults(quality: String, ratio: String) = store.setDefaults(quality, ratio)
    override suspend fun syncPreferences(quality: String, ratio: String) {
        store.setDefaults(quality, ratio)
        api().updatePreferences(mapOf("default_quality" to quality, "default_aspect_ratio" to ratio)).unwrap()
    }

    private fun part(file: File): MultipartBody.Part {
        val mime = when (file.extension.lowercase()) {
            "png" -> "image/png"; "webp" -> "image/webp"; else -> "image/jpeg"
        }
        return MultipartBody.Part.createFormData("file", file.name, file.asRequestBody(mime.toMediaTypeOrNull()))
    }

    override suspend fun copyUriToCache(uri: Uri): File {
        val type = context.contentResolver.getType(uri) ?: "image/jpeg"
        val ext = when { type.contains("png") -> "png"; type.contains("webp") -> "webp"; else -> "jpg" }
        val out = File(context.cacheDir, "upload_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } }
            ?: throw ApiException("file", "Could not read the selected image")
        return out
    }
}
