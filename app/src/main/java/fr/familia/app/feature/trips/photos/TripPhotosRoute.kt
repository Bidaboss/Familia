package fr.familia.app.feature.trips.photos

import fr.familia.app.core.album.AlbumRights
import fr.familia.app.core.ui.elidedStringResource
import kotlinx.coroutines.flow.map
import fr.familia.app.core.video.AndroidVideoPublisher
import fr.familia.app.core.viewas.ViewAsContainer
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.album.AlbumDay
import fr.familia.app.core.album.AlbumPhotosViewModel
import fr.familia.app.core.album.AlbumScreen
import fr.familia.app.core.album.AlbumSends
import fr.familia.app.core.album.FilmActions
import fr.familia.app.core.album.book.PhotoBookButton
import fr.familia.app.core.album.rememberPhotoActions
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.share.galleryFilmName
import fr.familia.app.feature.trips.story.end.TripEndFilmSection
import fr.familia.app.feature.trips.story.end.isTripOver
import fr.familia.app.feature.trips.story.end.storyFilmPlan
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.detail.placeName
import fr.familia.app.feature.trips.word.FilmTileLabels
import fr.familia.app.feature.trips.word.StepFilmTile
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import fr.familia.app.core.photo.backgroundPhotoSender

/** The album of [tripId], for the trip view and for « Voir les photos ». */
@Composable
fun rememberTripAlbum(container: AppContainer?, currentMember: Member, tripId: String, asGuest: Boolean = false): AlbumPhotosViewModel {
    val app = LocalContext.current.applicationContext
    return viewModel(
    key = if (asGuest) "guest-trip-album-$tripId" else "trip-album-$tripId",
    factory = viewModelFactory {
        initializer {
            val trips = container?.tripRepository
            val members = container?.memberRepository
            AlbumPhotosViewModel(
                photos = container?.albumPhotoRepository,
                rights = when {
                    // Voyage partagé (12/12): a guest of another family looks, never adds (its family is not theirs).
                    asGuest -> trips?.let { repo -> repo.observeTrip(tripId).map { AlbumRights(me = currentMember, canAdd = false, canManage = false) } }
                    trips != null && members != null -> tripAlbumRights(trips, members, tripId, currentMember.id)
                    else -> null
                },
                uploader = container?.photoUploader,
                storage = container?.photoStorage,
                currentMemberId = currentMember.id,
                folder = tripAlbumFolder(tripId),
                savedState = createSavedStateHandle(),
                sends = AlbumSends.shared,
                // Two videos per member (récit 120), never in « Voir comme »: nothing is sent there.
                videos = container?.albumPhotoRepository?.takeIf { container !is ViewAsContainer }?.let { AndroidVideoPublisher(app, container?.openFamilyId) },
                // Each photo arrives even once the app is closed (AUDIT-8).
                background = backgroundPhotoSender(container, app),
            )
        }
    },
    )
}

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
    val family by remember(container) {
        container?.memberRepository?.observeFamily()?.catch { e -> if (e is CancellationException) throw e else emit(Family(emptyList(), emptyList())) }
            ?: flowOf(Family(emptyList(), emptyList()))
    }.collectAsStateWithLifecycle(Family(emptyList(), emptyList()))
    val faces = remember(family) { family.members.associateBy { it.id } }
    // Photos A: by day, each under its date and the name of its step.
    val groups = remember(state.items, steps) { tripPhotoDays(state.items, steps) }
    val now = stringResource(R.string.trip_photos_day_now)
    val days = groups.map { group ->
        val date = group.day?.let { frenchDate(it, "EEE d MMMM").replaceFirstChar { c -> c.titlecase(Locale.FRANCE) } } ?: now
        AlbumDay(listOfNotNull(date, group.step?.let(::placeName)).joinToString(" · "), group.photos)
    }
    val photoCount = pluralStringResource(R.plurals.trip_photo_count, state.photos.size, state.photos.size)
    val travellers = state.photos.map { it.authorId }.distinct().size
    val subtitle = trip?.title?.let { title ->
        elidedStringResource(R.string.trip_photos_subtitle, title, photoCount, pluralStringResource(R.plurals.trip_photos_travellers, travellers, travellers))
    }
    val plan = remember(trip, steps, state.photos) { trip?.let { tripFilmPlan(it, steps, state.photos) } }
    val stories by remember(container, tripId) {
        container?.tripStoryRepository?.observe(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val today by remember { currentDayFlow() }.collectAsStateWithLifecycle(familyToday())
    val storyFilm = remember(trip, stories, state.photos, today) {
        val t = trip
        t != null && isTripOver(t, today) && storyFilmPlan(t, stories, state.photos.associateBy { it.id }) != null
    }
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
        subtitle = subtitle?.takeIf { state.photos.isNotEmpty() } ?: trip?.title,
        days = days,
        faceOf = { faces[it.authorId] },
        tripLook = true,
        top = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // La fin du voyage (récit 142, écran F): once the trip is over, its film is made of the
                // stories. A trip with no story (before the stories) keeps the film of its photos below.
                val endTrip = trip?.takeIf { storyFilm }
                if (endTrip != null) {
                    TripEndFilmSection(container, endTrip, currentMember)
                } else {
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
                }
                // Le livre photo (récit 59), behind the switch photoBook: the caller gives it or not.
                if (onMakeBook != null && state.photos.isNotEmpty()) PhotoBookButton(onMakeBook)
            }
        },
    )
}
