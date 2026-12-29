package fr.familia.app.core.photo

import fr.familia.app.core.theme.Fam
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.feature.photothrow.ThrowButton
import fr.familia.app.feature.photothrow.countsThrowTouches
import fr.familia.app.feature.photothrow.rememberThrowSecret

/**
 * The photos of [paths] alone on black, the whole screen (retour du 29/11): no text, no comment.
 * Pinch to zoom up to 5 times, one finger moves a zoomed photo, a double touch zooms and comes back.
 * Several photos: a swipe goes from one to the next, « 2 / 4 » on top. The cross of 56 dp, the back
 * arrow or the back gesture close it.
 */
@Composable
fun FullScreenPhotos(paths: List<String>, start: Int, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, (paths.size - 1).coerceAtLeast(0))) { paths.size }
        val turns = remember { PhotoTurns() }
        // Lancer une photo (PRODUIT-10): 5 quick touches show « ✨ Lancer », hidden otherwise.
        val secret = rememberThrowSecret()
        Box(Modifier.fillMaxSize().background(Fam.PhotoShade).countsThrowTouches(secret)) {
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                val path = paths[page]
                ZoomablePhoto(path, load = turns.mayLoad(path, paths.getOrNull(pager.currentPage)), onSettled = { turns.settle(path) })
            }
            IconButton(
                onClick = onClose,
                colors = IconButtonDefaults.iconButtonColors(containerColor = Fam.PhotoShade.copy(alpha = 0.55f), contentColor = Fam.OnDark),
                modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp).size(56.dp).clip(CircleShape),
            ) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.photo_viewer_close))
            }
            ThrowButton(secret, paths.getOrNull(pager.currentPage))
            if (paths.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${paths.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Fam.OnDark,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Fam.PhotoShade.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Opens [FullScreenPhotos] from anywhere a photo shows: [open] with the photos and the one touched. */
class FullScreenOpener internal constructor(
    private val shown: MutableState<Pair<List<String>, Int>?>,
    /** « Voir en plein écran », for TalkBack. */
    internal val label: String,
) {
    fun open(paths: List<String>, start: Int = 0) {
        if (paths.isNotEmpty()) shown.value = paths to start
    }
}

/**
 * Every photo, at a touch, the whole screen with its zoom (l'admin, 29/11: « toutes les photos, au
 * clic, doivent pouvoir se voir en plein écran avec zoom possible »). Hosts the viewer here.
 */
@Composable
fun rememberFullScreenPhotos(): FullScreenOpener {
    val shown = remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    shown.value?.let { (paths, start) -> FullScreenPhotos(paths, start, onClose = { shown.value = null }) }
    val label = stringResource(R.string.feed_photo_open)
    return remember(label) { FullScreenOpener(shown, label) }
}

/** A touch on this photo opens [paths] in full screen at [index], said « Voir en plein écran ». */
fun Modifier.opensFullScreen(opener: FullScreenOpener, paths: List<String>, index: Int = 0): Modifier =
    clickable(onClickLabel = opener.label) { opener.open(paths, index) }

/** The zoom of a photo shown big: [zoomed] says when « Taille normale » is useful, [reset] goes back. */
class PhotoZoom {
    internal var scale by mutableFloatStateOf(1f)
    internal var offset by mutableStateOf(Offset.Zero)
    val zoomed: Boolean get() = scale > 1f

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }
}

/**
 * One photo that zooms. One finger on a photo not zoomed is left to the pager, so a swipe still
 * goes to the next photo; two fingers, or one on a zoomed photo, move and zoom it.
 */
@Composable
fun ZoomablePhoto(path: String, contentDescription: String? = null, load: Boolean = true, onSettled: () -> Unit = {}) {
    val description = contentDescription ?: stringResource(R.string.photo_full_screen)
    Zoomable(remember { PhotoZoom() }) { modifier -> SharpeningPhoto(path, description, modifier, load, onSettled) }
}

/**
 * A photo shown big, whole. Its 400 px thumbnail, already on the phone from the grid or the card,
 * shows at once, and the big photo comes over it with a short fade (audit design, 03/12): no wheel
 * on black for a photo already seen small. The wheel shows only while there is nothing yet, after
 * 0.4 s, or at once for a photo without thumbnail.
 *
 * [load] false: the thumbnail alone for now ([PhotoTurns]). [onSettled]: the big photo shows, or cannot.
 */
@Composable
fun SharpeningPhoto(path: String, contentDescription: String, modifier: Modifier = Modifier, load: Boolean = true, onSettled: () -> Unit = {}) {
    val thumb = remember(path) { thumbnailOf(path) }
    var thumbShown by remember(path) { mutableStateOf(false) }
    var bigShown by remember(path) { mutableStateOf(false) }
    Box(modifier) {
        if (thumb != null && !bigShown) {
            StorageImage(
                thumb,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Fit,
                showLoading = false,
                onLoaded = { thumbShown = true },
                placeholder = false,
                first = true,
            )
        }
        if (load) {
            StorageImage(
                path,
                contentDescription,
                Modifier.matchParentSize(),
                contentScale = ContentScale.Fit,
                showLoading = when {
                    thumb == null -> true
                    thumbShown -> false
                    else -> null
                },
                onFailed = onSettled,
                onLoaded = {
                    bigShown = true
                    onSettled()
                },
                placeholder = !thumbShown,
                first = true,
            )
        }
    }
}

/**
 * Which photos of a pager may download: the one looked at has the whole network for itself, then
 * those on either side come, so the next swipe is ready.
 */
class PhotoTurns {
    private val settled = mutableStateMapOf<String, Unit>()

    fun settle(path: String) {
        settled[path] = Unit
    }

    fun mayLoad(path: String, current: String?): Boolean = path == current || path in settled || current == null || current in settled
}

/**
 * The 400 px thumbnail kept next to the photo at [path] in Storage: every photo of the app is
 * `{name}.jpg` with its `{name}-thumb.jpg` (storage.rules). Null for a path of another shape.
 */
internal fun thumbnailOf(path: String): String? =
    if (path.endsWith(".jpg") && !path.endsWith("-thumb.jpg")) path.removeSuffix(".jpg") + "-thumb.jpg" else null

/**
 * [content] (given the modifier that zooms it) fills the screen: pinch up to [maxZoom] times, a
 * double touch zooms toward the place touched and comes back, one finger moves a zoomed photo.
 * [onTap]: a single touch (a viewer shows or hides its buttons).
 */
@Composable
fun Zoomable(zoom: PhotoZoom, maxZoom: Float = MAX_ZOOM, onTap: (() -> Unit)? = null, content: @Composable (Modifier) -> Unit) {
    var area by remember { mutableStateOf(IntSize.Zero) }
    // Never moved past the edges of the zoomed photo.
    fun bounded(value: Offset, scale: Float): Offset {
        val maxX = area.width * (scale - 1f) / 2f
        val maxY = area.height * (scale - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .pointerInput(onTap) {
                detectTapGestures(
                    onTap = onTap?.let { tap -> { _ -> tap() } },
                    onDoubleTap = { at ->
                        if (zoom.zoomed) {
                            zoom.reset()
                        } else {
                            // Toward the place touched.
                            val center = Offset(area.width / 2f, area.height / 2f)
                            val target = DOUBLE_TAP_ZOOM.coerceAtMost(maxZoom)
                            zoom.scale = target
                            zoom.offset = bounded((center - at) * (target - 1f), target)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers > 1 || zoom.zoomed) {
                            val scale = (zoom.scale * event.calculateZoom()).coerceIn(1f, maxZoom)
                            zoom.offset = if (scale == 1f) Offset.Zero else bounded(zoom.offset + event.calculatePan(), scale)
                            zoom.scale = scale
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        content(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
        )
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
