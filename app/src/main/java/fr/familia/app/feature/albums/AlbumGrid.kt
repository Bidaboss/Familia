package fr.familia.app.feature.albums

import fr.familia.app.feature.whoisit.WhoIsItNamedFace
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.R
import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.album.PhotoSource
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.Reloads
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PrefetchPhotoLink
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamButtonTone
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.SkeletonGrid
import fr.familia.app.core.ui.WriteSent
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.core.ui.sendWrite
import fr.familia.app.core.video.videoDurationLabel
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.families.FamilyMark
import fr.familia.app.feature.feed.publish.LocalAddGrimaces
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** One album of Albums v2, any kind (récit 130): its photos in a grid, 30 at a time. */
@Serializable
data class AlbumGridDestination(
    val albumKey: String,
    /** Plusieurs familles (récit 145): the other family this album is of; null: the open one. */
    val familyId: String? = null,
)

/** The page of [album]: an album of another family than [openFamilyId] opens over the open one. */
fun albumGridDestination(album: IndexedAlbum, openFamilyId: String?): AlbumGridDestination =
    AlbumGridDestination(album.key, album.family?.id?.takeIf { it != openFamilyId })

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
    private val events: EventRepository? = null,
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
                            // A cover chosen by hand changes no photo: the grid stays where it is.
                            before == null || before.photoCount != album.photoCount ||
                                (before.coverThumb != album.coverThumb && before.coverPhotoKey == album.coverPhotoKey) -> reload(album)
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

    private val messageQueue = Channel<AlbumGridEvent>(Channel.BUFFERED)

    /** What the screen tells once a write is done: « 3 photos déplacées vers … · Annuler », a failure. */
    val messages: Flow<AlbumGridEvent> = messageQueue.receiveAsFlow()

    private val albumReloads = Reloads()

    /** Every album I see, for « Déplacer N photos »; null when they could not be read (REG-120). */
    val albums: StateFlow<List<IndexedAlbum>?> = albumReloads.states<List<IndexedAlbum>?>(emptyList()) {
        index?.observeAlbums(memberId)?.map<List<IndexedAlbum>, List<IndexedAlbum>?> { it }
            ?.catch { e -> if (e is CancellationException) throw e else emit(null) }
            ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun retryAlbums() = albumReloads.again()

    private val pastEventsUntil = MutableStateFlow<LocalDate?>(null)

    /** « Déplacer N photos » opens: from now on [pastEvents] reads the events up to [today]. */
    fun readPastEvents(today: LocalDate) {
        pastEventsUntil.value = today
    }

    /**
     * The events of the last year, for the albums still empty of « Déplacer N photos ». Empty until
     * [readPastEvents], so that looking at an album reads none, and when they cannot be read.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pastEvents: StateFlow<List<Event>> = pastEventsUntil.flatMapLatest { today ->
        if (today == null || events == null) return@flatMapLatest flowOf(emptyList())
        events.observeBetween(today.minusYears(PAST_EVENTS_YEARS), today)
            .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Moves [photos] to [choice] in one write, making the album first when it is a new one;
     * [title] names it in the message, which offers to put them back.
     */
    fun move(photos: List<IndexedPhoto>, choice: MoveChoice, title: String, today: LocalDate) {
        val repository = index ?: return
        val from = state.value.album ?: return
        if (photos.isEmpty()) return
        viewModelScope.launch {
            val sent = sendWrite(WRITE_TIMEOUT_MILLIS) {
                val to = when (choice) {
                    is MoveChoice.To -> choice.album.key
                    is MoveChoice.New -> repository.createAlbum(choice.title, memberId, today)
                }
                messageQueue.trySend(AlbumGridEvent.Target(to))
                repository.movePhotos(photos.associate { it.key to to }, memberId)
            }
            messageQueue.send(
                when (sent) {
                    null -> AlbumGridEvent.Failed
                    WriteSent.Queued -> AlbumGridEvent.Queued
                    WriteSent.Accepted -> AlbumGridEvent.Moved(photos.size, title, photos.associate { it.key to from.key })
                },
            )
        }
    }

    /** « Annuler »: each photo goes back to the album it left. */
    fun undo(back: Map<String, String>) {
        val repository = index ?: return
        viewModelScope.launch {
            if (sendWrite(WRITE_TIMEOUT_MILLIS) { repository.movePhotos(back, memberId) } == null) messageQueue.send(AlbumGridEvent.Failed)
        }
    }

    /** Removes [photos] in one write (a publication's photo leaves the publication too). */
    fun delete(photos: List<IndexedPhoto>) {
        val repository = index ?: return
        if (photos.isEmpty()) return
        viewModelScope.launch {
            val sent = sendWrite(WRITE_TIMEOUT_MILLIS) { repository.deletePhotos(photos) }
            messageQueue.send(
                when (sent) {
                    null -> AlbumGridEvent.Failed
                    WriteSent.Queued -> AlbumGridEvent.Queued
                    WriteSent.Accepted -> AlbumGridEvent.Deleted(photos.size)
                },
            )
        }
    }

    /** « Renommer l'album » of an album made by hand. */
    fun rename(title: String) {
        val repository = index ?: return
        val album = state.value.album ?: return
        viewModelScope.launch {
            if (sendWrite(WRITE_TIMEOUT_MILLIS) { repository.renameAlbum(album.key, title) } == null) messageQueue.send(AlbumGridEvent.Failed)
        }
    }

    /** « Mettre en couverture » [photoKey], or back to the automatic cover with null (récit 136). */
    fun setCover(photoKey: String?) {
        val repository = index ?: return
        val album = state.value.album ?: return
        if (album.coverPhotoKey == photoKey) return
        viewModelScope.launch {
            messageQueue.send(
                when (sendWrite(WRITE_TIMEOUT_MILLIS) { repository.setCover(album.key, photoKey) }) {
                    null -> AlbumGridEvent.Failed
                    WriteSent.Queued -> AlbumGridEvent.Queued
                    WriteSent.Accepted -> AlbumGridEvent.CoverSet(photoKey != null)
                },
            )
        }
    }

    /** « Supprimer l'album » made by hand: its photos go back where they came from (the server). */
    fun deleteAlbum() {
        val repository = index ?: return
        val album = state.value.album ?: return
        viewModelScope.launch {
            when (sendWrite(WRITE_TIMEOUT_MILLIS) { repository.deleteAlbum(album.key) }) {
                null -> messageQueue.send(AlbumGridEvent.Failed)
                else -> messageQueue.send(AlbumGridEvent.AlbumDeleted)
            }
        }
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

    private companion object {
        /** Offline, a write waits in the queue: told « envoyé dès le retour du réseau » after this. */
        const val WRITE_TIMEOUT_MILLIS = 5_000L
    }
}

/** What the grid tells after a write. */
sealed interface AlbumGridEvent {
    /** The album the photos go to, to remember among « Derniers albums utilisés ». */
    data class Target(val albumKey: String) : AlbumGridEvent

    /** « 3 photos déplacées vers [title] · Annuler »; [back] puts each one back. */
    data class Moved(val count: Int, val title: String, val back: Map<String, String>) : AlbumGridEvent

    data class Deleted(val count: Int) : AlbumGridEvent

    data object AlbumDeleted : AlbumGridEvent

    /** « Couverture changée », or « Couverture automatique » when [chosen] is false. */
    data class CoverSet(val chosen: Boolean) : AlbumGridEvent

    data object Queued : AlbumGridEvent

    data object Failed : AlbumGridEvent
}

/** What the grid offers to do with photos, and who may (spec Albums v2, Droits). */
data class AlbumGridActions(
    val rights: (IndexedPhoto) -> AlbumPhotoRights = { AlbumPhotoRights.None },
    /** « Déplacer N photos » opens: what only it needs is read now. */
    val onChooseTarget: () -> Unit = {},
    /** Albums a photo may go to, for « Déplacer N photos ». */
    val targets: List<IndexedAlbum> = emptyList(),
    val recent: List<String> = emptyList(),
    /** The albums could not be read: « Réessayer » in the sheet; null when they were. */
    val onRetryTargets: (() -> Unit)? = null,
    val today: LocalDate = LocalDate.now(),
    val onMove: (List<IndexedPhoto>, MoveChoice, String) -> Unit = { _, _, _ -> },
    val onDelete: (List<IndexedPhoto>) -> Unit = {},
    /** « Renommer » an album made by hand: its creator only. */
    val onRename: ((String) -> Unit)? = null,
    /** « Supprimer l'album » made by hand: its creator or the admin principal. */
    val onDeleteAlbum: (() -> Unit)? = null,
    /** « Changer la couverture » (récit 136): a photo's key, or null for the automatic one; null: not mine to change. */
    val onSetCover: ((String?) -> Unit)? = null,
)

/**
 * An album (maquette albums-v2 écran 2): « ✨ Moments · 14 photos » and nothing else for Moments
 * (l'admin, 30/11), its link to the event or the trip otherwise, then the grid of thumbnails,
 * never the photos themselves. A touch opens the photo full screen. An event or a trip shows
 * « ＋ Ajouter des photos », which opens its album where photos are sent.
 *
 * A long touch on a photo I may move or remove starts the selection (spec, « Sélection multiple et
 * déplacement »): a touch then ticks or unticks, the bar says « N sélectionnées » and « Tout », the
 * photos of other adults turn grey with a padlock, and « 📁 Déplacer vers un autre album » and
 * « 🗑 Supprimer » show when every photo ticked allows them. Stateless but for the selection.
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
    actions: AlbumGridActions = AlbumGridActions(),
    /** The photos ticked at first (previews and tests); none on the phone. */
    initialSelection: List<String> = emptyList(),
    /** The threads of the gazette cards of an event or a trip: « 💬 Commentaires · N » after the grid. */
    commentThreads: List<CommentThread> = emptyList(),
    /** The mark of the other family this album is of (récit 145); null: the open one. */
    family: FamilyTag? = null,
    /** The named faces of a « Qui est-ce ? », shown on it full screen. */
    facesOf: (IndexedPhoto) -> Flow<List<WhoIsItNamedFace>> = { flowOf(emptyList()) },
) {
    var commentsOpen by rememberSaveable { mutableStateOf(false) }
    val album = state.album
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedKeys by rememberSaveable { mutableStateOf(initialSelection) }
    // The photos the sheets act on: the selection, or the one of the full screen.
    var moving by remember { mutableStateOf<List<IndexedPhoto>?>(null) }
    var deleting by remember { mutableStateOf<List<IndexedPhoto>?>(null) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var removingAlbum by rememberSaveable { mutableStateOf(false) }
    // « Changer la couverture »: the grid where one touch picks the photo, then « Valider ».
    var choosingCover by rememberSaveable { mutableStateOf(false) }
    var coverChoice by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = choosingCover) { choosingCover = false }
    val selected = remember(selectedKeys, state.photos) { state.photos.filter { it.key in selectedKeys } }
    val selecting = selectedKeys.isNotEmpty()
    val grid = rememberLazyGridState()
    val fab = rememberFabScroll()
    val nearEnd by remember { derivedStateOf { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= grid.layoutInfo.totalItemsCount - 10 } }
    LaunchedEffect(nearEnd, state.photos.size, state.more) { if (nearEnd && state.more) onLoadMore() }
    // A photo gone meanwhile (moved, removed) leaves the selection; the last one ends it.
    LaunchedEffect(state.photos) {
        if (state.photos.isNotEmpty() || !state.loadingMore) selectedKeys = selectedKeys.filter { key -> state.photos.any { it.key == key } }
    }
    BackHandler(enabled = selecting) { selectedKeys = emptyList() }
    fun toggle(photo: IndexedPhoto) {
        selectedKeys = if (photo.key in selectedKeys) selectedKeys - photo.key else selectedKeys + photo.key
    }
    val canMoveAll = selected.isNotEmpty() && selected.all { actions.rights(it).move }
    val canDeleteAll = selected.isNotEmpty() && selected.all { actions.rights(it).remove }
    val selectionTitle = pluralStringResource(R.plurals.album_selected, selected.size, selected.size)
    GlassPage(
        title = when {
            choosingCover -> stringResource(R.string.album_cover_choose_title)
            selecting -> selectionTitle
            else -> album?.let { albumTitle(it) } ?: stringResource(R.string.albums_title)
        },
        onBack = onBack,
        modifier = Modifier.nestedScroll(fab.connection),
        fullWidth = true, // A wide grid shows more photos (DESIGN-4).
        navigationIcon = if (choosingCover) {
            {
                IconButton(onClick = { choosingCover = false }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.album_cover_cancel))
                }
            }
        } else if (selecting) {
            {
                IconButton(onClick = { selectedKeys = emptyList() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.album_selection_end))
                }
            }
        } else {
            null
        },
        actions = {
            when {
                choosingCover -> Unit
                selecting -> FamTextButton(stringResource(R.string.album_select_all), tone = FamButtonTone.Family, onClick = { selectedKeys = state.photos.filter { actions.rights(it).any }.map { it.key } })
                album != null && (actions.onRename != null || actions.onDeleteAlbum != null || (actions.onSetCover != null && album.photoCount > 0)) ->
                    AlbumMenu(
                        onRename = actions.onRename?.let { { renaming = true } },
                        onDelete = actions.onDeleteAlbum?.let { { removingAlbum = true } },
                        onChangeCover = actions.onSetCover?.takeIf { album.photoCount > 0 }?.let {
                            {
                                coverChoice = album.coverPhotoKey
                                selectedKeys = emptyList()
                                choosingCover = true
                            }
                        },
                        onAutomaticCover = actions.onSetCover?.takeIf { album.coverPhotoKey != null }?.let { set -> { set(null) } },
                    )
            }
        },
        bottomBar = {
            if (choosingCover) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormSubmitButton(
                        stringResource(R.string.album_cover_validate),
                        onClick = {
                            actions.onSetCover?.invoke(coverChoice)
                            choosingCover = false
                        },
                        enabled = coverChoice != null && coverChoice != album?.coverPhotoKey,
                    )
                }
            } else if (selecting && (canMoveAll || canDeleteAll)) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canMoveAll) FormSubmitButton("📁 " + stringResource(R.string.album_move_selection), onClick = { moving = selected })
                    if (canDeleteAll) {
                        GlassButton("🗑 " + stringResource(R.string.album_photo_remove), onClick = { deleting = selected }, danger = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> SkeletonGrid(Modifier.fillMaxSize().padding(4.dp))
                album == null -> GlassInk {
                    EmptyState(
                        icon = Icons.Outlined.PhotoLibrary,
                        title = stringResource(R.string.album_grid_gone_title),
                        body = stringResource(R.string.album_grid_gone_body),
                        action = { ClayLink(stringResource(R.string.empty_go_back), onClick = onBack) },
                        modifier = Modifier.padding(16.dp).creamGlass(),
                    )
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    state = grid,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = ClaySpacing.screen,
                        end = ClaySpacing.screen,
                        top = 8.dp,
                        bottom = if (onAdd != null) FamiliaFabDefaults.ListBottomSpace else 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                        if (choosingCover) CoverHint() else AlbumHead(album, onOpenRef, family)
                    }
                    itemsIndexed(state.photos, key = { _, photo -> photo.key }) { index, photo ->
                        val mine = actions.rights(photo).any
                        GridPhoto(
                            photo = photo,
                            selecting = selecting || choosingCover,
                            selected = if (choosingCover) photo.key == coverChoice else photo.key in selectedKeys,
                            allowed = mine || choosingCover,
                            onClick = {
                                when {
                                    choosingCover -> coverChoice = photo.key
                                    !selecting -> opened = index
                                    mine -> toggle(photo)
                                }
                            },
                            onLongClick = if (mine && !choosingCover) ({ toggle(photo) }) else null,
                        )
                    }
                    // After the grid (l'admin, 30/11 16 h 02): the comments of the gazette cards of the album.
                    if (social != null && commentThreads.isNotEmpty() && !selecting && !choosingCover) {
                        item(key = "comments", span = { GridItemSpan(maxLineSpan) }) {
                            AlbumCommentsCard(commentThreads, social) { commentsOpen = true }
                        }
                    }
                }
            }
            if (!selecting && !choosingCover && album != null && onAdd != null) {
                FamiliaFab(
                    stringResource(R.string.album_grid_add),
                    onClick = onAdd,
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
    opened?.let { start ->
        // Gone meanwhile (the album read again from the top): nothing is opened.
        if (start < state.photos.size) {
            val addGrimaces = LocalAddGrimaces.current
            AlbumPhotoViewer(
                photos = state.photos,
                start = start,
                total = album?.photoCount ?: state.photos.size,
                onLoadMore = onLoadMore,
                onClose = { opened = null },
                social = social,
                memberOf = memberOf,
                rights = actions.rights,
                facesOf = facesOf,
                onMove = { photo ->
                    opened = null
                    moving = listOf(photo)
                },
                onDelete = { photo ->
                    opened = null
                    deleting = listOf(photo)
                },
                onSetCover = actions.onSetCover?.let { set -> { photo: IndexedPhoto -> set(photo.key) } },
                coverKey = album?.coverPhotoKey,
                onGrimaces = addGrimaces?.let { add ->
                    { photo: IndexedPhoto ->
                        opened = null
                        add(photo.path)
                    }
                },
            )
        }
    }
    if (commentsOpen && social != null && commentThreads.isNotEmpty()) {
        AlbumCommentsSheet(commentThreads, social, onClose = { commentsOpen = false })
    }
    moving?.let { photos ->
        LaunchedEffect(Unit) { actions.onChooseTarget() }
        // The album of the « Qui est-ce ? » takes back only one of them, as the rules ask.
        val targets = actions.targets.filter { it.kind != AlbumKind.WhoIsIt || photos.all { photo -> photo.source == PhotoSource.WhoIsIt } }
        val titles = targets.associate { it.key to albumTitle(it) }
        MovePhotosSheet(
            count = photos.size,
            targets = targets,
            recent = actions.recent,
            onRetry = actions.onRetryTargets,
            month = momentsMonth(photos.firstOrNull(), actions.today),
            onDismiss = { moving = null },
            onMove = { choice ->
                val title = when (choice) {
                    is MoveChoice.To -> titles[choice.album.key].orEmpty()
                    is MoveChoice.New -> choice.title
                }
                actions.onMove(photos, choice, title)
                moving = null
                selectedKeys = emptyList()
            },
        )
    }
    deleting?.let { photos ->
        DeletePhotosSheet(
            count = photos.size,
            fromPosts = photos.any { it.source == PhotoSource.Post },
            onDismiss = { deleting = null },
            onDelete = {
                actions.onDelete(photos)
                deleting = null
                selectedKeys = emptyList()
            },
        )
    }
    if (renaming && album != null) {
        AlbumNameDialog(
            title = stringResource(R.string.album_rename),
            initial = album.title,
            confirm = stringResource(R.string.album_rename_go),
            onDismiss = { renaming = false },
            onConfirm = { title ->
                renaming = false
                actions.onRename?.invoke(title)
            },
        )
    }
    if (removingAlbum) {
        DeleteAlbumDialog(
            onDismiss = { removingAlbum = false },
            onDelete = {
                removingAlbum = false
                actions.onDeleteAlbum?.invoke()
            },
        )
    }
}

/** A thumbnail of the grid; in a selection, ticked (✓ on brown, a white frame) or grey with a padlock. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridPhoto(
    photo: IndexedPhoto,
    selecting: Boolean,
    selected: Boolean,
    allowed: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val description = elidedStringResource(R.string.album_photo_by, photo.authorName)
    val stateText = when {
        !selecting -> null
        selected -> stringResource(R.string.album_photo_selected)
        !allowed -> stringResource(R.string.album_photo_locked)
        else -> stringResource(R.string.album_photo_not_selected)
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(FamRadius.SmallShape)
            .then(if (selected) Modifier.border(3.dp, Fam.OnDark, FamRadius.SmallShape) else Modifier)
            .combinedClickable(
                onClickLabel = stringResource(if (selecting) R.string.album_photo_toggle else R.string.album_photo_open),
                onLongClickLabel = onLongClick?.let { stringResource(R.string.album_photo_select) },
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { stateText?.let { stateDescription = it } },
    ) {
        if (!photo.isVideo && !selecting) PrefetchPhotoLink(photo.path)
        StorageImage(
            path = photo.thumbPath,
            contentDescription = description,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (selecting && !allowed) 0.4f else 1f },
        )
        // A video (récit 120): a small ▶ and its length when it is known; it plays in the full screen.
        if (photo.isVideo) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(FamRadius.SmallShape)
                    .background(Fam.PhotoShade.copy(alpha = 0.55f)).padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.album_video), tint = Fam.OnDark, modifier = Modifier.size(16.dp))
                photo.videoMs?.let { ms -> Text(videoDurationLabel(ms), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Fam.OnDark) }
            }
        }
        if (selecting && selected) {
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp).size(24.dp).clip(CircleShape).background(SelectionBrown),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Check, contentDescription = null, tint = Fam.OnDark, modifier = Modifier.size(18.dp)) }
        }
        if (selecting && !allowed) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                tint = Fam.OnDark,
                modifier = Modifier.align(Alignment.Center).clip(CircleShape).background(Fam.PhotoShade.copy(alpha = 0.55f)).padding(6.dp),
            )
        }
    }
}

/** The brown of « Argile », for the tick of a selected photo. */
private val SelectionBrown = Fam.Ink

/** « Touche la photo de couverture », in place of the head while one chooses it. */
@Composable
private fun CoverHint() {
    GlassInk {
        Text(
            stringResource(R.string.album_cover_hint),
            color = GlassColors.Brown,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 4.dp).fillMaxWidth().creamGlass(20.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/**
 * ⋯ of an album: « 🖼 Changer la couverture » and « Revenir à la couverture automatique » (récit 136),
 * « Renommer » and « Supprimer l'album » for one made by hand.
 */
@Composable
private fun AlbumMenu(onRename: (() -> Unit)?, onDelete: (() -> Unit)?, onChangeCover: (() -> Unit)? = null, onAutomaticCover: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.album_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            onChangeCover?.let {
                DropdownMenuItem(
                    text = { Text("🖼 " + stringResource(R.string.album_cover_change)) },
                    onClick = {
                        open = false
                        it()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            onAutomaticCover?.let {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.album_cover_automatic)) },
                    onClick = {
                        open = false
                        it()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            onRename?.let {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.album_rename)) },
                    onClick = {
                        open = false
                        it()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            onDelete?.let {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.album_delete_album), color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        open = false
                        it()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        }
    }
}

/** « ✨ Moments · 14 photos », and the link to the event or the trip, on a cream card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumHead(album: IndexedAlbum, onOpenRef: (() -> Unit)?, family: FamilyTag?) {
    val tone = kindTone(album.kind)
    val count = pluralStringResource(R.plurals.trip_photo_count, album.photoCount, album.photoCount)
    GlassInk {
        Column(Modifier.padding(bottom = 4.dp).fillMaxWidth().creamGlass(20.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
            FlowRow(
                verticalArrangement = Arrangement.Center,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                fr.familia.app.core.ui.PictoText(
                    "${kindLabel(album.kind)} · $count",
                    color = tone.ink,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .clip(FamRadius.Circle)
                        .background(tone.pale)
                        .heightIn(min = 30.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                family?.let { FamilyMark(it, Modifier.align(Alignment.CenterVertically)) }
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
                    fontWeight = FontWeight.Bold,
                    color = GlassColors.Soft,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
}
