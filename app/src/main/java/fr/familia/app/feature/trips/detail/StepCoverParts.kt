package fr.familia.app.feature.trips.detail

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.feature.trips.CoverSearch
import fr.familia.app.feature.trips.PlaceCover
import fr.familia.app.feature.trips.map.GeoPoint
import kotlinx.coroutines.launch

private val CoverBlue = Color(0xFF17333F)
private val CoverCream = Color(0xFFFBF5EA)

/**
 * Récit 140: the photo of a step at the top of its page, the one chosen when there is one, else the
 * one found automatically; for who may change the trip, the cream round « Photo de l'étape » at the
 * top right, as on the photo of the trip.
 */
@Composable
internal fun StepCoverBanner(row: TimelineRow.Destination, actions: TimelineActions, landscape: fr.familia.app.core.model.TripLandscape) {
    val step = row.step
    val change = actions.onStepCover
    var sheetOpen by rememberSaveable(step.id) { mutableStateOf(false) }
    var albumOpen by rememberSaveable(step.id) { mutableStateOf(false) }
    val chosen = actions.stepCovers[step.id]
    val name = placeName(step)
    val point = step.lat?.let { lat -> step.lng?.let { GeoPoint(lat, it) } }
    val photos = actions.placePhotos
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searching by remember(step.id) { mutableStateOf(false) }
    // « Chercher une photo automatiquement » (DESIGN-3, 03/12): forget the answer kept for the place,
    // ask again, then every cover of this place shows what was found.
    val searchAgain: () -> Unit = {
        if (photos != null && !searching) {
            searching = true
            Toast.makeText(context, R.string.step_cover_searching, Toast.LENGTH_SHORT).show()
            scope.launch {
                try {
                    photos.forget(name, point?.lat, point?.lng)
                    val found = photos.of(name, point?.lat, point?.lng)
                    CoverSearch.again(name)
                    if (found == null) Toast.makeText(context, context.getString(R.string.step_cover_none, name), Toast.LENGTH_LONG).show()
                } finally {
                    searching = false
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp))) {
        PlaceCover(
            place = name,
            point = point,
            landscape = landscape,
            photos = photos,
            chosen = rememberShownCover(chosen),
            modifier = Modifier.fillMaxWidth().height(170.dp),
            creditAlignment = Alignment.BottomStart,
        )
        if (change != null) {
            IconButton(
                onClick = { sheetOpen = true },
                enabled = !actions.choosingStepCover,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(56.dp),
            ) {
                Icon(
                    Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.step_cover_sheet_title),
                    tint = CoverBlue.copy(alpha = if (actions.choosingStepCover) 0.5f else 1f),
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(CoverCream.copy(alpha = 0.95f)).padding(11.dp),
                )
            }
        }
    }
    if (sheetOpen && change != null) {
        StepCoverSheet(
            hasAlbum = actions.tripPhotos.isNotEmpty(),
            hasChosen = chosen != null,
            canSearch = photos != null && !searching,
            onGallery = { uri -> change(step.id, StepCoverChoice.Gallery(uri)) },
            onSearch = searchAgain,
            onAlbum = { albumOpen = true },
            onAuto = { change(step.id, StepCoverChoice.Auto) },
            onDismiss = { sheetOpen = false },
        )
    }
    if (albumOpen && change != null) {
        AlbumCoverSheet(
            photos = actions.tripPhotos,
            onPick = { photo ->
                albumOpen = false
                change(step.id, StepCoverChoice.Album(photo))
            },
            onDismiss = { albumOpen = false },
        )
    }
}

/** « Photo de l'étape »: the gallery of the phone, a new automatic search, the photos of the trip, and the photo found again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepCoverSheet(
    hasAlbum: Boolean,
    hasChosen: Boolean,
    canSearch: Boolean,
    onGallery: (String) -> Unit,
    onSearch: () -> Unit,
    onAlbum: () -> Unit,
    onAuto: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val gallery = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { fr.familia.app.core.photo.keepPhotoAccess(context, listOf(it)) }
        uri?.let { onGallery(it.toString()) }
        onDismiss()
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.step_cover_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            )
            SheetRow(Icons.Outlined.PhotoLibrary, stringResource(R.string.trip_cover_sheet_gallery)) {
                gallery.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            // DESIGN-3: under the gallery, while the step shows the photo found automatically (or the drawing).
            if (!hasChosen && canSearch) {
                SheetRow(Icons.Outlined.Refresh, stringResource(R.string.step_cover_sheet_search)) {
                    onDismiss()
                    onSearch()
                }
            }
            if (hasAlbum) {
                SheetRow(Icons.Outlined.PhotoAlbum, stringResource(R.string.step_cover_sheet_album)) {
                    onDismiss()
                    onAlbum()
                }
            }
            if (hasChosen) {
                SheetRow(Icons.Outlined.AutoAwesome, stringResource(R.string.step_cover_sheet_auto)) {
                    onDismiss()
                    onAuto()
                }
            }
        }
    }
}

/** The photos already added to the trip, three by line; a touch puts one on the step. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumCoverSheet(photos: List<AlbumPhoto>, onPick: (AlbumPhoto) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.step_cover_sheet_album),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            items(photos, key = { it.id }) { photo ->
                StorageImage(
                    path = photo.thumbnailPath,
                    contentDescription = stringResource(R.string.album_photo_by, photo.authorName),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.step_cover_pick)) { onPick(photo) },
                )
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null)
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}
