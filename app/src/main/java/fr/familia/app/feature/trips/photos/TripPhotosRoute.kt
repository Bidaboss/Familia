package fr.familia.app.feature.trips.photos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhotosViewModel
import fr.familia.app.core.album.AlbumScreen
import fr.familia.app.core.album.AlbumSends
import fr.familia.app.core.album.FilmActions
import fr.familia.app.core.album.book.PhotoBookButton
import fr.familia.app.core.album.rememberPhotoActions
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.share.galleryFilmName
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.word.FilmTileLabels
import fr.familia.app.feature.trips.word.StepFilmTile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import java.io.File

/** The album of [tripId], for the trip view and for « Voir les photos ». */
@Composable
fun rememberTripAlbum(container: AppContainer?, currentMember: Member, tripId: String): AlbumPhotosViewModel = viewModel(
    key = "trip-album-$tripId",
    factory = viewModelFactory {
        initializer {
            val trips = container?.tripRepository
            val members = container?.memberRepository
            AlbumPhotosViewModel(
                photos = container?.albumPhotoRepository,
                rights = if (trips != null && members != null) tripAlbumRights(trips, members, tripId, currentMember.id) else null,
                uploader = container?.photoUploader,
                storage = container?.photoStorage,
                currentMemberId = currentMember.id,
                folder = tripAlbumFolder(tripId),
                savedState = createSavedStateHandle(),
                sends = AlbumSends.shared,
            )
        }
    },
)

/** « Voir les photos » of a trip, with its film (récit 16). */
@Composable
fun TripPhotosRoute(container: AppContainer?, currentMember: Member, tripId: String, onBack: () -> Unit, onMakeBook: (() -> Unit)? = null, startPhotoId: String? = null) {
    val album = rememberTripAlbum(container, currentMember, tripId)
    val state by album.uiState.collectAsStateWithLifecycle()
    val filmsDir = File(LocalContext.current.cacheDir, "films")
    // Récit 108, règle 32: the film of the trip is made of the films of its steps, in the order of « Le trajet ».
    val context = LocalContext.current.applicationContext
    val filmViewModel: TripFilmViewModel = viewModel(
        key = "trip-film-$tripId",
        factory = viewModelFactory {
            initializer {
                TripFilmViewModel(container?.photoStorage, container?.filmMaker, tripId, filmsDir) { title, dir -> writeTitleCard(context, title, dir) }
            }
        },
    )
    val film by filmViewModel.uiState.collectAsStateWithLifecycle()
    val trip by remember(container, tripId) {
        container?.tripRepository?.observeTrip(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(null) } ?: flowOf(null)
    }.collectAsStateWithLifecycle(null)
    val steps by remember(container, tripId) {
        container?.tripRepository?.observeSteps(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val plan = remember(trip, steps, state.photos) { trip?.let { tripFilmPlan(it, steps, state.photos) } }
    val words by remember(container, tripId) {
        container?.tripWordRepository?.observeWords(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(emptyMap()) } ?: flowOf(emptyMap())
    }.collectAsStateWithLifecycle(emptyMap())
    val aiSubject = remember(trip, steps, state.photos, words) { trip?.let { tripAiSubject(it, steps, state.photos, words) } }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    if (aiOpen && aiSubject != null) FilmAiSheet(aiSubject, container?.photoStorage) { aiOpen = false }
    // A photo or a step changed since the film was made: it is made again at the next « Voir » (C2 of #557).
    LaunchedEffect(plan) { filmViewModel.keepFor(plan) }
    val filmActions = remember(filmViewModel, plan) {
        FilmActions(onMake = { filmViewModel.make(plan) }, onCancel = filmViewModel::cancel)
    }
    AlbumScreen(
        startPhotoId = startPhotoId,
        title = stringResource(R.string.trip_photos),
        state = state,
        actions = rememberPhotoActions(album),
        onBack = onBack,
        actionsBar = { HelpButton(ScreenHelp.TripDetail) },
        top = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Like the film of a step (règle 32, DESIGN-79 B): « Voir » first, the rest in the menu.
                StepFilmTile(
                    film,
                    if (plan == null) 0 else state.photos.size,
                    filmActions,
                    labels = FilmTileLabels.Trip,
                    // The big tile (outils A): the first photo of the film, and how long it lasts.
                    cover = plan?.shots?.firstNotNullOfOrNull { (it as? TripFilmShot.Photo)?.photo?.thumbnailPath },
                    seconds = plan?.seconds,
                    downloadName = galleryFilmName("voyage", trip?.title ?: tripId),
                    // Règle 33: the prompt for an AI, from the steps that have photos.
                    onAiFilm = aiSubject?.takeIf { it.photos.isNotEmpty() }?.let { { aiOpen = true } },
                )
                // Le livre photo (récit 59), behind the switch photoBook: the caller gives it or not.
                if (onMakeBook != null && state.photos.isNotEmpty()) PhotoBookButton(onMakeBook)
            }
        },
    )
}
