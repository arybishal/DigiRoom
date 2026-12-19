package com.tryonstudio.app

import com.tryonstudio.app.data.*
import com.tryonstudio.app.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

class FakeRepo : StudioRepository {
    var createdJobBody: Map<String, Any?>? = null
    var recent: List<String>? = null
    var failHome = false
    override val session: Flow<Session> = flowOf(Session(access = "t", email = "a@b.c", lastModelId = "m1"))
    override fun resolveUrl(url: String?) = url?.let { if (it.startsWith("http")) it else "http://host$it" }
    override suspend fun login(email: String, password: String) = UserDto("1", email, "A")
    override suspend fun register(email: String, password: String, name: String) = UserDto("1", email, name)
    override suspend fun logout() {}
    override suspend fun me() = UserDto("1", "a@b.c", "A")
    override suspend fun deleteAccount() {}
    override suspend fun home(): HomeResponse {
        if (failHome) throw ApiException("x", "boom")
        return HomeResponse(HomeStats(3, 2, 4), listOf(Job(id = "j1", status = "succeeded")), emptyList())
    }
    override suspend fun models() = listOf(HumanModel("m1", "Aarushi", images = listOf(LibraryImage("i1", "full_body", "/x.jpg"))))
    override suspend fun model(id: String) = models().first()
    override suspend fun createModel(name: String, desc: String, gender: String, consent: Boolean) = HumanModel("m2", name)
    override suspend fun updateModel(id: String, name: String, desc: String, gender: String) = HumanModel(id, name)
    override suspend fun deleteModel(id: String) {}
    override suspend fun uploadModelImage(id: String, file: File, kind: String) {}
    override suspend fun deleteModelImage(id: String, imageId: String) {}
    override suspend fun products() = listOf(Product("p1", "Shirt", category = "shirt"))
    override suspend fun product(id: String) = products().first()
    override suspend fun createProduct(name: String, desc: String, category: String, color: String) = Product("p2", name, category = category)
    override suspend fun updateProduct(id: String, name: String, desc: String, category: String, color: String) = Product(id, name, category = category)
    override suspend fun deleteProduct(id: String) {}
    override suspend fun uploadProductImage(id: String, file: File, kind: String) {}
    override suspend fun deleteProductImage(id: String, imageId: String) {}
    override suspend fun providers() = listOf(ProviderInfo("fashn", "FASHN AI", connected = true,
        defaultModelId = "tryon-max", models = listOf(ProviderModel("tryon-max", "Try-On Max", listOf("garment_virtual_try_on"), "preview"))))
    override suspend fun setCredential(slug: String, key: String) {}
    override suspend fun deleteCredential(slug: String) {}
    override suspend fun testProvider(slug: String) = "ok"
    override suspend fun setDefaultModel(slug: String, modelId: String) {}
    override suspend fun setProviderEnabled(slug: String, enabled: Boolean) {}
    override suspend fun projects() = listOf(Project("pr1", "Spring"))
    override suspend fun createProject(name: String, desc: String) = Project("pr2", name)
    override suspend fun deleteProject(id: String) {}
    override suspend fun createJob(body: Map<String, Any?>): Job { createdJobBody = body; return Job(id = "j9", status = "queued") }
    override suspend fun jobs() = listOf(Job(id = "j1", status = "succeeded"))
    override suspend fun job(id: String) = Job(id = id, status = "succeeded", resultImageUrl = "/r.jpg")
    override suspend fun cancelJob(id: String) = Job(id = id, status = "cancelled")
    override suspend fun regenerateJob(id: String) = Job(id = "j10", status = "queued")
    override suspend fun gallery() = jobs()
    override suspend fun usageText() = "jobs: 3"
    override suspend fun setBaseUrl(url: String) {}
    override suspend fun setRecent(modelId: String, productId: String, provider: String, aiModel: String) {
        recent = listOf(modelId, productId, provider, aiModel)
    }
    override suspend fun setDefaults(quality: String, ratio: String) {}
    override suspend fun syncPreferences(quality: String, ratio: String) {}
    override suspend fun copyUriToCache(uri: android.net.Uri): File = File("x.jpg")
}

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun homeLoadsStats() = runTest {
        val vm = HomeVm(FakeRepo()); vm.refresh(); advanceUntilIdle()
        assertEquals(3, vm.state.value.data?.stats?.generations)
        assertNull(vm.state.value.error)
    }

    @Test fun homeErrorSurfaces() = runTest {
        val repo = FakeRepo().apply { failHome = true }
        val vm = HomeVm(repo); vm.refresh(); advanceUntilIdle()
        assertEquals("boom", vm.state.value.error)
    }

    @Test fun tryOnSubmitBuildsContractBodyAndPersistsRecent() = runTest {
        val repo = FakeRepo(); val vm = TryOnVm(repo)
        val job = vm.submit("m1", "p1", "fashn", "tryon-max", "garment_virtual_try_on", "", "high", "3:4", null)
        assertEquals("j9", job.id)
        assertEquals("m1", repo.createdJobBody?.get("human_model_id"))
        assertEquals("garment_virtual_try_on", repo.createdJobBody?.get("task_type"))
        assertNull(repo.createdJobBody?.get("instruction"))
        assertEquals(listOf("m1", "p1", "fashn", "tryon-max"), repo.recent)
    }

    @Test fun jobTerminalStates() {
        assertTrue(Job(status = "succeeded").isTerminal)
        assertTrue(Job(status = "failed").isTerminal)
        assertFalse(Job(status = "provider_waiting").isTerminal)
        assertTrue(Job(status = "queued").isActive)
    }

    @Test fun baseUrlNormalisation() {
        assertEquals("http://10.0.2.2:8000/v1/", normalizeBaseUrl("http://10.0.2.2:8000"))
        assertEquals("http://10.0.2.2:8000/v1/", normalizeBaseUrl("10.0.2.2:8000/"))
        assertEquals("https://api.example.com/v1/", normalizeBaseUrl("https://api.example.com/v1"))
        assertEquals("http://10.0.2.2:8000", originOf("http://10.0.2.2:8000"))
    }

    @Test fun providerSaveKeyTestsConnection() = runTest {
        val vm = ProvidersVm(FakeRepo())
        assertEquals("ok", vm.saveKey("fashn", "secret"))
    }
}
