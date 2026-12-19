package com.tryonstudio.app.data

import com.google.gson.annotations.SerializedName

data class UserDto(val id: String = "", val email: String = "", @SerializedName("display_name") val displayName: String? = null)
data class AuthResponse(@SerializedName("access_token") val accessToken: String = "", @SerializedName("refresh_token") val refreshToken: String = "", val user: UserDto? = null)
data class RefreshResponse(@SerializedName("access_token") val accessToken: String = "", @SerializedName("refresh_token") val refreshToken: String? = null)

data class LibraryImage(val id: String = "", val kind: String? = null, @SerializedName("image_url") val imageUrl: String? = null, val url: String? = null) {
    val displayUrl: String? get() = imageUrl ?: url
}
data class HumanModel(
    val id: String = "", val name: String = "", val description: String? = null,
    val gender: String? = null, @SerializedName("consent_confirmed") val consentConfirmed: Boolean = false,
    val images: List<LibraryImage> = emptyList(), @SerializedName("created_at") val createdAt: String? = null
)
data class Product(
    val id: String = "", val name: String = "", val description: String? = null,
    val category: String = "other", val color: String? = null,
    val images: List<LibraryImage> = emptyList(), @SerializedName("created_at") val createdAt: String? = null
)
data class ProviderModel(
    @SerializedName("model_id") val modelId: String = "", @SerializedName("display_name") val displayName: String? = null,
    @SerializedName("task_types") val taskTypes: List<String> = emptyList(), val lifecycle: String? = null
) { val label: String get() = displayName ?: modelId }

data class ProviderInfo(
    val slug: String = "", val name: String = "", val connected: Boolean = false, val enabled: Boolean = true,
    @SerializedName("default_model_id") val defaultModelId: String? = null,
    val models: List<ProviderModel> = emptyList(),
    @SerializedName("key_last4") val keyLast4: String? = null
)
data class Project(val id: String = "", val name: String = "", val description: String? = null)

data class Job(
    val id: String = "", val status: String = "queued", @SerializedName("task_type") val taskType: String? = null,
    @SerializedName("provider_slug") val providerSlug: String? = null, @SerializedName("model_id") val modelId: String? = null,
    @SerializedName("human_model_id") val humanModelId: String? = null, @SerializedName("product_id") val productId: String? = null,
    @SerializedName("project_id") val projectId: String? = null, val instruction: String? = null,
    val quality: String? = null, @SerializedName("aspect_ratio") val aspectRatio: String? = null,
    @SerializedName("progress_stage") val progressStage: String? = null,
    @SerializedName("error_code") val errorCode: String? = null, @SerializedName("error_message") val errorMessage: String? = null,
    @SerializedName("estimated_cost_usd") val estimatedCostUsd: Double? = null,
    @SerializedName("cost_is_estimate") val costIsEstimate: Boolean = true,
    @SerializedName("result_image_url") val resultImageUrl: String? = null,
    @SerializedName("created_at") val createdAt: String? = null, @SerializedName("updated_at") val updatedAt: String? = null
) {
    val isTerminal get() = status in setOf("succeeded", "failed", "cancelled", "expired")
    val isActive get() = !isTerminal
}

data class HomeStats(val generations: Int = 0, val models: Int = 0, val products: Int = 0)
data class HomeResponse(
    val stats: HomeStats = HomeStats(),
    @SerializedName("recent_jobs") val recentJobs: List<Job> = emptyList(),
    val providers: List<ProviderInfo> = emptyList()
)

val PRODUCT_CATEGORIES = listOf(
    "tshirt" to "T-shirt", "shirt" to "Shirt", "jacket" to "Jacket", "sweater" to "Sweater",
    "hoodie" to "Hoodie", "trousers" to "Trousers", "jeans" to "Jeans", "shorts" to "Shorts",
    "skirt" to "Skirt", "dress" to "Dress", "suit" to "Suit", "shoes" to "Shoes",
    "bag" to "Bag", "accessory" to "Accessory", "jewelry" to "Jewelry", "other" to "Other"
)
fun categoryLabel(v: String) = PRODUCT_CATEGORIES.firstOrNull { it.first == v }?.second ?: v.replaceFirstChar { it.uppercase() }

val TASK_TYPES = listOf(
    "garment_virtual_try_on" to "Garment virtual try-on",
    "product_to_model" to "Product to model",
    "model_editing" to "Model editing",
    "general_object_editing" to "General object editing",
    "image_enhancement" to "Image enhancement",
    "background_editing" to "Background editing"
)
fun taskLabel(v: String?) = TASK_TYPES.firstOrNull { it.first == v }?.second ?: (v ?: "Try-on").replace('_', ' ').replaceFirstChar { it.uppercase() }
