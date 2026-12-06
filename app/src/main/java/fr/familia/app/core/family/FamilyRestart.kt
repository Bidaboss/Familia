package fr.familia.app.core.family

import android.content.Context
import android.content.Intent
import kotlin.system.exitProcess

/**
 * Plusieurs familles (récit 145): opens the app again on the family just chosen. Every screen,
 * listener and copy kept in memory belongs to the family left, so the app starts again from
 * scratch rather than mixing them; the copy on the phone (Firestore cache) is kept.
 */
fun restartOnFamily(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    val component = launch.component ?: return
    context.startActivity(Intent.makeRestartActivityTask(component))
    exitProcess(0)
}
