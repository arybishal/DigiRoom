package com.tryonstudio.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tryonstudio.app.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UiState<T>(val loading: Boolean = true, val data: T? = null, val error: String? = null)

fun Throwable.userMessage(): String = when (this) {
    is ApiException -> message
    is java.net.ConnectException, is java.net.UnknownHostException ->
        "Cannot reach the backend. Check the backend URL in Settings and that the server is running."
    is java.net.SocketTimeoutException -> "The server took too long to respond. Try again."
    else -> message ?: "Unexpected error"
}

abstract class BaseVm : ViewModel() {
    protected fun <T> load(state: MutableStateFlow<UiState<T>>, block: suspend () -> T) {
        state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try { state.value = UiState(false, block()) }
            catch (e: Exception) { state.update { it.copy(loading = false, error = e.userMessage()) } }
        }
    }
}

class AuthVm(private val repo: StudioRepository) : BaseVm() {
    val session = repo.session
    private val _busy = MutableStateFlow(false); val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null); val error: StateFlow<String?> = _error.asStateFlow()
    fun login(email: String, password: String) = run { repo.login(email.trim(), password) }
    fun register(email: String, password: String, name: String) = run { repo.register(email.trim(), password, name.trim()) }
    private fun run(block: suspend () -> Unit) {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            try { block() } catch (e: Exception) { _error.value = e.userMessage() } finally { _busy.value = false }
        }
    }
    fun logout() { viewModelScope.launch { repo.logout() } }
}

class HomeVm(private val repo: StudioRepository) : BaseVm() {
    private val _state = MutableStateFlow(UiState<HomeResponse>()); val state = _state.asStateFlow()
    fun refresh() = load(_state) { repo.home() }
    fun resolve(url: String?) = repo.resolveUrl(url)
}

class ModelsVm(private val repo: StudioRepository) : BaseVm() {
    private val _list = MutableStateFlow(UiState<List<HumanModel>>()); val list = _list.asStateFlow()
    private val _detail = MutableStateFlow(UiState<HumanModel>()); val detail = _detail.asStateFlow()
    fun refresh() = load(_list) { repo.models() }
    fun loadDetail(id: String) = load(_detail) { repo.model(id) }
    fun resolve(url: String?) = repo.resolveUrl(url)
    suspend fun create(name: String, desc: String, gender: String, consent: Boolean, images: List<Pair<File, String>>): HumanModel {
        val m = repo.createModel(name, desc, gender, consent)
        images.forEach { (f, kind) -> repo.uploadModelImage(m.id, f, kind) }
        return repo.model(m.id)
    }
    suspend fun update(id: String, name: String, desc: String, gender: String) = repo.updateModel(id, name, desc, gender)
    suspend fun addImage(id: String, file: File, kind: String) { repo.uploadModelImage(id, file, kind); loadDetail(id) }
    suspend fun deleteImage(id: String, imageId: String) { repo.deleteModelImage(id, imageId); loadDetail(id) }
    suspend fun delete(id: String) { repo.deleteModel(id); refresh() }
}

class ProductsVm(private val repo: StudioRepository) : BaseVm() {
    private val _list = MutableStateFlow(UiState<List<Product>>()); val list = _list.asStateFlow()
    private val _detail = MutableStateFlow(UiState<Product>()); val detail = _detail.asStateFlow()
    fun refresh() = load(_list) { repo.products() }
    fun loadDetail(id: String) = load(_detail) { repo.product(id) }
    fun resolve(url: String?) = repo.resolveUrl(url)
    suspend fun create(name: String, desc: String, category: String, color: String, images: List<Pair<File, String>>): Product {
        val p = repo.createProduct(name, desc, category, color)
        images.forEach { (f, kind) -> repo.uploadProductImage(p.id, f, kind) }
        return repo.product(p.id)
    }
    suspend fun update(id: String, name: String, desc: String, category: String, color: String) =
        repo.updateProduct(id, name, desc, category, color)
    suspend fun addImage(id: String, file: File, kind: String) { repo.uploadProductImage(id, file, kind); loadDetail(id) }
    suspend fun deleteImage(id: String, imageId: String) { repo.deleteProductImage(id, imageId); loadDetail(id) }
    suspend fun delete(id: String) { repo.deleteProduct(id); refresh() }
}

data class TryOnData(
    val models: List<HumanModel> = emptyList(), val products: List<Product> = emptyList(),
    val providers: List<ProviderInfo> = emptyList(), val projects: List<Project> = emptyList(),
    val session: Session = Session()
)

class TryOnVm(private val repo: StudioRepository) : BaseVm() {
    private val _state = MutableStateFlow(UiState<TryOnData>()); val state = _state.asStateFlow()
    fun refresh() = load(_state) {
        TryOnData(repo.models(), repo.products(), repo.providers(),
            try { repo.projects() } catch (e: Exception) { emptyList() }, repo.session.first())
    }
    fun resolve(url: String?) = repo.resolveUrl(url)
    suspend fun submit(modelId: String, productId: String, provider: String, aiModel: String,
                       taskType: String, instruction: String, quality: String, ratio: String,
                       projectId: String?): Job {
        val job = repo.createJob(mapOf(
            "task_type" to taskType, "human_model_id" to modelId, "product_id" to productId,
            "provider_slug" to provider, "model_id" to aiModel,
            "instruction" to instruction.ifBlank { null }, "quality" to quality,
            "aspect_ratio" to ratio, "project_id" to projectId))
        repo.setRecent(modelId, productId, provider, aiModel)
        return job
    }
    suspend fun createProject(name: String): Project = repo.createProject(name, "")
}

class JobVm(private val repo: StudioRepository) : BaseVm() {
    private val _job = MutableStateFlow(UiState<Job>()); val job = _job.asStateFlow()
    private val _before = MutableStateFlow<String?>(null); val before = _before.asStateFlow()
    fun resolve(url: String?) = repo.resolveUrl(url)
    fun watch(id: String) {
        _job.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                var current = repo.job(id)
                _job.value = UiState(false, current)
                loadBefore(current)
                while (current.isActive) {
                    delay(3000)
                    current = repo.job(id)
                    _job.value = UiState(false, current)
                }
            } catch (e: Exception) { _job.update { it.copy(loading = false, error = e.userMessage()) } }
        }
    }
    private fun loadBefore(job: Job) {
        val mid = job.humanModelId ?: return
        viewModelScope.launch {
            try { _before.value = repo.resolveUrl(repo.model(mid).images.firstOrNull()?.displayUrl) }
            catch (e: Exception) { /* compare simply unavailable */ }
        }
    }
    suspend fun cancel(id: String) { _job.value = UiState(false, repo.cancelJob(id)) }
    suspend fun regenerate(id: String): Job = repo.regenerateJob(id)
}

class GalleryVm(private val repo: StudioRepository) : BaseVm() {
    private val _jobs = MutableStateFlow(UiState<List<Job>>()); val jobs = _jobs.asStateFlow()
    private val _projects = MutableStateFlow<List<Project>>(emptyList()); val projects = _projects.asStateFlow()
    fun refresh() {
        load(_jobs) {
            val g = try { repo.gallery() } catch (e: Exception) { repo.jobs() }
            g.sortedByDescending { it.createdAt ?: "" }
        }
        viewModelScope.launch { try { _projects.value = repo.projects() } catch (e: Exception) { } }
    }
    fun resolve(url: String?) = repo.resolveUrl(url)
    suspend fun createProject(name: String) { repo.createProject(name, ""); refresh() }
    suspend fun deleteProject(id: String) { repo.deleteProject(id); refresh() }
}

class ProvidersVm(private val repo: StudioRepository) : BaseVm() {
    private val _list = MutableStateFlow(UiState<List<ProviderInfo>>()); val list = _list.asStateFlow()
    fun refresh() = load(_list) { repo.providers() }
    suspend fun saveKey(slug: String, key: String): String {
        repo.setCredential(slug, key)
        val msg = repo.testProvider(slug)
        refresh(); return msg
    }
    suspend fun test(slug: String): String = repo.testProvider(slug).also { refresh() }
    suspend fun removeKey(slug: String) { repo.deleteCredential(slug); refresh() }
    suspend fun setDefault(slug: String, modelId: String) { repo.setDefaultModel(slug, modelId); refresh() }
    suspend fun setEnabled(slug: String, enabled: Boolean) { repo.setProviderEnabled(slug, enabled); refresh() }
}

class SettingsVm(private val repo: StudioRepository) : BaseVm() {
    val session = repo.session
    private val _usage = MutableStateFlow<String?>(null); val usage = _usage.asStateFlow()
    fun loadUsage() { viewModelScope.launch { _usage.value = try { repo.usageText() } catch (e: Exception) { e.userMessage() } } }
    suspend fun setBaseUrl(url: String) = repo.setBaseUrl(url.trim())
    suspend fun saveDefaults(quality: String, ratio: String) {
        try { repo.syncPreferences(quality, ratio) } catch (e: Exception) { repo.setDefaults(quality, ratio); throw e }
    }
    suspend fun deleteAccount() = repo.deleteAccount()
    fun logout() { viewModelScope.launch { repo.logout() } }
}
