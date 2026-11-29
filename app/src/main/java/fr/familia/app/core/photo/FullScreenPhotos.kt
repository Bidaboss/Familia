package fr.familia.app.core.photo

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                ZoomablePhoto(paths[page])
            }
            IconButton(
                onClick = onClose,
                colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.55f), contentColor = Color.White),
                modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp).size(56.dp).clip(CircleShape),
            ) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.photo_viewer_close))
            }
            if (paths.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${paths.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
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

/**
 * One photo that zooms. One finger on a photo not zoomed is left to the pager, so a swipe still
 * goes to the next photo; two fingers, or one on a zoomed photo, move and zoom it.
 */
@Composable
fun ZoomablePhoto(path: String, contentDescription: String? = null) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    // Never moved past the edges of the zoomed photo.
    fun bounded(value: Offset, zoom: Float): Offset {
        val maxX = area.width * (zoom - 1f) / 2f
        val maxY = area.height * (zoom - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { at ->
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            // Toward the place touched.
                            val center = Offset(area.width / 2f, area.height / 2f)
                            scale = DOUBLE_TAP_ZOOM
                            offset = bounded((center - at) * (DOUBLE_TAP_ZOOM - 1f), DOUBLE_TAP_ZOOM)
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
                        if (fingers > 1 || scale > 1f) {
                            val zoom = (scale * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                            offset = if (zoom == 1f) Offset.Zero else bounded(offset + event.calculatePan(), zoom)
                            scale = zoom
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        StorageImage(
            path,
            contentDescription ?: stringResource(R.string.photo_full_screen),
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentScale = ContentScale.Fit,
            showLoading = true,
        )
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
