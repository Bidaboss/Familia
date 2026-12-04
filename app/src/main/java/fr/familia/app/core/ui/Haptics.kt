package fr.familia.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * A short vibration under the finger when a gesture is taken (audit design, 03/12: none in the app
 * before): a J'aime given, a reaction chosen, a photo picked by a long press, a thing ticked in the
 * suitcase, a publication sent. Follows the phone's « vibration au toucher » setting.
 */
@Composable
fun rememberTick(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) { { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
}
