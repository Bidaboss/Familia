package fr.familia.app.feature.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Debug builds only (workflow « Mise à jour silencieuse »): installs the APK already placed in
 * cache/updates/familia-<versionCode>.apk the way the app does in the background, silent = true.
 * The workflow then checks that the new version is installed without any dialog.
 */
class SilentUpdateProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val versionCode = intent.getStringExtra("versionCode")?.toLongOrNull() ?: return
        val pending = goAsync()
        Thread {
            try {
                ApkInstaller.install(context, SilentUpdate.fileFor(context, versionCode), silent = true, versionCode = versionCode)
            } catch (e: Exception) {
                android.util.Log.e("SilentUpdateProbe", "Install failed", e)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
