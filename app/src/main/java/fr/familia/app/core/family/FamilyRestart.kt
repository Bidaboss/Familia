package fr.familia.app.core.family

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Build
import android.window.SplashScreen
import kotlin.system.exitProcess

/** Set on the intent of [restartOnFamily]: the app opens again on another family, not a real opening. */
const val EXTRA_FAMILY_RESTART = "fr.familia.app.FAMILY_RESTART"

/**
 * True once, for the start that follows [restartOnFamily] (read by MainActivity): the opening
 * animation, the tree and the welcome, is for a real opening only. Tapping a trip or an event of the
 * other family used to replay it, as if the app had been opened again (retour d'essai, 07/12).
 */
object FamilyRestartStart {
    @Volatile
    private var pending = false

    /** Called by MainActivity when its intent carries [EXTRA_FAMILY_RESTART] and nothing is restored. */
    fun mark() {
        pending = true
    }

    /** True the first time it is asked after [mark], then false. */
    fun consume(): Boolean {
        val was = pending
        pending = false
        return was
    }
}

/** Whether the welcome plays: « Longue » chosen, and never on a restart for another family. */
fun playsWelcome(longChosen: Boolean, familyRestart: Boolean): Boolean = longChosen && !familyRestart

/**
 * Plusieurs familles (récit 145): opens the app again on the family just chosen. Every screen,
 * listener and copy kept in memory belongs to the family left, so the app starts again from
 * scratch rather than mixing them; the copy on the phone (Firestore cache) is kept.
 */
fun restartOnFamily(context: Context, extras: android.os.Bundle? = null) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    val component = launch.component ?: return
    val intent = Intent.makeRestartActivityTask(component).apply {
        extras?.let { putExtras(it) }
        putExtra(EXTRA_FAMILY_RESTART, true)
    }
    // Android 13 and later: the start screen is its color alone (no tree growing), as for a page that changes.
    val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ActivityOptions.makeBasic().setSplashScreenStyle(SplashScreen.SPLASH_SCREEN_STYLE_SOLID_COLOR).toBundle()
    } else {
        null
    }
    context.startActivity(intent, options)
    exitProcess(0)
}

/**
 * A notification of [noticeFamilyId] (null: the family of today) tapped while [openFamily] is
 * open: true when the app must first open that family. Only for a member of several families: a
 * member of one family only ever gets the notices of the family of today, which is open.
 */
fun mustSwitchFor(noticeFamilyId: String?, openFamily: String?): Boolean =
    (noticeFamilyId ?: FamilyRoot.ROOT_FAMILY) != (openFamily ?: FamilyRoot.ROOT_FAMILY)
