package fr.familia.app.feature.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.R
import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.feature.feed.FeedSocialEnv
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** One album of Albums v2, any kind (récit 130): its photos in a grid, 30 at a time. */
@Serializable
data class AlbumGridDestination(val albumKey: String)

data class AlbumGridUiState(
    val loading: Boolean = true,
    /** Null once the album is gone (its last photo removed, its event removed) or not mine to see. */
    val album: IndexedAlbum? = null,
    val photos: List<IndexedPhoto> = emptyList(),
    /** Whether a next page may come. */
    val more: Boolean = false,
    val loadingMore: Boolean = false,
)

/**
 * The photos of [albumKey], newest first, a page of 30 at a time as the grid scrolls (spec Albums
 * v2, Performance n° 2). The album document is followed live: when its count changes (a photo
 * added, moved or removed), the grid is read again from the top.
 */
class AlbumGridViewModel(
    private val index: AlbumIndexRepository?,
    private val memberId: String,
    albumKey: String,
) : ViewModel() {
    private val state = MutableStateFlow(AlbumGridUiState(loading = index != null))
    val uiState: StateFlow<AlbumGridUiState> = state.asStateFlow()

    private var cursor: Any? = null
    private var paging: Job? = null

    init {
        if (index != null) {
            viewModelScope.launch {
                index.observeAlbum(albumKey)
                    .distinctUntilChanged()
                    .catch { e -> if (e is CancellationException) throw e else emit(null) }
                    .collect { album ->
                        val before = state.value.album
                        state.update { it.copy(album = album) }
                        when {
                            album == null -> state.update { AlbumGridUiState(loading = false) }
                            before == null || before.photoCount != album.photoCount || before.coverThumb != album.coverThumb -> reload(album)
                        }
                    }
            }
        }
    }

    private fun reload(album: IndexedAlbum) {
        paging?.cancel()
        cursor = null
        state.update { it.copy(photos = emptyList(), more = true) }
        load(album)
    }

    /** The next page, when the grid comes near its end. */
    fun loadMore() {
        val album = state.value.album ?: return
        if (!state.value.more || state.value.loadingMore) return
        load(album)
    }

    private fun load(album: IndexedAlbum) {
        val repository = index ?: return
        state.update { it.copy(loadingMore = true) }
        paging = viewModelScope.launch {
            val page = try {
                repository.photoPage(album, memberId, cursor)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No network or not allowed: what is there stays, nothing more is asked.
                state.update { it.copy(loading = false, loadingMore = false, more = false) }
                return@launch
            }
            cursor = page.next
            state.update { current ->
                current.copy(
                    loading = false,
                    loadingMore = false,
                    photos = (current.photos + page.photos).distinctBy { it.key },
                    more = page.next != null,
                )
            }
        }
    }
}

/**
 * An album (maquette albums-v2 écran 2): « ✨ Moments · 14 photos » and nothing else for Moments
 * (l'admin, 30/11), its link to the event or the trip otherwise, then the grid of thumbnails,
 * never the photos themselves. A touch opens the photo full screen. An event or a trip shows
 * « ＋ Ajouter des photos », which opens its album where photos are sent. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumGridScreen(
    state: AlbumGridUiState,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    /** The event or the trip of the album; null for Moments and an album made by hand. */
    onOpenRef: (() -> Unit)?,
    /** « ＋ Ajouter des photos »: null where photos are not sent from (Moments, an album made by hand). */
    onAdd: (() -> Unit)?,
    /** The J'aime of the gazette, under a photo opened full screen; null without Firebase. */
    social: FeedSocialEnv? = null,
    memberOf: (String) -> Member? = { null },
) {
    val album = state.album
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    val grid = rememberLazyGridState()
    val fab = rememberFabScroll()
    val nearEnd by remember { derivedStateOf { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= grid.layoutInfo.totalItemsCount - 10 } }
    LaunchedEffect(nearEnd, state.photos.size, state.more) { if (nearEnd && state.more) onLoadMore() }
    Scaffold(
        topBar = {
            FamiliaTopBar(
                title = { Text(album?.let { albumTitle(it) } ?: stringResource(R.string.albums_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
        floatingActionButton = {
            if (album != null && onAdd != null) FamiliaFab(stringResource(R.string.album_grid_add), onAdd, expanded = fab.expanded)
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                album == null -> EmptyState(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = stringResource(R.string.album_grid_gone_title),
                    body = stringResource(R.string.album_grid_gone_body),
                    action = { ClayLink(stringResource(R.string.empty_go_back), onClick = onBack) },
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    state = grid,
                    modifier = Modifier.fillMaxSize().nestedScroll(fab.connection),
                    contentPadding = PaddingValues(
                        start = ClaySpacing.screen,
                        end = ClaySpacing.screen,
                        top = 8.dp,
                        bottom = if (onAdd != null) FamiliaFabDefaults.ListBottomSpace else 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item(key = "head", span = { GridItemSpan(maxLineSpan) }) { AlbumHead(album, onOpenRef) }
                    itemsIndexed(state.photos, key = { _, photo -> photo.key }) { index, photo ->
                        StorageImage(
                            path = photo.thumbPath,
                            contentDescription = stringResource(R.string.album_photo_by, photo.authorName),
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClickLabel = stringResource(R.string.album_photo_open)) { opened = index },
                        )
                    }
                }
            }
        }
    }
    opened?.let { start ->
        // Gone meanwhile (the album read again from the top): nothing is opened.
        if (start < state.photos.size) {
            AlbumPhotoViewer(
                photos = state.photos,
                start = start,
                total = album?.photoCount ?: state.photos.size,
                onLoadMore = onLoadMore,
                onClose = { opened = null },
                social = social,
                memberOf = memberOf,
            )
        }
    }
}

/** « ✨ Moments · 14 photos », and the link to the event or the trip. */
@Composable
private fun AlbumHead(album: IndexedAlbum, onOpenRef: (() -> Unit)?) {
    val tone = kindTone(album.kind)
    val count = pluralStringResource(R.plurals.trip_photo_count, album.photoCount, album.photoCount)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            Text(
                "${kindLabel(album.kind)} · $count",
                color = tone.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(15.dp))
                    .background(tone.pale)
                    .heightIn(min = 30.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            if (onOpenRef != null) {
                ClayLink(
                    stringResource(if (album.kind == AlbumKind.Trip) R.string.album_grid_open_trip else R.string.album_grid_open_event),
                    onClick = onOpenRef,
                )
            }
        }
        if (album.photoCount == 0) {
            Text(
                stringResource(R.string.album_grid_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
