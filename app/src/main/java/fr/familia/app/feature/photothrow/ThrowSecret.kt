package fr.familia.app.feature.photothrow

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.feature.secrets.TapCounter
import kotlinx.coroutines.delay

/**
 * The secret of the throw (maquette v3, écran A): 5 quick touches on a photo shown big. The first
 * ones zoom and come back as before (the double touch of the viewer is untouched: the touches are
 * only counted, never taken); at the 5th, a little rain of stars, a short vibration, and « ✨ Lancer »
 * stays until the photo closes. With TalkBack the button is always there, or it could not be reached.
 */
@Stable
class ThrowSecret internal constructor(talkBack: Boolean) {
    private val counter = TapCounter(needed = 5)

    /** « ✨ Lancer » is shown, until the viewer closes. */
    var shown by mutableStateOf(talkBack)
        private set

    /** Counts the rains of stars: each 5th touch starts one. */
    var rains by mutableIntStateOf(0)
        private set

    internal fun onTouch(atMs: Long) {
        if (counter.onTap(atMs)) {
            shown = true
            rains++
        }
    }
}

/** The secret of one viewer; null when nothing can be thrown (« Voir comme », no Firebase). */
@Composable
fun rememberThrowSecret(): ThrowSecret? {
    val toss = LocalPhotoThrow.current ?: return null
    val context = LocalContext.current
    return remember(toss) { ThrowSecret(talkBackOn(context)) }
}

/** Counts the touches on the photo for [secret], without taking them from the zoom or the pager. */
fun Modifier.countsThrowTouches(secret: ThrowSecret?): Modifier =
    if (secret == null) {
        this
    } else {
        pointerInput(secret) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                secret.onTouch(down.uptimeMillis)
            }
        }
    }

/**
 * Over a viewer: the rain of stars at the 5th touch and « ✨ Lancer » at the bottom right, which
 * throws [path] (null for a video: no button). [album]: its name on the other phone, if known.
 */
@Composable
fun BoxScope.ThrowButton(
    secret: ThrowSecret?,
    path: String?,
    album: String? = null,
    /** Above what the viewer already shows at the bottom (author, J'aime). */
    above: Dp = 0.dp,
) {
    if (secret == null) return
    val context = LocalContext.current
    val tick = rememberTick()
    var raining by remember { mutableStateOf(false) }
    LaunchedEffect(secret.rains) {
        if (secret.rains == 0) return@LaunchedEffect
        tick()
        raining = true
        delay(RAIN_MS)
        raining = false
    }
    if (raining) Sparkles(Modifier.fillMaxSize(), count = 24, still = animationsOff(context), seed = secret.rains)
    var throwing by remember { mutableStateOf<String?>(null) }
    if (secret.shown && path != null) {
        FamButton(
            stringResource(R.string.photo_throw_button),
            onClick = { throwing = path },
            kind = FamButtonKind.Secondary,
            leading = "✨",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(if (above > 0.dp) Modifier.padding(bottom = above) else Modifier.safeDrawingPadding())
                .padding(16.dp),
        )
    }
    throwing?.let { photo -> PhotoThrowStage(photo, album, onClose = { throwing = null }) }
}

private fun talkBackOn(context: Context): Boolean =
    (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true

private const val RAIN_MS = 1_400L
