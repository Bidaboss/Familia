package fr.familia.app.feature.albums

import fr.familia.app.feature.whoisit.albumFaces
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.canSee
import fr.familia.app.core.model.isOwner
import fr.familia.app.core.ui.CONFIRMATION_MILLIS
import fr.familia.app.core.ui.Confirmation
import fr.familia.app.core.ui.LocalSnackbarHost
import fr.familia.app.core.ui.showConfirmation
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.feed.FeedSocialEnv
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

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
    /** « Notre année » at the head of the screen (récit 143); null when no year can be opened. */
    onOpenYear: (() -> Unit)? = null,
) {
    val today = familyToday()
    val viewModel: AlbumListViewModel = viewModel(
        key = "albums-$today",
        factory = viewModelFactory {
            initializer { AlbumListViewModel(container?.albumIndexRepository, container?.goodNewsRepository, currentMember.id, today) }
        },
    )
    // Plusieurs familles (récit 145): the albums of the member's other families too.
    LaunchedEffect(container, currentMember.email) {
        otherFamiliesOf(container, currentMember)?.let { (open, others) ->
            val sources = others.mapNotNull { other -> other.container.albumIndexRepository?.let { AlbumsSource(other.tag, it, other.meId) } }
            if (sources.isNotEmpty()) viewModel.setOtherFamilies(open, sources)
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHost.current
    val failed = stringResource(R.string.album_write_failed)
    val scope = rememberCoroutineScope()
    val readOnly = LocalViewAs.current.viewed != null
    val newAlbum: (String) -> Unit = { title ->
        viewModel.createAlbum(
            title,
            onCreated = { key -> onOpenAlbum(newCustomAlbum(key, title, today)) },
            onFailed = { scope.launch { snackbar.showConfirmation(failed) } },
        )
    }
    AlbumsByMonthScreen(
        state, today, onBack, viewModel::setFilter, viewModel::setQuery, onOpenAlbum, onOpenMonth, onOpenFeedPhotos, onOpenTrips,
        onNewAlbum = newAlbum.takeIf { container != null && !readOnly },
        onOpenYear = onOpenYear,
        onRetry = viewModel::retry,
    )
}

/** The album just made by hand, until the server's copy arrives. */
private fun newCustomAlbum(key: String, title: String, today: LocalDate) = IndexedAlbum(
    key = key,
    kind = AlbumKind.Custom,
    refId = key.substringAfter(':'),
    title = title,
    date = today,
    month = YearMonth.from(today),
    photoCount = 0,
)

/**
 * Connects one album to its photos, 30 at a time. [elsewhere]: the album is of this other family of the
 * member, and [container] and [currentMember] are those of that family (see OtherFamilyAlbumRoute):
 * it is looked at, reacted to and commented, never sorted, and nothing of it goes to the open family.
 */
@Composable
fun AlbumGridRoute(
    container: AppContainer?,
    currentMember: Member,
    albumKey: String,
    onBack: () -> Unit,
    onOpenRef: (IndexedAlbum) -> Unit,
    /** « ＋ Ajouter des photos »; null: not offered. */
    onAdd: ((IndexedAlbum) -> Unit)?,
    elsewhere: FamilyTag? = null,
) {
    val today = familyToday()
    val viewModel: AlbumGridViewModel = viewModel(
        key = "album-$albumKey",
        factory = viewModelFactory {
            initializer { AlbumGridViewModel(container?.albumIndexRepository, currentMember.id, albumKey, container?.eventRepository) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The J'aime of each photo (gazetteThreads); read only in « Voir comme » (récit 67).
    val readOnly = LocalViewAs.current.viewed != null
    val social = remember(container, currentMember, readOnly) {
        container?.gazetteThreadRepository?.let { FeedSocialEnv(it, container.gazetteCommentRepository, currentMember, readOnly, container) }
    }
    val familyFlow = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by familyFlow.collectAsStateWithLifecycle(initialValue = null)
    val memberOf: (String) -> Member? = { id -> family?.members?.firstOrNull { it.id == id } }
    val album = state.album
    val fromAlbum = album?.takeIf { it.kind == AlbumKind.Event || it.kind == AlbumKind.Trip }
    // Who may move or remove a photo (spec Albums v2, Droits); nobody in « Voir comme ».
    val me = family?.members?.firstOrNull { it.id == currentMember.id } ?: currentMember
    val rights: (IndexedPhoto) -> AlbumPhotoRights = { photo ->
        val manages = !readOnly && elsewhere == null && family?.managesAlbumPhoto(me, photo.authorId) == true
        album?.let { AlbumPhotoRights.of(manages, it, photo) } ?: AlbumPhotoRights.None
    }
    val owner = family?.isOwner(me) == true
    val context = LocalContext.current
    val recentStore = remember(context) { RecentAlbums(context.applicationContext) }
    var recent by remember { mutableStateOf(recentStore.keys()) }
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val month = momentsMonth(state.photos.firstOrNull(), today)
    // The past events without photos (retour du 26/12): read once « Déplacer » opens, only those I see.
    val pastEvents by viewModel.pastEvents.collectAsStateWithLifecycle()
    val targets = remember(albums, album, month, pastEvents, family, me, today) {
        val empty = pastEventAlbums(pastEvents, today) { event -> family?.let { canSee(event, me, it) } == true }
        moveTargets(albums.orEmpty(), album, month, empty)
    }
    val snackbar = LocalSnackbarHost.current
    val undo = stringResource(R.string.album_undo)
    val failed = stringResource(R.string.album_write_failed)
    val queued = stringResource(Confirmation.Queued.textRes)
    val resources = LocalContext.current.resources
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { event ->
            when (event) {
                is AlbumGridEvent.Target -> {
                    recentStore.used(event.albumKey)
                    recent = recentStore.keys()
                }
                is AlbumGridEvent.Moved -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val text = resources.getQuantityString(R.plurals.album_moved, event.count, event.count, event.title)
                    val result = withTimeoutOrNull(CONFIRMATION_MILLIS) {
                        snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Indefinite)
                    }
                    if (result == SnackbarResult.ActionPerformed) viewModel.undo(event.back)
                }
                is AlbumGridEvent.CoverSet -> launch {
                    snackbar.showConfirmation(resources.getString(if (event.chosen) R.string.album_cover_done else R.string.album_cover_automatic_done))
                }
                is AlbumGridEvent.Deleted -> launch { snackbar.showConfirmation(resources.getQuantityString(R.plurals.album_deleted, event.count, event.count)) }
                AlbumGridEvent.AlbumDeleted -> onBack()
                AlbumGridEvent.Queued -> launch { snackbar.showConfirmation(queued) }
                AlbumGridEvent.Failed -> launch { snackbar.showConfirmation(failed) }
            }
        }
    }
    val custom = album?.takeIf { it.kind == AlbumKind.Custom && !readOnly && elsewhere == null }
    // The gazette cards of the photos of an event or a trip, one a day: their comments under the grid.
    val folder = album?.let { albumFolder(it) }
    val folderPhotos = remember(container, folder) {
        folder?.let { container?.albumPhotoRepository?.observePhotos(it)?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } }
            ?: flowOf(emptyList())
    }
    val photosOfFolder by folderPhotos.collectAsStateWithLifecycle(initialValue = emptyList())
    val commentThreads = remember(folder, photosOfFolder) { folder?.let { albumCommentThreads(it, photosOfFolder) }.orEmpty() }
    AlbumGridScreen(
        state = state,
        onBack = onBack,
        onLoadMore = viewModel::loadMore,
        onOpenRef = fromAlbum?.let { { onOpenRef(it) } },
        onAdd = fromAlbum?.let { from -> onAdd?.let { add -> { add(from) } } },
        social = social,
        memberOf = memberOf,
        actions = AlbumGridActions(
            rights = rights,
            onChooseTarget = { viewModel.readPastEvents(today) },
            targets = targets,
            recent = recent,
            onRetryTargets = if (albums == null) viewModel::retryAlbums else null,
            today = today,
            onMove = { photos, choice, title -> viewModel.move(photos, choice, title, today) },
            onDelete = viewModel::delete,
            onRename = custom?.takeIf { it.creatorId == me.id }?.let { viewModel::rename },
            onDeleteAlbum = custom?.takeIf { it.creatorId == me.id || owner }?.let { viewModel::deleteAlbum },
            onSetCover = album?.takeIf { !readOnly && elsewhere == null && canChooseAlbumCover(me, it) }?.let { viewModel::setCover },
        ),
        commentThreads = commentThreads,
        family = elsewhere,
        facesOf = { photo -> albumFaces(container?.whoIsItRepository, photo) },
    )
}
