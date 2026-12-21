package fr.familia.app.feature.update

import fr.familia.app.core.data.AppConfig
import fr.familia.app.core.data.AppConfigOfflineException
import fr.familia.app.core.data.AppConfigRepository
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private class FakeConfig(var result: () -> AppConfig) : AppConfigRepository {
    var fetches = 0
    override fun observeAppConfig(): Flow<AppConfig> = emptyFlow()
    override suspend fun fetchAppConfig(): AppConfig {
        fetches++
        return result()
    }
    override suspend fun setDiscoverOrder(keys: List<String>) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sha = "a".repeat(64)
    private val apk = ApkFile("releases/familia-2.apk", 1000, sha)
    private fun newer() = AppConfig(2, "0.2.0", apkStoragePath = apk.storagePath, apkSize = apk.size, apkSha256 = sha)

    @Test
    fun `the check runs as soon as the screen opens`() = runTest {
        val repo = FakeConfig { AppConfig(1, "0.1.0") }
        val vm = UpdateCheckViewModel(repo, installedVersionCode = 1, familyRelease = true)
        assertEquals(UpdateCheckUiState.UpToDate, vm.uiState.value)
        assertEquals(1, repo.fetches)
    }

    @Test
    fun `a newer version is offered with its apk`() = runTest {
        val vm = UpdateCheckViewModel(FakeConfig { newer() }, 1, true)
        assertEquals(UpdateCheckUiState.Available(AppUpdate("0.2.0", apk, versionCode = 2)), vm.uiState.value)
    }

    @Test
    fun `a test apk never offers an update`() = runTest {
        val vm = UpdateCheckViewModel(FakeConfig { newer() }, 1, familyRelease = false)
        assertEquals(UpdateCheckUiState.UpToDate, vm.uiState.value)
    }

    @Test
    fun `no config yet means up to date`() = runTest {
        val vm = UpdateCheckViewModel(FakeConfig { AppConfig(null, null) }, 1, true)
        assertEquals(UpdateCheckUiState.UpToDate, vm.uiState.value)
    }

    @Test
    fun `offline says so, and checking again reads the server again`() = runTest {
        val repo = FakeConfig { throw AppConfigOfflineException() }
        val vm = UpdateCheckViewModel(repo, 1, true)
        assertEquals(UpdateCheckUiState.Offline, vm.uiState.value)
        repo.result = { newer() }
        vm.check()
        assertEquals(UpdateCheckUiState.Available(AppUpdate("0.2.0", apk, versionCode = 2)), vm.uiState.value)
        assertEquals(2, repo.fetches)
    }

    @Test
    fun `a server that never answers ends as offline`() = runTest {
        val repo = object : AppConfigRepository {
            override fun observeAppConfig(): Flow<AppConfig> = emptyFlow()
            override suspend fun fetchAppConfig(): AppConfig = awaitCancellation()
            override suspend fun setDiscoverOrder(keys: List<String>) = Unit
        }
        val vm = UpdateCheckViewModel(repo, 1, true)
        assertEquals(UpdateCheckUiState.Checking, vm.uiState.value)
        advanceTimeBy(8_001)
        assertEquals(UpdateCheckUiState.Offline, vm.uiState.value)
    }

    @Test
    fun `another error says the check failed`() = runTest {
        val vm = UpdateCheckViewModel(FakeConfig { throw IllegalStateException("boom") }, 1, true)
        assertEquals(UpdateCheckUiState.Failed, vm.uiState.value)
    }
}
