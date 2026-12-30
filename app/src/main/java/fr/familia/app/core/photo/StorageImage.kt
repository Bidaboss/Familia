package fr.familia.app.core.photo

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** The Storage of the app, given once by FamiliaApp. Null in previews and screenshots. */
val LocalPhotoStorage = staticCompositionLocalOf<PhotoStorage?> { null }

/** Whether the phone has the network, given once by MainActivity: a photo that failed tries again when it comes back. */
val LocalOnline = compositionLocalOf { true }

/** Goes up when the member pulls to refresh (AUDIT-8): a photo that could not load asks its link again. */
val LocalPhotoRetry = compositionLocalOf { 0 }

/**
 * A photo kept in Storage at [path]. A photo already seen shows at once from the phone, even with a
 * weak or no network: its last link is kept ([PhotoStorage.knownUrl]) and the image cache does not
 * ask the server again (FamiliaApplication). A photo that cannot load shows a picture drawing on
 * the clay background, never an empty box. In previews, the clay background alone.
 */
@Composable
fun StorageImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    /**
     * A small wheel while the photo comes: always for a photo shown big (viewer, slideshow); null,
     * the default, shows it for any photo of 96 dp or more that takes over 0.4 s (retour du 17/11,
     * « des loaders quand un chargement est un peu long »), never on a small thumbnail.
     */
    showLoading: Boolean? = null,
    /** Told once the photo cannot load, so a slideshow can go on to the next one. */
    onFailed: () -> Unit = {},
    /** Told when the photo shows, even after a failure (the network came back). */
    onLoaded: () -> Unit = {},
    /** Told the size of the photo once it shows, to draw something at a place of it. */
    onSize: (Size) -> Unit = {},
    /** Shown only, the file never changes: the light sepia of the old photos (récit 131). */
    colorFilter: ColorFilter? = null,
    /**
     * The clay background while the photo comes and the drawing when it cannot load. False for a
     * layer over or under another photo (the thumbnail under the big photo of [ZoomablePhoto]).
     */
    placeholder: Boolean = true,
    /** The photo just touched, shown big: its link is asked before those of the thumbnails. */
    first: Boolean = false,
) {
    val storage = LocalPhotoStorage.current
    val online = LocalOnline.current
    val retry = LocalPhotoRetry.current
    var url by remember(path, storage) { mutableStateOf(storage?.knownUrl(path)) }
    var asked by remember(path, storage) { mutableStateOf(false) }
    var failed by remember(path, storage) { mutableStateOf(false) }
    var loaded by remember(path, storage) { mutableStateOf(false) }
    val showFailed = failed || (asked && url == null)
    var big by remember { mutableStateOf(false) }
    var waited by remember(path, storage) { mutableStateOf(false) }
    LaunchedEffect(path, storage) {
        delay(LOADING_DELAY_MILLIS)
        waited = true
    }
    val density = LocalDensity.current
    val wheel = showLoading ?: (big && waited)
    val failedNow by rememberUpdatedState(onFailed)
    LaunchedEffect(showFailed) { if (showFailed) failedNow() }
    // Asked again when the network comes back: a photo never seen then shows without leaving the screen.
    LaunchedEffect(path, storage, online, retry) {
        val photos = storage ?: return@LaunchedEffect
        if (online) failed = false
        val link = try {
            val turn = when {
                first -> PhotoTurn.Now
                // Already shown from its known link: this only checks it.
                photos.knownUrl(path) != null -> PhotoTurn.Later
                else -> PhotoTurn.Normal
            }
            photos.downloadUrl(path, turn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline: the link known from before, if any. Removed: forgotten, so the drawing.
            photos.knownUrl(path)
        }
        // A new link gets its own try, even after the old one failed.
        if (link != url) failed = false
        url = link
        asked = true
    }
    // The description is on the box, not on the image: TalkBack reads it while the photo comes or
    // cannot load too, and a photo one touches is never read « bouton » and nothing else.
    val described = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    } else {
        Modifier
    }
    Box(
        modifier
            .then(described)
            .onSizeChanged { size -> big = with(density) { minOf(size.width, size.height).toDp() } >= LOADING_MIN_SIZE }
            .then(if (placeholder) Modifier.background(MaterialTheme.colorScheme.surfaceVariant) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val shown = url
        if (shown != null && !failed) {
            AsyncImage(
                model = shown,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = contentScale,
                colorFilter = colorFilter,
                onError = { failed = true },
                onSuccess = {
                    failed = false
                    loaded = true
                    onSize(it.painter.intrinsicSize)
                    onLoaded()
                },
            )
        } else if (showFailed && placeholder) {
            PhotoMissing()
        }
        if (wheel && !loaded && !showFailed && storage != null) {
            CircularProgressIndicator(Modifier.size(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, strokeWidth = 3.dp)
        }
    }
}

/** A photo already on the phone shows within this: no wheel that flashes. */
private const val LOADING_DELAY_MILLIS = 400L

/** Below this, a thumbnail of a grid or a list: the clay background is enough. */
private val LOADING_MIN_SIZE = 96.dp

/** What a photo that cannot load shows: a picture drawing in the soft ink of the theme. */
@Composable
private fun PhotoMissing() {
    Icon(
        Icons.Outlined.Image,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.size(40.dp),
    )
}

/**
 * Asks ahead the link of the big photo at [path] whose thumbnail shows in a grid: touched, it only
 * has its file left to download, without a first round trip to Storage. The link alone, never the
 * file, once for good (it is kept on the phone), after the thumbnails, and not for a thumbnail that
 * only passes while one scrolls.
 */
@Composable
fun PrefetchPhotoLink(path: String) {
    val storage = LocalPhotoStorage.current ?: return
    LaunchedEffect(path, storage) {
        if (storage.knownUrl(path) != null) return@LaunchedEffect
        delay(LINK_AHEAD_DELAY_MILLIS)
        try {
            storage.downloadUrl(path, PhotoTurn.Later)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Asked again when the photo is touched.
        }
    }
}

/** A thumbnail that stays on the screen this long may be touched. */
private const val LINK_AHEAD_DELAY_MILLIS = 600L

/**
 * Puts the photo at [path] in the image cache without showing it, for the next photo of a
 * diaporama: on a weak network it is there when its turn comes.
 */
@Composable
fun PrefetchStorageImage(path: String) {
    val storage = LocalPhotoStorage.current ?: return
    val context = LocalContext.current
    LaunchedEffect(path, storage) {
        val url = try {
            storage.downloadUrl(path)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@LaunchedEffect
        }
        Coil.imageLoader(context).enqueue(ImageRequest.Builder(context).data(url).build())
    }
}
