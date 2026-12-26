package fr.familia.app.feature.update

import android.Manifest
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import android.app.Application
import fr.familia.app.core.crash.PendingCrashStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.security.MessageDigest

/** Mise à jour silencieuse (CADRAGE-1, 20/12): when it applies, its file, and Android's answers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SilentUpdateTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val bytes = ByteArray(1000) { it.toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val apk = ApkFile("releases/familia-42.apk", bytes.size.toLong(), sha)
    private val update = AppUpdate("1.0.42", apk, versionCode = 42)

    @Test
    fun `the app declares the permission to update itself without a question`() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(info.requestedPermissions.orEmpty().contains(Manifest.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION))
    }

    @Test
    fun `only Android 12 and later update without a question`() {
        assertFalse(ApkInstaller.silentPossible(30))
        assertTrue(ApkInstaller.silentPossible(31))
        assertTrue(ApkInstaller.silentPossible(35))
    }

    @Test
    fun `the silent way needs the install permission, an APK, and no refusal of that version`() {
        shadowOf(app.packageManager).setCanRequestPackageInstalls(false)
        assertFalse(SilentUpdate.applies(app, update, null))
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        assertTrue(SilentUpdate.applies(app, update, null))
        assertFalse(SilentUpdate.applies(app, update, refusedVersion = 42))
        assertTrue(SilentUpdate.applies(app, update, refusedVersion = 41))
        assertFalse(SilentUpdate.applies(app, update.copy(apk = null), null))
        assertFalse(SilentUpdate.applies(app, update.copy(versionCode = 0), null))
        assertFalse(SilentUpdate.applies(app, null, null))
    }

    @Test
    fun `a question from Android after a silent try is never shown, the version is offered on screen`() {
        val intent = Intent()
            .putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION)
            .putExtra(Intent.EXTRA_INTENT, Intent("android.content.pm.action.CONFIRM_INSTALL"))
            .putExtra(ApkInstaller.EXTRA_SILENT, true)
            .putExtra(ApkInstaller.EXTRA_VERSION_CODE, 42L)
        InstallResultReceiver().onReceive(app, intent)
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals(42L, SilentUpdate.refusedVersion(app).value)
        assertNull(ApkInstaller.failed.value)
        assertEquals(emptyList<Any>(), PendingCrashStore(app).all())
    }

    @Test
    fun `after an install asked by the member, Android's question still opens`() {
        val confirm = Intent("android.content.pm.action.CONFIRM_INSTALL")
        val intent = Intent()
            .putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION)
            .putExtra(Intent.EXTRA_INTENT, confirm)
        InstallResultReceiver().onReceive(app, intent)
        assertEquals(confirm.action, shadowOf(app).nextStartedActivity?.action)
    }

    @Test
    fun `an intact APK is not downloaded again, a cut or changed one is`() {
        val file = folder.newFile("familia-42.apk")
        file.writeBytes(bytes)
        assertTrue(apkMatches(file, apk))
        file.writeBytes(bytes.copyOf(999))
        assertFalse(apkMatches(file, apk))
        file.writeBytes(bytes.reversedArray())
        assertFalse(apkMatches(file, apk))
        assertFalse(apkMatches(folder.root.resolve("absent.apk"), apk))
    }

    @Test
    fun `the APKs of versions already installed are deleted, a newer one waits`() {
        val dir = folder.newFolder("updates")
        val old = dir.resolve("familia-40.apk").apply { writeText("x") }
        val same = dir.resolve("familia-41.apk").apply { writeText("x") }
        val next = dir.resolve("familia-42.apk").apply { writeText("x") }
        val stray = dir.resolve("familia.apk").apply { writeText("x") }
        SilentUpdate.cleanUpDir(dir, installedVersionCode = 41)
        assertFalse(old.exists())
        assertFalse(same.exists())
        assertFalse(stray.exists())
        assertTrue(next.exists())
    }

    @Test
    fun `Wi-Fi at once, mobile data only after 3 days without Wi-Fi, never offline`() {
        val day = 24L * 60 * 60 * 1000
        assertTrue(SilentUpdate.downloadAllowed(online = true, free = true, firstSeenAt = 0, now = 0))
        assertFalse(SilentUpdate.downloadAllowed(online = true, free = false, firstSeenAt = 0, now = 3 * day - 1))
        assertTrue(SilentUpdate.downloadAllowed(online = true, free = false, firstSeenAt = 0, now = 3 * day))
        assertFalse(SilentUpdate.downloadAllowed(online = false, free = true, firstSeenAt = 0, now = 10 * day))
    }

    @Test
    fun `each version has its own file`() {
        assertEquals("familia-42.apk", SilentUpdate.fileFor(app, 42).name)
        assertEquals("updates", SilentUpdate.fileFor(app, 42).parentFile?.name)
    }

    @Test
    fun `after a silent install the next start says so once, a refused one says nothing`() {
        SilentUpdate.noteInstalling(app, 41)
        assertFalse(SilentUpdate.justUpdated(app, installedVersionCode = 41))
        assertTrue(SilentUpdate.justUpdated(app, installedVersionCode = 42))
        assertFalse(SilentUpdate.justUpdated(app, installedVersionCode = 42))
        // Refused by Android, then updated by hand later: not a silent update.
        SilentUpdate.noteInstalling(app, 42)
        SilentUpdate.noteRefused(app, 43)
        assertFalse(SilentUpdate.justUpdated(app, installedVersionCode = 43))
    }

    @Test
    fun `a form left with something typed holds the install, even after Android stopped the app`() {
        fr.familia.app.core.ui.UnsavedWork.init(app)
        assertFalse(fr.familia.app.core.ui.UnsavedWork.active(app))
        fr.familia.app.core.ui.UnsavedWork.opened()
        assertTrue(fr.familia.app.core.ui.UnsavedWork.active(app))
        fr.familia.app.core.ui.UnsavedWork.closed()
        assertFalse(fr.familia.app.core.ui.UnsavedWork.active(app))
        // The mark written on the phone holds alone, until the screens open again.
        app.getSharedPreferences("familia", android.content.Context.MODE_PRIVATE).edit().putLong("unsavedWorkSince", System.currentTimeMillis() - 60_000L).commit()
        assertTrue(fr.familia.app.core.ui.UnsavedWork.active(app))
        fr.familia.app.core.ui.UnsavedWork.screensOpened()
        assertFalse(fr.familia.app.core.ui.UnsavedWork.active(app))
    }
}
