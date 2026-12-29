package fr.familia.app.core.album

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.Fam
import androidx.compose.foundation.clickable
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PrefetchPhotoLink
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.video.VideoThumbnail
import java.time.Instant

/** The blue of the pages of the trips (photos A), here so the album of the family does not depend on the trips. */
private val TripSky = Fam.TripSky

/** The photos of one day of a trip album, under [label] (« Mar. 13 avril · Port-Joie », photos A). */
data class AlbumDay(val label: String, val photos: List<AlbumPhoto>)

/**
 * All the photos of an album, newest first, with « Ajouter des photos » on top. [actionsBar] holds
 * the help button of the module. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    title: String,
    state: AlbumPhotosUiState,
    actions: PhotoActions,
    onBack: () -> Unit,
    /** Opened on this photo once it is there (« Il y a N ans », récit 36). */
    startPhotoId: String? = null,
    /** The album of a trip only (photos A): the line under the title, « Voyage · 24 photos de 3 voyageurs ». */
    subtitle: String? = null,
    /** The album of a trip only: the photos by day, 3 columns; null keeps one grid, as the albums of the family. */
    days: List<AlbumDay>? = null,
    /** The album of a trip only: the small face of who added a photo; null for none. */
    faceOf: ((AlbumPhoto) -> Member?)? = null,
    /** The album of a trip only: « + Ajouter des photos » floats over the photos, the blue of the trips behind. */
    tripLook: Boolean = false,
    actionsBar: @Composable () -> Unit = {},
    // Last, so a trailing lambda stays the top of the album.
    top: @Composable () -> Unit = {},
) {
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    var playingId by rememberSaveable { mutableStateOf<String?>(null) }
    val open: (AlbumPhoto) -> Unit = { if (it.isVideo) playingId = it.id else openedId = it.id }
    var startDone by rememberSaveable { mutableStateOf(startPhotoId == null) }
    LaunchedEffect(state.photos, startPhotoId) {
        if (!startDone && state.photos.any { it.id == startPhotoId }) {
            openedId = startPhotoId
            startDone = true
        }
    }
    val pick = rememberAddPhotos(state, actions)
    Scaffold(
        containerColor = if (tripLook) TripSky else MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (tripLook && state.canAdd && (state.placesLeft > 0 || state.videoPlacesLeft > 0)) {
                FamiliaFab(stringResource(if (state.canAddVideos) R.string.album_photos_or_videos_add else R.string.album_photos_add), onClick = pick)
            }
        },
        topBar = {
            FamiliaTopBar(
                title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onClick = onBack) },
                actions = { actionsBar() },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = if (days != null) GridCells.Fixed(3) else GridCells.Adaptive(minSize = 112.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = ClaySpacing.screen, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "top", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    top()
                    SlideshowButton(state.photos)
                    PhotoStatus(state, actions.onDismissProblem)
                    if (state.canAdd) {
                        if (tripLook) PlacesLeftLine(state) else AddPhotosButton(state, actions)
                    }
                }
            }
            if (days == null) {
                items(state.items, key = { it.id }) { photo -> AlbumCell(photo, faceOf) { open(photo) } }
            } else {
                days.forEach { day ->
                    item(key = "day-${day.label}", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            day.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                        )
                    }
                    items(day.photos, key = { it.id }) { photo -> AlbumCell(photo, faceOf) { open(photo) } }
                }
                // Room for the floating button over the last photos.
                item(key = "end", span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(FamiliaFabDefaults.ListBottomSpace)) }
            }
        }
    }
    openedId?.let { id -> PhotoViewer(state, id, actions.onRemove, onClose = { openedId = null }) }
    playingId?.let { id -> AlbumVideoPlayer(state, id, actions.onRemove, onClose = { playingId = null }) }
}

/** One photo of the grid, with the small face of who added it when [faceOf] gives one (photos A). */
@Composable
private fun AlbumCell(photo: AlbumPhoto, faceOf: ((AlbumPhoto) -> Member?)?, onOpen: () -> Unit) {
    if (photo.isVideo) {
        // A video: ▶ and its length (récit 120), touched it plays the whole screen.
        Box(Modifier.aspectRatio(1f).clip(FamRadius.CardShape)) {
            VideoThumbnail(photo.thumbnailPath, onOpen, Modifier.matchParentSize(), photo.videoMs)
            faceOf?.invoke(photo)?.let { MemberAvatar(it, Modifier.align(Alignment.BottomStart).padding(5.dp), size = 22.dp) }
        }
        return
    }
    Box(Modifier.aspectRatio(1f).clip(FamRadius.CardShape).clickable(onClickLabel = stringResource(R.string.album_photo_open), onClick = onOpen)) {
        PrefetchPhotoLink(photo.photoPath)
        StorageImage(
            path = photo.thumbnailPath,
            contentDescription = elidedStringResource(R.string.album_photo_by, photo.authorName),
            modifier = Modifier.matchParentSize(),
        )
        // The description already names who added it: the face is drawn only.
        faceOf?.invoke(photo)?.let { MemberAvatar(it, Modifier.align(Alignment.BottomStart).padding(5.dp), size = 22.dp) }
    }
}

/** Fictional photos for previews and screenshots: the grey boxes stand for the photos. */
fun previewAlbumPhotos(folder: String = "trips/1", count: Int = 8, sending: Int = 0): AlbumPhotosUiState = AlbumPhotosUiState(
    photos = (1..count).map { n ->
        val author = if (n % 2 == 0) "a" to "Camille" else "b" to "Inès"
        AlbumPhoto(folder, author.first, author.second, n, Instant.parse("2027-08-02T10:00:00Z").plusSeconds(n * 60L))
    },
    currentMemberId = "a",
    canAdd = true,
    sending = sending,
)

@FamiliaPreviews
@Composable
private fun AlbumScreenPreview() {
    FamiliaTheme { Surface { AlbumScreen("Photos", previewAlbumPhotos(), PhotoActions(), {}) } }
}
