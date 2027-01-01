package fr.familia.app.core.album

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.Fam
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.PhotoTurns
import fr.familia.app.core.photo.PrefetchPhotoLink
import fr.familia.app.core.photo.ZoomablePhoto
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.video.VideoPlayerSheet
import fr.familia.app.core.video.VideoThumbnail
import fr.familia.app.feature.photothrow.ThrowButton
import fr.familia.app.feature.photothrow.countsThrowTouches
import fr.familia.app.feature.photothrow.rememberThrowSecret

/** What the photo views can ask for. The defaults do nothing, for previews and screenshots. */
data class PhotoActions(
    val onAdd: (sources: List<String>) -> Unit = {},
    /** The videos chosen with the photos (récit 120), for an album that takes them. */
    val onAddVideos: (sources: List<String>) -> Unit = {},
    val onRemove: (AlbumPhoto) -> Unit = {},
    val onSeeAll: () -> Unit = {},
    val onDismissProblem: () -> Unit = {},
)

/** How many photos the view of the trip or event shows before « Voir les photos ». */
const val PHOTOS_SHOWN_IN_SECTION = 6

/**
 * The photos part of the view of a trip or an event: the newest photos, « Voir les photos » and
 * « Ajouter des photos » for a member who may add some. [emptyText] is said while there is none.
 */
@Composable
fun AlbumPhotosSection(state: AlbumPhotosUiState, actions: PhotoActions, emptyText: String, showSeeAll: Boolean = true) {
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    var playingId by rememberSaveable { mutableStateOf<String?>(null) }
    val opener = LocalAlbumVideoOpener.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.items.isEmpty() && state.sending == 0 && state.videoProgress == null) {
            Text(
                emptyText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PhotoGrid(state.items.take(PHOTOS_SHOWN_IN_SECTION), onOpen = {
            when {
                !it.isVideo -> openedId = it.id
                opener != null -> opener(it.id)
                else -> playingId = it.id
            }
        })
        PhotoStatus(state, actions.onDismissProblem)
        // The full grid is where the film is made, so it opens from the first photo.
        if (showSeeAll && state.items.isNotEmpty()) {
            FamTextButton(pluralStringResource(R.plurals.album_photos_see_all, state.items.size, state.items.size), onClick = actions.onSeeAll)
        }
        if (state.canAdd) AddPhotosButton(state, actions)
    }
    openedId?.let { id ->
        PhotoViewer(state, id, actions.onRemove, onClose = { openedId = null })
    }
    playingId?.let { id -> AlbumVideoPlayer(state, id, actions.onRemove, onClose = { playingId = null }) }
}

/**
 * For a page in a list (a trip): its videos open from the page and not from [AlbumPhotosSection],
 * that may be out of the screen once the phone is turned, and the video closed with it.
 */
@Composable
fun AlbumVideoHost(state: AlbumPhotosUiState, onRemove: (AlbumPhoto) -> Unit, content: @Composable () -> Unit) {
    var playingId by rememberSaveable(key = "album-video") { mutableStateOf<String?>(null) }
    playingId?.let { id -> AlbumVideoPlayer(state, id, onRemove, onClose = { playingId = null }) }
    CompositionLocalProvider(LocalAlbumVideoOpener provides { playingId = it }, content = content)
}

private val LocalAlbumVideoOpener = staticCompositionLocalOf<((id: String) -> Unit)?> { null }

/**
 * A video of the album, the whole screen with its sound (récit 120). Who may remove it, as for a
 * photo (récit 121), finds « Supprimer » in its corner, after a confirmation.
 */
@Composable
fun AlbumVideoPlayer(state: AlbumPhotosUiState, id: String, onRemove: (AlbumPhoto) -> Unit, onClose: () -> Unit) {
    val video = state.videos.firstOrNull { it.id == id }
    // Removed meanwhile (here or on another phone): nothing left to play.
    LaunchedEffect(video) { if (video == null) onClose() }
    if (video == null) return
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    VideoPlayerSheet(video.videoPath, onClose) {
        if (state.canRemove(video)) {
            IconButton(
                onClick = { confirmRemove = true },
                colors = IconButtonDefaults.iconButtonColors(containerColor = Fam.PhotoShade.copy(alpha = 0.55f), contentColor = Fam.OnDark),
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp).size(56.dp).clip(CircleShape),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.album_video_remove))
            }
        }
        if (confirmRemove) {
            FamConfirmDialog(
                title = stringResource(R.string.album_video_remove_title),
                body = stringResource(R.string.album_video_remove_body),
                confirm = stringResource(R.string.album_video_remove_confirm),
                dismiss = stringResource(R.string.album_photo_keep),
                danger = true,
                onConfirm = {
                    confirmRemove = false
                    onRemove(video)
                    onClose()
                },
                onDismiss = { confirmRemove = false },
            )
        }
    }
}

/** Thumbnails three by three, the newest first. Touching one opens it full size, or plays a video. */
@Composable
fun PhotoGrid(photos: List<AlbumPhoto>, onOpen: (AlbumPhoto) -> Unit) {
    val shape = FamRadius.CardShape
    val open = stringResource(R.string.album_photo_open)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { photo ->
                    if (photo.isVideo) {
                        VideoThumbnail(photo.thumbnailPath, { onOpen(photo) }, Modifier.weight(1f).aspectRatio(1f).clip(shape), photo.videoMs)
                    } else {
                        PrefetchPhotoLink(photo.photoPath)
                        StorageImage(
                            path = photo.thumbnailPath,
                            contentDescription = elidedStringResource(R.string.album_photo_by, photo.authorName),
                            modifier = Modifier.weight(1f).aspectRatio(1f).clip(shape)
                                .clickable(onClickLabel = open) { onOpen(photo) },
                        )
                    }
                }
                // A short last row keeps the size of the others.
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** « Encore 2 photos à envoyer » and how far the send is, then what went wrong, if anything. */
@Composable
fun PhotoStatus(state: AlbumPhotosUiState, onDismiss: () -> Unit) {
    state.videoProgress?.let { progress ->
        // Reduced here before it goes (720p): the longest part on the phone.
        Text(stringResource(R.string.album_video_preparing, (progress * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
    if (state.sending > 0) {
        Text(
            pluralStringResource(R.plurals.album_photos_sending, state.sending, state.sending),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.sent == 0) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(progress = { state.sendProgress }, modifier = Modifier.fillMaxWidth())
        }
    }
    val problem = state.problem ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (problem) {
                PhotoProblem.SendFailed -> stringResource(R.string.album_photos_send_failed)
                PhotoProblem.Unreadable -> stringResource(R.string.album_photos_unreadable)
                PhotoProblem.Refused -> stringResource(R.string.album_photos_refused)
                PhotoProblem.TooMany -> stringResource(R.string.album_photos_too_many, state.maxPerMember)
                PhotoProblem.RemoveFailed -> stringResource(R.string.album_photos_remove_failed)
                PhotoProblem.VideoTooLong -> stringResource(R.string.album_video_too_long)
                PhotoProblem.VideoTooBig -> stringResource(R.string.album_video_too_big)
                PhotoProblem.TooManyVideos -> stringResource(R.string.album_video_too_many)
            },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        FamTextButton(stringResource(R.string.album_photos_ok), onClick = onDismiss)
    }
}

/**
 * Opens the photo picker of Android (no permission needed), up to the places left. In an album
 * that takes videos (récit 120) it shows the videos too: the photos chosen go to
 * [PhotoActions.onAdd], the videos to [PhotoActions.onAddVideos].
 */
@Composable
fun rememberAddPhotos(state: AlbumPhotosUiState, actions: PhotoActions): () -> Unit {
    val withVideos = state.canAddVideos
    // The picker needs a limit of 2 or more; the ViewModel keeps only what fits.
    val max = maxOf(2, state.placesLeft + state.videoPlacesLeft)
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max)) { uris ->
        keepPhotoAccess(context, uris)
        val (videos, photos) = uris.partition { withVideos && context.contentResolver.getType(it)?.startsWith("video/") == true }
        if (photos.isNotEmpty()) actions.onAdd(photos.map { it.toString() })
        if (videos.isNotEmpty()) actions.onAddVideos(videos.map { it.toString() })
    }
    val kind = if (withVideos) ActivityResultContracts.PickVisualMedia.ImageAndVideo else ActivityResultContracts.PickVisualMedia.ImageOnly
    return { picker.launch(PickVisualMediaRequest(kind)) }
}

@Composable
fun AddPhotosButton(state: AlbumPhotosUiState, actions: PhotoActions) {
    val pick = rememberAddPhotos(state, actions)
    FamButton(
        stringResource(if (state.canAddVideos) R.string.album_photos_or_videos_add else R.string.album_photos_add),
        onClick = pick,
        modifier = Modifier.fillMaxWidth(),
        enabled = state.placesLeft > 0 || state.videoPlacesLeft > 0,
        kind = FamButtonKind.Secondary,
        icon = Icons.Outlined.AddPhotoAlternate,
    )
    PlacesLeftLine(state)
}

/**
 * « Encore N places » or « 30 photos au plus », and the videos left when the album takes some:
 * under the button, or alone when the button floats (photos A).
 */
@Composable
fun PlacesLeftLine(state: AlbumPhotosUiState) {
    val placesLeft = state.placesLeft
    Text(
        if (placesLeft > 0) {
            pluralStringResource(R.plurals.album_photos_places_left, placesLeft, placesLeft)
        } else {
            stringResource(R.string.album_photos_full, state.maxPerMember)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (state.canAddVideos) {
        val left = state.videoPlacesLeft
        Text(
            if (left > 0) pluralStringResource(R.plurals.album_videos_places_left, left, left) else stringResource(R.string.album_videos_full),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The photos full size, one per page, starting at [startId]. Who may remove the photo shown
 * ([AlbumPhotosUiState.canRemove]) finds « Supprimer » in its menu « ⋯ », after a confirmation.
 */
@Composable
fun PhotoViewer(state: AlbumPhotosUiState, startId: String, onRemove: (AlbumPhoto) -> Unit, onClose: () -> Unit) {
    val photos = state.photos
    val start = photos.indexOfFirst { it.id == startId }
    // Removed meanwhile (here or on another phone): nothing left to show.
    LaunchedEffect(start) { if (start < 0) onClose() }
    if (start < 0) return
    val pager = rememberPagerState(initialPage = start) { photos.size }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                val current = photos.getOrNull(pager.currentPage)
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FamTextButton(stringResource(R.string.album_photo_close), onClick = onClose, icon = Icons.Outlined.Close)
                    Text(
                        current?.let { elidedStringResource(R.string.album_photo_by, it.authorName) }.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    // Récit 121: in a menu « ⋯ », for its author, a responsible adult of the child
                    // who added it or the admin principal; never on the photo of another adult.
                    if (current != null && state.canRemove(current)) {
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(56.dp)) {
                                Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.album_photo_more))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.album_photo_remove)) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        confirmRemove = true
                                    },
                                    modifier = Modifier.heightIn(min = 56.dp),
                                )
                            }
                        }
                    }
                }
                // The photos on either side load too, so swiping on a weak network shows them at once.
                // Lancer une photo (PRODUIT-10): 5 quick touches show « ✨ Lancer », hidden otherwise.
                val secret = rememberThrowSecret()
                val turns = remember { PhotoTurns() }
                Box(Modifier.weight(1f).fillMaxWidth().countsThrowTouches(secret)) {
                    HorizontalPager(pager, Modifier.fillMaxSize(), key = { photos[it].id }, beyondViewportPageCount = 1) { page ->
                        val photo = photos[page]
                        // Pinch, double touch, move once zoomed, as in the gazette (l'admin, 29/11).
                        ZoomablePhoto(
                            photo.photoPath,
                            elidedStringResource(R.string.album_photo_by, photo.authorName),
                            load = turns.mayLoad(photo.photoPath, photos.getOrNull(pager.currentPage)?.photoPath),
                            onSettled = { turns.settle(photo.photoPath) },
                        )
                    }
                    ThrowButton(secret, photos.getOrNull(pager.currentPage)?.photoPath)
                }
                Text(
                    stringResource(R.string.album_photo_position, pager.currentPage + 1, photos.size),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(16.dp),
                )
                val toRemove = current
                if (confirmRemove && toRemove != null) {
                    FamConfirmDialog(
                        title = stringResource(R.string.album_photo_remove_title),
                        body = stringResource(R.string.album_photo_remove_body),
                        confirm = stringResource(R.string.album_photo_remove_confirm),
                        dismiss = stringResource(R.string.album_photo_keep),
                        danger = true,
                        onConfirm = {
                            confirmRemove = false
                            onRemove(toRemove)
                        },
                        onDismiss = { confirmRemove = false },
                    )
                }
            }
        }
    }
}
