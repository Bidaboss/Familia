package fr.familia.app.feature.feed

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamRadius

/*
 * A card of the gazette that grows into its detail (maquette « tablette et carte », partie 2, 04/12).
 * The card leaves its place and grows to the whole screen in 300 ms, corners 16 → 0; its photo
 * slides to its place in the detail; the text of the card fades out in 100 ms, the detail's comes
 * in over 200 ms after 100 ms. « ← » brings it back the same way in 250 ms. Animations turned off on
 * the phone: a plain crossfade of 150 ms, nothing grows.
 */

/** Material 3 « emphasized decelerate », to open: cubic-bezier(0.05, 0.7, 0.1, 1). */
internal val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Material 3 « emphasized accelerate », to close: cubic-bezier(0.3, 0, 0.8, 0.15). */
internal val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

internal const val CARD_OPEN_MILLIS = 300
internal const val CARD_CLOSE_MILLIS = 250
private const val CARD_TEXT_OUT_MILLIS = 100
private const val DETAIL_TEXT_IN_MILLIS = 200
private const val REDUCED_FADE_MILLIS = 150

/**
 * Where a card is drawn during the growth: the shared scope of the gazette, the visibility of this
 * copy (the card in the list, or the detail), and the key of its card. Null outside of the gazette
 * (a preview, the Accueil without detail): the cards are then drawn as before.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
internal class FeedShared(
    val scope: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val key: String,
    /** True while the detail opens, false while it closes: each way has its curve. */
    val opening: () -> Boolean,
)

internal val LocalFeedShared = staticCompositionLocalOf<FeedShared?> { null }

/** Whether the phone turned animations off (« Supprimer les animations »): no growth then. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    return remember {
        preview || Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** The fade of the detail itself: in after the card, out before it. Reduced: 150 ms each way. */
internal fun detailEnter(reduced: Boolean): EnterTransition =
    if (reduced) fadeIn(tween(REDUCED_FADE_MILLIS)) else fadeIn(tween(DETAIL_TEXT_IN_MILLIS, delayMillis = CARD_TEXT_OUT_MILLIS))

internal fun detailExit(reduced: Boolean): ExitTransition =
    if (reduced) fadeOut(tween(REDUCED_FADE_MILLIS)) else fadeOut(tween(CARD_TEXT_OUT_MILLIS))

/** The card in the list: it leaves fast when it opens, and comes back as the detail closes. */
internal fun cardEnter(reduced: Boolean): EnterTransition =
    if (reduced) fadeIn(tween(REDUCED_FADE_MILLIS)) else fadeIn(tween(DETAIL_TEXT_IN_MILLIS, delayMillis = CARD_TEXT_OUT_MILLIS / 2))

internal fun cardExit(reduced: Boolean): ExitTransition =
    if (reduced) fadeOut(tween(REDUCED_FADE_MILLIS)) else fadeOut(tween(CARD_TEXT_OUT_MILLIS))

@OptIn(ExperimentalSharedTransitionApi::class)
private fun boundsTransform(opening: () -> Boolean) = BoundsTransform { _, _ ->
    if (opening()) tween<Rect>(CARD_OPEN_MILLIS, easing = EmphasizedDecelerate) else tween<Rect>(CARD_CLOSE_MILLIS, easing = EmphasizedAccelerate)
}

/**
 * The bounds of the whole card, shared by the card in the list and the background of the detail
 * (« carte-$key »). [detail]: this copy is the detail, square at the end; the card keeps its 16 dp.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.feedSharedCard(shared: FeedShared?, detail: Boolean): Modifier {
    shared ?: return this
    with(shared.scope) {
        val corner by shared.visibility.transition.animateDp(label = "cardCorner") { state ->
            // The card at its place and the detail before it grows are round; the full detail is square.
            val square = (state == EnterExitState.Visible) == detail
            if (square) 0.dp else FamRadius.Card
        }
        return this@feedSharedCard.sharedBounds(
            rememberSharedContentState("carte-${shared.key}"),
            shared.visibility,
            enter = if (detail) detailEnter(false) else cardEnter(false),
            exit = if (detail) detailExit(false) else cardExit(false),
            boundsTransform = boundsTransform(shared.opening),
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(corner)),
        )
    }
}

/**
 * The photo of a card, which slides to its place in the detail (« photo-$key »). One photo is the
 * same image on both sides ([morph] false: sharedElement, drawn once); a mosaic becomes the large
 * photo of the detail, so it morphs (sharedBounds, crossfade).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.feedSharedPhoto(morph: Boolean): Modifier {
    val shared = LocalFeedShared.current ?: return this
    with(shared.scope) {
        val state = rememberSharedContentState("photo-${shared.key}")
        val bounds = boundsTransform(shared.opening)
        return if (morph) {
            this@feedSharedPhoto.sharedBounds(state, shared.visibility, boundsTransform = bounds)
        } else {
            this@feedSharedPhoto.sharedElement(state, shared.visibility, boundsTransform = bounds)
        }
    }
}
