package fr.familia.app.feature.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.core.data.AppConfigOfflineException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** « Retélécharger Familia » (30/12): the installed version may be taken again, from a fresh file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RedownloadTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val update = AppUpdate("1.0.8", ApkFile("releases/familia-8.apk", 3, "0"), 8)
    private var asked = 0
    private val updater = InAppUpdater(context, scope) { asked++; awaitCancellation() }

    @Before
    fun allowInstalls() = shadowOf(context.packageManager).setCanRequestPackageInstalls(true)

    @After
    fun stop() = scope.cancel()

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) Thread.sleep(10)
        assertTrue(condition())
    }

    @Test
    fun `it asks first, and downloads nothing before the answer`() {
        updater.askRedownload()
        assertEquals(UpdateStep.Redownload(RedownloadState.Confirm), updater.step)
        updater.leaveRedownload()
        assertEquals(UpdateStep.Idle, updater.step)
        assertEquals(0, asked)
    }

    @Test
    fun `the file kept on the phone is forgotten and downloaded again`() {
        val kept = SilentUpdate.fileFor(context, 8).apply { parentFile?.mkdirs(); writeText("old") }
        updater.askRedownload()
        updater.redownload { update }
        waitFor { asked == 1 }
        assertFalse(kept.exists())
        assertTrue(updater.step is UpdateStep.Downloading)
        assertTrue(updater.redownloading)
    }

    @Test
    fun `without network or without a version, it says so and can be tried again`() {
        updater.redownload { throw AppConfigOfflineException() }
        waitFor { updater.step == UpdateStep.Redownload(RedownloadState.Offline) }
        updater.redownload { null }
        waitFor { updater.step == UpdateStep.Redownload(RedownloadState.Failed) }
        assertEquals(0, asked)
    }

    @Test
    fun `given up while it looks for the latest version, nothing starts`() {
        updater.redownload { awaitCancellation() }
        updater.leaveRedownload()
        assertEquals(UpdateStep.Idle, updater.step)
    }

    @Test
    fun `the permission is asked before, and the download goes on after it`() {
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        updater.redownload { update }
        waitFor { updater.step == UpdateStep.AskPermission(update) }
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        updater.resumeAfterSetting()
        waitFor { asked == 1 }
        assertTrue(updater.redownloading)
    }

    @Test
    fun `an ordinary update does not speak of downloading again`() {
        updater.start(update)
        assertFalse(updater.redownloading)
    }
}
