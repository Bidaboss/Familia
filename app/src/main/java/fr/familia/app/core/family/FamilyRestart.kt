package fr.familia.app.core.family

import android.content.Context
import android.content.Intent
import kotlin.system.exitProcess

/**
 * Plusieurs familles (récit 145): opens the app again on the family just chosen. Every screen,
 * listener and copy kept in memory belongs to the family left, so the app starts again from
 * scratch rather than mixing them; the copy on the phone (Firestore cache) is kept.
 */
fun restartOnFamily(context: Context, extras: android.os.Bundle? = null) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    val component = launch.component ?: return
    context.startActivity(Intent.makeRestartActivityTask(component).apply { extras?.let { putExtras(it) } })
    exitProcess(0)
}

/**
 * A notification of [noticeFamilyId] (null: the family of today) tapped while [openFamily] is
 * open: true when the app must first open that family. Only for a member of several families: a
 * member of one family only ever gets the notices of the family of today, which is open.
 */
fun mustSwitchFor(noticeFamilyId: String?, openFamily: String?): Boolean =
    (noticeFamilyId ?: FamilyRoot.ROOT_FAMILY) != (openFamily ?: FamilyRoot.ROOT_FAMILY)
