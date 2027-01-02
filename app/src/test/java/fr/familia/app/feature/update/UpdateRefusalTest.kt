package fr.familia.app.feature.update

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.R
import fr.familia.app.core.crash.PendingCrashStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.io.IOException

/** A refused update says why, and its reason reaches « Plantages » (retour du 26/12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateRefusalTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val store = PendingCrashStore(app)

    private fun answer(status: Int, message: String? = null, silent: Boolean = false) = InstallResultReceiver().onReceive(
        app,
        Intent()
            .putExtra(PackageInstaller.EXTRA_STATUS, status)
            .putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, message)
            .putExtra(ApkInstaller.EXTRA_SILENT, silent)
            .putExtra(ApkInstaller.EXTRA_VERSION_CODE, 42L),
    )

    @Test
    fun `a refusal of Android is never told as a cut connection`() {
        answer(PackageInstaller.STATUS_FAILURE, "INSTALL_FAILED_INTERNAL_ERROR: Permission Denied")
        val refusal = ApkInstaller.failed.value
        assertEquals(UpdateRefusal.Kind.Other, refusal?.kind)
        assertEquals(R.string.update_failed_refused, failureBody(refusal))
        assertEquals(R.string.update_failed_body, failureBody(null))
    }

    @Test
    fun `each answer of Android has its reason`() {
        fun kind(status: Int, message: String? = null) = UpdateRefusal.of(status, message).kind
        assertEquals(UpdateRefusal.Kind.Cancelled, kind(PackageInstaller.STATUS_FAILURE_ABORTED))
        assertEquals(UpdateRefusal.Kind.NoSpace, kind(PackageInstaller.STATUS_FAILURE_STORAGE))
        assertEquals(UpdateRefusal.Kind.NoSpace, kind(PackageInstaller.STATUS_FAILURE, "INSTALL_FAILED_INSUFFICIENT_STORAGE"))
        assertEquals(UpdateRefusal.Kind.Blocked, kind(PackageInstaller.STATUS_FAILURE_BLOCKED))
        assertEquals(UpdateRefusal.Kind.Other, kind(PackageInstaller.STATUS_FAILURE_CONFLICT))
        assertEquals(UpdateRefusal.Kind.NoSpace, UpdateRefusal.of(IOException("write failed: ENOSPC (No space left on device)")).kind)
        assertEquals(UpdateRefusal.Kind.Other, UpdateRefusal.of(SecurityException("refused")).kind)
    }

    @Test
    fun `a refused install leaves a report with the words of Android, one kind per reason`() {
        answer(PackageInstaller.STATUS_FAILURE, "INSTALL_FAILED_INTERNAL_ERROR: Permission Denied")
        answer(PackageInstaller.STATUS_FAILURE_STORAGE, "INSTALL_FAILED_INSUFFICIENT_STORAGE", silent = true)
        val reports = store.all()
        assertEquals(2, reports.size)
        val trace = reports.first { "INTERNAL_ERROR" in it.trace }.trace
        assertTrue(trace, trace.startsWith("fr.familia.app.feature.update.UpdateInstallRefused\n"))
        assertTrue(trace, "Permission Denied" in trace && "à la 42" in trace)
        assertNotEquals(reports[0].signature, reports[1].signature)
        reports.forEach { assertTrue(it.signature.matches(Regex("[0-9a-f]{16}"))) }
    }

    @Test
    fun `a phone whose maker refuses the silent way is asked with Android's question from then on`() {
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        assertTrue(ApkInstaller.canInstallSilently(app))
        assertEquals(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED, ApkInstaller.userAction(app))
        answer(PackageInstaller.STATUS_FAILURE_ABORTED, "INSTALL_FAILED_ABORTED: Permission denied", silent = true)
        // Not this version only: every later one would be refused the same way.
        assertFalse(ApkInstaller.canInstallSilently(app))
        assertEquals(PackageInstaller.SessionParams.USER_ACTION_REQUIRED, ApkInstaller.userAction(app))
        // Its system was updated since: tried again.
        ReflectionHelpers.setStaticField(Build::class.java, "FINGERPRINT", "after-the-system-update")
        assertTrue(ApkInstaller.canInstallSilently(app))
    }

    @Test
    fun `a refusal of the maker is not told as a cancel, and a member who says no changes nothing`() {
        answer(PackageInstaller.STATUS_FAILURE_ABORTED, "INSTALL_FAILED_ABORTED: User rejected permissions")
        assertEquals(UpdateRefusal.Kind.Cancelled, ApkInstaller.failed.value?.kind)
        assertFalse(ApkInstaller.refusesSilent(app))
        answer(PackageInstaller.STATUS_FAILURE_ABORTED, "INSTALL_FAILED_ABORTED: Permission denied")
        assertEquals(UpdateRefusal.Kind.Blocked, ApkInstaller.failed.value?.kind)
        assertTrue(ApkInstaller.refusesSilent(app))
    }

    @Test
    fun `a refusal of Play Protect is not told as a cancel, and the silent way stays for the next version`() {
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        ApkInstaller.failureShown()
        val message = "INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed for file:///data/app/vmdl1520424236.tmp"
        answer(PackageInstaller.STATUS_FAILURE_ABORTED, message, silent = true)
        // Nothing on screen in the background: this version is offered when the app opens.
        assertNull(ApkInstaller.failed.value)
        assertEquals(42L, SilentUpdate.refusedVersion(app).value)
        assertTrue(ApkInstaller.canInstallSilently(app))
        answer(PackageInstaller.STATUS_FAILURE_ABORTED, message)
        assertEquals(UpdateRefusal.Kind.Unverified, ApkInstaller.failed.value?.kind)
        assertEquals(R.string.update_failed_unverified, failureBody(ApkInstaller.failed.value))
    }

    @Test
    fun `a success or a question of Android leaves no report`() {
        answer(PackageInstaller.STATUS_SUCCESS)
        answer(PackageInstaller.STATUS_PENDING_USER_ACTION, silent = true)
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun `a cut download leaves no report, a different file does`() {
        UpdateReports.downloadFailed(app, ApkDownloadException("SocketTimeoutException", network = true), 42)
        assertTrue(store.all().isEmpty())
        UpdateReports.downloadFailed(app, ApkDownloadException("Checksum"), 42)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `a full phone during the download is not told as a cut connection, and leaves a report`() {
        val full = downloadFailure(IOException("write failed: ENOSPC (No space left on device)"))
        assertTrue(full.noSpace)
        assertFalse(full.network)
        UpdateReports.downloadFailed(app, full, 42)
        assertEquals(1, store.all().size)
        assertTrue(downloadFailure(java.net.SocketTimeoutException("timeout")).network)
    }

    @Test
    fun `« Installer autrement » opens the downloaded file with the installer of the phone`() {
        val file = SilentUpdate.fileFor(app, 42).apply { parentFile?.mkdirs(); writeText("apk") }
        assertTrue(ApkInstaller.openWithPhoneInstaller(app, file))
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals("application/vnd.android.package-archive", opened.type)
        assertTrue(opened.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertNull(ApkInstaller.failed.value)
    }
}
