package fr.familia.app.feature.trips.detail

import fr.familia.app.feature.trips.list.TripPart

import fr.familia.app.core.share.tripShare
import fr.familia.app.core.share.share
import fr.familia.app.core.ui.LocalFeatureFlags
import fr.familia.app.core.model.Feature
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.familia.app.core.photo.keepPhotoAccess
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.album.rememberPhotoActions
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.TripPlaceKind
import java.time.ZoneId
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import fr.familia.app.R
import fr.familia.app.feature.trips.voice.VoiceNoteDialog
import fr.familia.app.feature.trips.voice.rememberVoicePlayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import fr.familia.app.feature.trips.packing.packingCount
import fr.familia.app.feature.trips.packing.rememberPackingViewModel
import fr.familia.app.feature.trips.photos.rememberTripAlbum

/** Connects the trip view to its ViewModel. */
@Composable
fun TripDetailRoute(
    container: AppContainer?,
    currentMember: Member,
    tripId: String,
    onEditTrip: () -> Unit,
    onAddStep: () -> Unit,
    onEditStep: (stepId: String) -> Unit,
    onSeePhotos: () -> Unit,
    onBack: () -> Unit,
    /** « Comptes du voyage » (récit 16 bis): null while the switch is off or for a child. */
    onOpenExpenses: (() -> Unit)? = null,
    /** The part to show first, from the list (récit 80); null: the top. */
    openAt: TripPart? = null,
    /** « La carte du voyage » (récit 87). */
    onOpenMap: (() -> Unit)? = null,
    /** « Le mot de l'étape » (récit 88). */
    onOpenWord: ((stepId: String) -> Unit)? = null,
    /** « Valise » (récit 98): the screen of the bags, opened from the round button. */
    onOpenPacking: (() -> Unit)? = null,
    /** « Documents » (récit 105, règle 41): for those who go, never the followers. */
    onOpenDocuments: (() -> Unit)? = null,
    /** « Enrichir avec une IA » (récit 106): for those who go. */
    onOpenEnrich: (() -> Unit)? = null,
    /** The page of a place programmed under a destination (récit 103, règle 19). */
    onOpenPlace: (placeId: String) -> Unit = {},
    /** A new accommodation, restaurant or spot under the destination [stepId] (règle 20). */
    onAddPlace: (stepId: String, kind: TripPlaceKind, day: java.time.LocalDate?) -> Unit = { _, _, _ -> },
    /** A new destination or transport from a « + » of « Le trajet », starting on [day] (DESIGN-99 A). */
    onInsertStep: (kind: fr.familia.app.feature.trips.step.StepAddKind, day: java.time.LocalDate) -> Unit = { _, _ -> onAddStep() },
    /** The album of the trip opened on one photo (récit 104). */
    onOpenPhoto: (photoId: String) -> Unit = { onSeePhotos() },
    /** « Phrases utiles » and « Monnaie » from the page of a destination abroad (fiche F5). */
    onOpenPhrases: ((country: String) -> Unit)? = null,
    onOpenMoney: ((String) -> Unit)? = null,
) {
    val viewModel: TripDetailViewModel = viewModel(
        key = "trip-$tripId",
        factory = viewModelFactory {
            initializer { TripDetailViewModel(container?.tripRepository, container?.memberRepository, currentMember.id, tripId) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // « À emporter » (récit 62): « Je m'en charge » and « Ma valise » only while packingList is on.
    val packingOn = LocalFeatureFlags.current.isOn(Feature.PackingList)
    val shownChecklist = remember(viewModel, packingOn) { viewModel.checklistActions(currentMember.id, packingOn) }
    // The number on the round « Valise »: what is left in my bag, and the lines nobody has taken.
    val bags by rememberPackingViewModel(container, currentMember, tripId).uiState.collectAsStateWithLifecycle()
    val packingCount = (state as? TripDetailUiState.Success)?.let { success -> packingCount(success.items, bags, packingOn) } ?: 0
    val album = rememberTripAlbum(container, currentMember, tripId)
    val context = LocalContext.current
    val photos by album.uiState.collectAsStateWithLifecycle()
    val photoActions = rememberPhotoActions(album, onSeePhotos)
    // « Ajouter des photos » under a destination (récit 104, partie 2): the photos chosen are filed under it.
    var photoStep by rememberSaveable { mutableStateOf<String?>(null) }
    val stepPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, photos.placesLeft))) { uris ->
        keepPhotoAccess(context, uris)
        album.addPhotos(uris.map { it.toString() }, photoStep)
        photoStep = null
    }
    val shareOn = LocalFeatureFlags.current.isOn(Feature.Share)
    val shown = state as? TripDetailUiState.Success
    // The photos by destination, from the day they were taken (récit 104, partie 1): nothing is written.
    val byStep = remember(shown?.trip, shown?.steps, photos.photos) {
        shown?.let { stepPhotos(tripTimeline(it.trip, it.steps), photos.photos, ZoneId.systemDefault()) } ?: StepPhotos(emptyMap(), emptyList())
    }
    // The places programmed under the destinations (règle 18); none when they cannot be read.
    val places by remember(container, tripId) {
        container?.tripPlaceRepository?.observePlaces(tripId)
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val addPhoto: ((String) -> Unit)? = if (photos.canAdd && photos.placesLeft > 0) {
        { stepId ->
            photoStep = stepId
            stepPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    } else {
        null
    }
    // « Ajout rapide » (récit 104, règle 35): during the trip, under the destination of the day.
    val stay = remember(shown?.trip, shown?.steps, shown?.today) {
        shown?.takeIf { it.isParticipant }?.let { currentStay(tripTimeline(it.trip, it.steps), it.today) }
    }
    // Notes vocales (récit 104, partie 3b): under each destination; recorded from « Ajout rapide ».
    val voiceRepo = container?.tripVoiceNoteRepository
    val voiceNotes by remember(voiceRepo, tripId) {
        voiceRepo?.observe(tripId)
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val voicePlayer = rememberVoicePlayer()
    val scope = rememberCoroutineScope()
    // « Autre photo » (demande de l'admin du 25/11 soir): the photo chosen for each destination, the same for the whole family.
    val repo = container?.tripRepository
    val covers by remember(repo, tripId) { repo?.observeCovers(tripId) ?: kotlinx.coroutines.flow.flowOf(emptyMap()) }
        .collectAsStateWithLifecycle(emptyMap())
    var choosing by remember { mutableStateOf(false) }
    val otherPhoto: (CoverPlace) -> Unit = { place ->
        val point = place.point
        val stepId = place.stepId
        if (repo != null && point != null && stepId != null && !choosing) {
            choosing = true
            scope.launch {
                try {
                    val current = covers[stepId]?.url ?: container?.placePhotos?.of(place.name, point.lat, point.lng)?.url
                    val next = sharedCoverChoices.next(point.lat, point.lng, current)
                    if (next == null) {
                        Toast.makeText(context, context.getString(R.string.trip_cover_other_photo_none, place.name), Toast.LENGTH_LONG).show()
                    } else {
                        repo.chooseCover(tripId, stepId, next, currentMember)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Toast.makeText(context, R.string.trip_cover_other_photo_failed, Toast.LENGTH_LONG).show()
                } finally {
                    choosing = false
                }
            }
        }
    }
    // Récit 124 b: a photo of their own for the cover, sent first, then named by covers/_own.
    val ownSaver = remember(container) {
        val uploader = container?.photoUploader
        val storage = container?.photoStorage
        if (uploader != null && storage != null) fr.familia.app.core.photo.SinglePhotoSaver(uploader, storage) else null
    }
    val ownPhoto: (String?) -> Unit = { picked ->
        val saver = ownSaver
        if (repo != null && saver != null && !choosing) {
            choosing = true
            scope.launch {
                val before = covers[OWN_COVER_KEY]?.url?.removeSuffix(".jpg")
                var sent: String? = null
                try {
                    if (picked == null) {
                        repo.removeOwnCover(tripId)
                    } else {
                        sent = saver.prepare(before, fr.familia.app.core.photo.PhotoEdit.Picked(picked)) {
                            "trips/$tripId/cover/${currentMember.id}/${fr.familia.app.core.photo.SinglePhoto.newId()}"
                        }
                        repo.chooseOwnCover(tripId, sent!!, currentMember)
                    }
                    saver.cleanUp(previous = before, saved = sent)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The cover was not written: the file just sent is no longer needed.
                    saver.cleanUp(previous = sent, saved = before)
                    Toast.makeText(context, R.string.trip_cover_own_failed, Toast.LENGTH_LONG).show()
                } finally {
                    choosing = false
                }
            }
        }
    }
    var voiceStep by rememberSaveable { mutableStateOf<String?>(null) }
    val quickAdd = stay?.let { today ->
        val id = today.step.id
        QuickAdd(
            destination = placeName(today.step),
            onPhoto = addPhoto?.let { add -> { add(id) } },
            onWord = onOpenWord?.let { word -> { word(id) } },
            onVoice = voiceRepo?.let { { voiceStep = id } },
        ).takeIf { it.onPhoto != null || it.onWord != null || it.onVoice != null }
    }
    // Fiche F5: a destination touched in « Le trajet » opens its page over the map; a transport its form.
    var pageStay by rememberSaveable { mutableStateOf<String?>(null) }
    val timeline = TimelineActions(
        onOpen = { id ->
            val isStay = shown?.let { success -> tripTimeline(success.trip, success.steps).destinations.any { it.step.id == id } } == true
            if (isStay) pageStay = id else onEditStep(id)
        },
        onNights = if (shown?.isParticipant == true) viewModel::changeNights else null,
        onUndo = viewModel::restoreSteps,
        places = remember(places) { placesByStep(places) },
        onOpenPlace = onOpenPlace,
        onAddPlace = if (shown?.isParticipant == true) onAddPlace else null,
        // Récit 122: « Choisir le jour », written at once for everyone; « À caser » again with null.
        onPlaceDay = container?.tripPlaceRepository?.takeIf { shown?.isParticipant == true }?.let { repo ->
            { place, day ->
                scope.launch {
                    try {
                        repo.savePlace(tripId, place.copy(day = day), isNew = false)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, R.string.day_choose_failed, Toast.LENGTH_LONG).show()
                    }
                }
            }
        },
        onInsertStep = if (shown?.isParticipant == true) onInsertStep else null,
        onEnrich = onOpenEnrich?.takeIf { shown?.isParticipant == true && container?.tripPlaceRepository != null },
        photos = byStep.byStay,
        onOpenPhoto = onOpenPhoto,
        withoutStep = byStep.withoutStep.size,
        onSeePhotos = onSeePhotos,
        onAddPhoto = addPhoto,
        voiceNotes = remember(voiceNotes) { voiceNotes.groupBy { it.stepId } },
        playingVoiceId = voicePlayer.playingId,
        onPlayVoice = { note ->
            if (voicePlayer.playingId == note.id) {
                voicePlayer.stop()
            } else {
                scope.launch { voiceRepo?.playUrl(tripId, note)?.let { url -> voicePlayer.play(note, url) } }
            }
        },
        canDeleteVoice = { note -> note.authorId == currentMember.id || shown?.canManage == true },
        onDeleteVoice = { note ->
            if (voicePlayer.playingId == note.id) voicePlayer.stop()
            scope.launch { runCatching { voiceRepo?.delete(tripId, note) } }
        },
        placePhotos = container?.placePhotos,
        aboard = shown?.trip?.takeIf { it.kind == fr.familia.app.core.model.TripKind.Cruise }?.let { cruise ->
            cruise.shipName?.let { stringResource(R.string.trip_aboard_ship, it) } ?: stringResource(R.string.trip_aboard)
        },
    )
    // Retour du 25/11 soir : the car and bus lines of « Le trajet » show their time by road.
    androidx.compose.runtime.CompositionLocalProvider(LocalRoadRoutes provides sharedRoadRoutes) {
    val page = pageStay
    if (page != null && shown != null) {
        androidx.activity.compose.BackHandler { pageStay = null }
        fr.familia.app.feature.trips.map.TripMapBackdrop(
            token = fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN,
            trip = shown.trip,
            steps = shown.steps,
            focusId = page,
            startLevel = 1,
        ) { inSheet ->
            DestinationPage(
                container = container,
                success = shown,
                stayId = page,
                actions = timeline,
                links = DestinationLinks(
                    onEdit = onEditStep,
                    onAllAbout = onOpenWord,
                    onOpenPhrases = onOpenPhrases,
                    onOpenMoney = onOpenMoney,
                ),
                onSelect = { pageStay = it },
                onBack = { pageStay = null },
                inSheet = inSheet,
                quickAdd = quickAdd?.takeIf { stay?.step?.id == page },
            )
        }
    } else TripDetailScreen(
        state = state,
        onRetry = viewModel::retry,
        onEditTrip = onEditTrip,
        onAddStep = onAddStep,
        onEditStep = onEditStep,
        onArrived = viewModel::markArrived,
        onClearArrival = viewModel::clearArrival,
        onBack = onBack,
        checklist = shownChecklist,
        onOpenPacking = onOpenPacking,
        onOpenDocuments = onOpenDocuments?.takeIf { shown?.isParticipant == true && container?.tripDocumentRepository != null },
        onOpenEnrich = onOpenEnrich?.takeIf { shown?.isParticipant == true && container?.tripPlaceRepository != null },
        packingCount = packingCount,
        photos = photos,
        photoActions = photoActions,
        // Règle 40 (récit 112): no « Comptes » for a trip of one household.
        onOpenExpenses = onOpenExpenses?.takeIf { shown?.severalHouseholds == true },
        illustrated = true,
        satelliteToken = fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN,
        openAt = openAt,
        onOpenMap = onOpenMap,
        onOpenWord = onOpenWord,
        onSeePhotos = onSeePhotos,
        // « Le trajet »: those who go change the nights (règle 16), the others read them.
        timeline = timeline,
        quickAdd = quickAdd,
        cover = { success ->
            TripCoverCarousel(
                success.trip, success.steps, container?.placePhotos, today = success.today,
                covers = rememberShownCovers(covers),
                onOtherPhoto = otherPhoto.takeIf { success.isParticipant && repo != null },
                choosing = choosing,
                onOwnPhoto = ownPhoto.takeIf { success.canSendCover && repo != null && ownSaver != null },
            )
        },
        credits = { success -> TripPhotoCredits(success.trip, success.steps, container?.placePhotos, covers = covers) },
        onShare = shown?.takeIf { shareOn && it.canShare }?.let { success -> { share(context, tripShare(context, success.trip, success.today)) } },
    )
    }
    val recordAt = voiceStep
    val recordStay = stay?.takeIf { it.step.id == recordAt }
    if (recordAt != null && voiceRepo != null) {
        VoiceNoteDialog(
            destination = recordStay?.let { placeName(it.step) } ?: "",
            onSend = { file, seconds ->
                voiceStep = null
                scope.launch {
                    try {
                        voiceRepo.add(tripId, currentMember, recordAt, file, seconds)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, R.string.voice_send_failed, Toast.LENGTH_LONG).show()
                    } finally {
                        file.delete()
                    }
                }
            },
            onDismiss = { voiceStep = null },
        )
    }
}

/** The actions of « À prévoir »: « Je m'en charge » and « Je ne peux plus » only while packingList is on. */
fun TripDetailViewModel.checklistActions(myId: String, packingOn: Boolean): ChecklistActions =
    if (packingOn) {
        ChecklistActions(this::addItem, this::editItem, this::setItemDone, this::deleteItem, this::takeItem, this::releaseItem, myId)
    } else {
        ChecklistActions(this::addItem, this::editItem, this::setItemDone, this::deleteItem)
    }

/** One for the whole app: the drives already asked are kept while it runs. */
/** The other photos around the destinations, kept for the session (« Autre photo »). */
private val sharedCoverChoices: fr.familia.app.core.place.CoverChoices by lazy { fr.familia.app.core.place.CoverChoices() }

private val sharedRoadRoutes: fr.familia.app.core.place.RoadRoutes by lazy {
    fr.familia.app.core.place.MapboxRoadRoutes(fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN)
}
