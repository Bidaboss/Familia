package fr.familia.app.feature.albums

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.model.Member
import kotlinx.serialization.Serializable
import java.time.YearMonth

/** « Albums », from Tout Familia (R1 bis). */
@Serializable
data object AlbumsDestination

/** Connects « Albums » to the albums the server keeps (Albums v2, récit 130). */
@Composable
fun AlbumsRoute(
    container: AppContainer?,
    currentMember: Member,
    onBack: () -> Unit,
    onOpenAlbum: (IndexedAlbum) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onOpenTrips: (() -> Unit)? = null,
    /** « Photos de la gazette » of a month (récit 71): the Bonnes nouvelles, not in the index. */
    onOpenFeedPhotos: (YearMonth) -> Unit = {},
) {
    val today = familyToday()
    val viewModel: AlbumListViewModel = viewModel(
        key = "albums-$today",
        factory = viewModelFactory {
            initializer { AlbumListViewModel(container?.albumIndexRepository, container?.goodNewsRepository, currentMember.id, today) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AlbumsByMonthScreen(state, today, onBack, viewModel::setFilter, viewModel::setQuery, onOpenAlbum, onOpenMonth, onOpenFeedPhotos, onOpenTrips)
}

/** Connects one album to its photos, 30 at a time. */
@Composable
fun AlbumGridRoute(
    container: AppContainer?,
    currentMember: Member,
    albumKey: String,
    onBack: () -> Unit,
    onOpenRef: (IndexedAlbum) -> Unit,
    onAdd: (IndexedAlbum) -> Unit,
) {
    val viewModel: AlbumGridViewModel = viewModel(
        key = "album-$albumKey",
        factory = viewModelFactory {
            initializer { AlbumGridViewModel(container?.albumIndexRepository, currentMember.id, albumKey) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val album = state.album
    val fromAlbum = album?.takeIf { it.kind == AlbumKind.Event || it.kind == AlbumKind.Trip }
    AlbumGridScreen(
        state = state,
        onBack = onBack,
        onLoadMore = viewModel::loadMore,
        onOpenRef = fromAlbum?.let { { onOpenRef(it) } },
        onAdd = fromAlbum?.let { { onAdd(it) } },
    )
}
