package fr.familia.app.feature.update

import fr.familia.app.core.data.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {

    private val sha = "b".repeat(64)

    private fun config(code: Long?, name: String?, path: String? = "releases/familia-2.apk") =
        AppConfig(code, name, apkStoragePath = path, apkSize = 1000, apkSha256 = sha)

    @Test
    fun `a newer version is offered with its apk in Firebase Storage`() {
        assertEquals(
            AppUpdate("0.2.0", ApkFile("releases/familia-2.apk", 1000, sha), versionCode = 2),
            availableUpdate(config(2, "0.2.0"), installedVersionCode = 1, familyRelease = true),
        )
    }

    @Test
    fun `the installed version or an older one offers nothing`() {
        assertNull(availableUpdate(config(1, "0.1.0"), installedVersionCode = 1, familyRelease = true))
        assertNull(availableUpdate(config(1, "0.1.0"), installedVersionCode = 3, familyRelease = true))
    }

    @Test
    fun `a test apk or a local build never offers an update`() {
        assertNull(availableUpdate(config(2, "0.2.0"), 1, familyRelease = false))
    }

    @Test
    fun `without the apk in config, nothing to download, nothing offered`() {
        assertNull(availableUpdate(config(2, "0.2.0", path = null), 1, familyRelease = true))
        assertNull(availableUpdate(AppConfig(2, "0.2.0"), 1, familyRelease = true))
    }

    @Test
    fun `a missing or incomplete config offers nothing`() {
        assertNull(availableUpdate(AppConfig(null, null), 1, familyRelease = true))
    }

    @Test
    fun `downloading again takes the installed version or a newer one, never an older one`() {
        val same = redownloadableVersion(config(2, "0.2.0"), installedVersionCode = 2, familyRelease = true)
        assertEquals(AppUpdate("0.2.0", ApkFile("releases/familia-2.apk", 1000, sha), versionCode = 2), same)
        assertEquals(2L, redownloadableVersion(config(2, "0.2.0"), installedVersionCode = 1, familyRelease = true)?.versionCode)
        assertNull(redownloadableVersion(config(2, "0.2.0"), installedVersionCode = 3, familyRelease = true))
        assertNull(redownloadableVersion(config(2, "0.2.0"), installedVersionCode = 2, familyRelease = false))
        assertNull(redownloadableVersion(config(2, "0.2.0", path = null), installedVersionCode = 2, familyRelease = true))
    }

    @Test
    fun `without a version name, the version number is shown`() {
        assertEquals("2", availableUpdate(config(2, " "), 1, familyRelease = true)?.versionName)
    }

    @Test
    fun `nobody is blocked without a minimum, only the versions below it`() {
        assertFalse(updateRequired(AppConfig(20, "1.0.12"), installedVersionCode = 3))
        assertFalse(updateRequired(null, installedVersionCode = 3))
        val config = AppConfig(20, "1.0.12", minVersionCode = 8, minVersionName = "1.0.8")
        assertTrue(updateRequired(config, installedVersionCode = 7))
        assertFalse(updateRequired(config, installedVersionCode = 8))
        assertFalse(updateRequired(config, installedVersionCode = 12))
    }
}
