package fr.familia.app.core.ui

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/**
 * The phone's « Échelle de durée d'animation » (Options pour les développeurs, or Accessibilité ›
 * Supprimer les animations): 0 when the animations are off. One place for the whole app (AUDIT-7, 17/12).
 */
fun animatorScale(context: Context): Float =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

/** True when the member turned the animations off on the phone: the screens then stay still. */
fun animationsOff(context: Context): Boolean = animatorScale(context) == 0f

/** True when TalkBack reads the screen by touch: nothing then moves or leaves by itself. */
fun talkBackOn(context: Context): Boolean =
    (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true
