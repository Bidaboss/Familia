package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.ui.LocalSay
import fr.familia.app.feature.trips.list.TripPart

import fr.familia.app.core.share.tripShare
import fr.familia.app.core.share.share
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
    /** The part to show first, from the list (récit 80); null: the top. */
    openAt: TripPart? = null,
    /** The transport to read at once, from its « rappel du départ » (AUDIT-31); nothing when it is gone. */
    readStepAtOpen: String? = null,
    /** « La carte du voyage » (récit 87). */
    onOpenMap: (() -> Unit)? = null,
    /** « Le mot de l'étape » (récit 88). */
    onOpenWord: ((stepId: String) -> Unit)? = null,
    /** « Valise » (récit 98): the screen of the bags, opened from the round button. */
    onOpenPacking: (() -> Unit)? = null,
    /** « Documents » (récit 105, règle 41): for those who go, never the followers. */
    onOpenDocuments: (() -> Unit)? = null,
    /** « À savoir » of the trip, its own screen (retour d'essai du 03/12). */
    onOpenAbout: (() -> Unit)? = null,
    /** « Enrichir avec une IA » (récit 106): for those who go. */
    onOpenEnrich: (() -> Unit)? = null,
    /** The page of a place programmed under a destination (récit 103, règle 19). */
    onOpenPlace: (placeId: String) -> Unit = {},
    /** Récit 151: « Mon tracé » of a day (écran E). */
    onOpenTrace: (day: java.time.LocalDate) -> Unit = {},
    /** A new accommodation, restaurant or spot under the destination [stepId] (règle 20). */
    onAddPlace: (stepId: String, kind: TripPlaceKind, day: java.time.LocalDate?) -> Unit = { _, _, _ -> },
    /** A new destination or transport from a « + » of « Le trajet », starting on [day] (DESIGN-99 A). */
    onInsertStep: (kind: fr.familia.app.feature.trips.step.StepAddKind, day: java.time.LocalDate) -> Unit = { _, _ -> onAddStep() },
    /** The album of the trip opened on one photo (récit 104). */
    onOpenPhoto: (photoId: String) -> Unit = { onSeePhotos() },
    /** « Phrases utiles » and « Monnaie » from the page of a destination abroad (fiche F5). */
    onOpenPhrases: ((country: String) -> Unit)? = null,
    onOpenMoney: ((String) -> Unit)? = null,
    /** « Stories » (récit 142); [share]: « Ma story » opens at once. */
    onOpenStories: ((share: Boolean) -> Unit)? = null,
    /**
     * Voyage partagé (12/12): the trip of another family seen by one of its guests, the same screen
     * read only. [container] is that family's, [currentMember] stands for the guest (in no list of
     * the trip), [guestPeople] names the participants. Nothing personal: no Valise, Documents,
     * notes vocales, stories, « À prévoir » nor IA.
     */
    guestPeople: (suspend () -> List<fr.familia.app.core.model.Member>)? = null,
) {
    val asGuest = guestPeople != null
    val viewModel: TripDetailViewModel = viewModel(
        key = if (asGuest) "guest-trip-$tripId" else "trip-$tripId",
        factory = viewModelFactory {
            initializer {
                TripDetailViewModel(
                    container?.tripRepository, container?.memberRepository, currentMember.id, tripId,
                    guest = currentMember.takeIf { asGuest }, guestPeople = guestPeople,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // « À emporter » (récit 62): « Je m'en charge » and « Ma valise ».
    val shownChecklist = remember(viewModel) { viewModel.checklistActions(currentMember.id) }
    // The number on the round « Valise »: what is left in my bag, and the lines nobody has taken.
    val bags by rememberPackingViewModel(container?.takeIf { !asGuest }, currentMember, tripId).uiState.collectAsStateWithLifecycle()
    val packingCount = (state as? TripDetailUiState.Success)?.let { success -> packingCount(success.items, bags) } ?: 0
    val album = rememberTripAlbum(container, currentMember, tripId, asGuest)
    val context = LocalContext.current
    val say = LocalSay.current
    val photos by album.uiState.collectAsStateWithLifecycle()
    val photoActions = rememberPhotoActions(album, onSeePhotos)
    // « Ajouter des photos » under a destination (récit 104, partie 2): the photos chosen are filed under it.
    var photoStep by rememberSaveable { mutableStateOf<String?>(null) }
    val stepPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, photos.placesLeft))) { uris ->
        keepPhotoAccess(context, uris)
        album.addPhotos(uris.map { it.toString() }, photoStep)
        photoStep = null
    }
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
    val voiceRepo = container?.tripVoiceNoteRepository?.takeIf { !asGuest }
    val voiceNotes by remember(voiceRepo, tripId) {
        voiceRepo?.observe(tripId)
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val voicePlayer = rememberVoicePlayer()
    val scope = rememberCoroutineScope()
    // Récit 124 b: the photo added by hand for the cover, the same for the whole family (no search, 29/11).
    val repo = container?.tripRepository
    val ownCover by remember(repo, tripId) { repo?.observeOwnCover(tripId) ?: kotlinx.coroutines.flow.flowOf(null) }
        .collectAsStateWithLifecycle(null)
    var choosing by remember { mutableStateOf(false) }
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
                val before = ownCover?.url?.removeSuffix(".jpg")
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
                    say(context.getString(R.string.trip_cover_own_failed))
                } finally {
                    choosing = false
                }
            }
        }
    }
    // Récit 140: the photo chosen for each step, sent first then named by covers/{stepId}, or one of the album.
    val stepCovers by remember(repo, tripId) { repo?.observeStepCovers(tripId) ?: kotlinx.coroutines.flow.flowOf(emptyMap()) }
        .collectAsStateWithLifecycle(emptyMap())
    var choosingStep by remember { mutableStateOf(false) }
    val stepCover: (String, StepCoverChoice) -> Unit = { stepId, choice ->
        val saver = ownSaver
        if (repo != null && saver != null && !choosingStep) {
            choosingStep = true
            scope.launch {
                val before = stepCovers[stepId]?.url?.removeSuffix(".jpg")
                var sent: String? = null
                var saved: String? = null
                try {
                    when (choice) {
                        StepCoverChoice.Auto -> repo.removeStepCover(tripId, stepId)
                        is StepCoverChoice.Album -> {
                            saved = StepCover.albumBase(choice.photo)
                            repo.chooseStepCover(tripId, stepId, saved, currentMember)
                        }
                        is StepCoverChoice.Gallery -> {
                            sent = saver.prepare(null, fr.familia.app.core.photo.PhotoEdit.Picked(choice.uri)) {
                                StepCover.uploadBase(tripId, stepId, currentMember.id, fr.familia.app.core.photo.SinglePhoto.newId())
                            }
                            saved = sent
                            repo.chooseStepCover(tripId, stepId, sent!!, currentMember)
                        }
                    }
                    // A file sent for this step and no longer named goes; a photo of the album stays in the album.
                    if (StepCover.isUpload(before, tripId, stepId)) saver.cleanUp(previous = before, saved = saved)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    saver.cleanUp(previous = sent, saved = null)
                    say(context.getString(R.string.trip_cover_own_failed))
                } finally {
                    choosingStep = false
                }
            }
        }
    }
    // Partage d'un voyage v1 (03/12): the photo of the trip on the image when carte EXPERT-2 allows it, else the globe.
    var sharing by remember { mutableStateOf(false) }
    val shareTrip: (TripDetailUiState.Success) -> Unit = { success ->
        if (!sharing) {
            sharing = true
            scope.launch {
                try {
                    val path = ownCover?.url?.takeUnless { it.startsWith("https://") }
                    val photo = if (path != null && repo != null &&
                        fr.familia.app.core.share.tripCoverAllowed(currentMember.id, repo.ownCoverSenderId(tripId), success.members)
                    ) {
                        try {
                            fr.familia.app.core.share.sharePhoto(container?.photoStorage, path)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                    } else {
                        null
                    }
                    share(context, tripShare(context, success.trip, success.today, photo))
                } finally {
                    sharing = false
                }
            }
        }
    }
    val stepWords by remember(tripId) {
        container?.tripWordRepository?.observeWords(tripId)
            ?.catch { e -> if (e is kotlinx.coroutines.CancellationException) throw e else emit(emptyMap()) }
            ?: kotlinx.coroutines.flow.flowOf(emptyMap())
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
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
    // AUDIT-30: who does not go reads a transport in a small sheet; who goes opens its form.
    // AUDIT-31: its « rappel du départ » opens that sheet, for who goes too.
    var readStep by rememberSaveable { mutableStateOf(readStepAtOpen) }
    val timeline = TimelineActions(
        onOpen = { id ->
            val isStay = shown?.let { success -> tripTimeline(success.trip, success.steps).destinations.any { it.step.id == id } } == true
            when {
                isStay -> pageStay = id
                shown?.isParticipant == true -> onEditStep(id)
                else -> readStep = id
            }
        },
        // Adults only (VOA-11): a child who goes sees the nights, without − and +.
        onNights = if (shown?.isParticipant == true && currentMember.profile == MemberProfile.Adult) viewModel::changeNights else null,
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
                        say(context.getString(R.string.day_choose_failed))
                    }
                }
            }
        },
        onInsertStep = if (shown?.isParticipant == true) onInsertStep else null,
        onEnrich = onOpenEnrich?.takeIf { shown?.isParticipant == true && currentMember.profile == MemberProfile.Adult && container?.tripPlaceRepository != null },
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
        cruise = shown?.trip?.kind == fr.familia.app.core.model.TripKind.Cruise,
        currency = shown?.trip?.currency,
        stepCovers = stepCovers,
        onStepCover = stepCover.takeIf { shown?.isParticipant == true && repo != null && ownSaver != null },
        choosingStepCover = choosingStep,
        // Only the photos kept in the folder of the trip: the rules name no other (a photo moved in from elsewhere keeps its own).
        tripPhotos = photos.photos.filter { it.folder == fr.familia.app.feature.trips.photos.tripAlbumFolder(tripId) },
        // Accès au mot de l'étape A (03/12): the line of the word in the card of the day of arrival.
        words = stepWords,
        onOpenWord = onOpenWord,
        today = shown?.today,
    )
    // Retour du 25/11 soir : the car and bus lines of « Le trajet » show their time by road.
    androidx.compose.runtime.CompositionLocalProvider(LocalRoadRoutes provides sharedRoadRoutes) {
    if (shown != null) {
        shown.steps.firstOrNull { it.id == readStep }?.let { step -> StepReadSheet(step, shown.today, onDismiss = { readStep = null }) }
    }
    val page = pageStay
    // Récit 142: « 📷 Stories » and the story of today (écran A), from the stories of the trip and my photos of today.
    val storyRepository = container?.tripStoryRepository?.takeIf { !asGuest }
    val tripStories by remember(storyRepository, tripId) { storyRepository?.observe(tripId) ?: kotlinx.coroutines.flow.flowOf(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val seenStories by remember(context) { fr.familia.app.feature.trips.story.StorySeen.observe(context) }.collectAsStateWithLifecycle()
    val storiesEntry = if (onOpenStories != null && storyRepository != null && shown != null) {
        val day = shown.today
        val during = fr.familia.app.feature.trips.story.StoryDay.isDuring(shown.trip, day)
        val todayStory = tripStories.firstOrNull { it.day == day }
        val mine = fr.familia.app.feature.trips.story.StoryDay.myPhotosOf(photos.photos, currentMember.id, day, ZoneId.systemDefault())
        TripStoriesEntry(
            onOpen = { onOpenStories(false) },
            dot = fr.familia.app.feature.trips.story.StoryDay.toComplete(shown.trip, day, shown.isParticipant, tripStories, currentMember.id) ||
                fr.familia.app.feature.trips.story.StoryDay.toSee(tripId, tripStories, seenStories, currentMember.id),
            today = if (during && shown.isParticipant) {
                TodayStory(
                    photoPaths = mine.map { it.thumbnailPath },
                    mine = mine.size,
                    startedBy = todayStory?.let { it.entries[it.authorId]?.name ?: it.authorName },
                    added = todayStory?.entries?.containsKey(currentMember.id) == true,
                    onShare = { onOpenStories(true) },
                )
            } else {
                null
            },
        )
    } else {
        null
    }
    // Récit 151: « Aujourd'hui » and « Tracer ma journée », for those who go, during the trip; the trace for adults only.
    // Lot 3 (DESIGN-1): the traces shared today show in this card, for everyone who follows the trip.
    val tripDays = shown != null && fr.familia.app.feature.trips.trace.DayTrace.offered(shown.trip.startDate, shown.trip.endDate, shown.today, true, true)
    val sharedTraces = fr.familia.app.feature.trips.trace.rememberSharedTraces(container.takeIf { tripDays }, tripId, shown?.today)
    val sharedToday = remember(sharedTraces, shown?.today) { shown?.let { fr.familia.app.feature.trips.trace.SharedTraces.ofDay(sharedTraces, it.today) }.orEmpty() }
    val todayCard = if (shown != null && tripDays && (shown.isParticipant || sharedToday.isNotEmpty())) {
        val placeName = stay?.step?.place
        val traceState = if (shown.isParticipant && currentMember.profile == fr.familia.app.core.model.MemberProfile.Adult) {
            fr.familia.app.feature.trips.trace.rememberTraceSwitch(
                tripId = tripId,
                familyId = container?.openFamilyId ?: fr.familia.app.core.family.FamilyRoot.ROOT_FAMILY,
                memberId = currentMember.id,
                today = shown.today,
                tripEnd = shown.trip.endDate,
                place = placeName.orEmpty(),
                onOpen = { onOpenTrace(shown.today) },
            )
        } else {
            null
        }
        traceState?.sheet?.let { sheet ->
            fr.familia.app.feature.trips.trace.TraceExplainSheet(
                exact = sheet == fr.familia.app.feature.trips.trace.TraceSheet.Exact,
                onAllow = traceState.onAllow,
                onDismiss = traceState.onDismiss,
            )
        }
        fr.familia.app.feature.trips.trace.TodayCardContent(
            date = shown.today,
            place = placeName,
            trace = traceState?.switch,
            places = remember(places, shown.steps, shown.today) { fr.familia.app.feature.trips.trace.TodayPlaces.of(places, shown.steps, shown.today) },
            onOpenPlace = onOpenPlace,
            shared = sharedToday,
            sharedColors = fr.familia.app.feature.trips.trace.rememberTraceColors(shown.trip.participantIds, shown.members),
            member = { id -> shown.members.firstOrNull { it.id == id } },
        )
    } else {
        null
    }
    if (page != null && shown != null) {
        androidx.activity.compose.BackHandler { pageStay = null }
        fr.familia.app.feature.trips.map.TripMapBackdrop(
            token = fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN,
            trip = shown.trip,
            steps = shown.steps,
            focusId = page,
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
        onOpenPacking = onOpenPacking?.takeIf { !asGuest },
        onOpenDocuments = onOpenDocuments?.takeIf { !asGuest && shown?.isParticipant == true && container?.tripDocumentRepository != null },
        onOpenEnrich = onOpenEnrich?.takeIf { !asGuest && shown?.isParticipant == true && currentMember.profile == MemberProfile.Adult && container?.tripPlaceRepository != null },
        // Pastille « À savoir » (03/12): the same screens as the page of a destination.
        onOpenAbout = onOpenAbout,
        stories = storiesEntry,
        todayCard = todayCard,
        packingCount = packingCount,
        photos = photos,
        photoActions = photoActions,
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
            TripCoverCard(
                success.trip, success.steps, today = success.today,
                cover = rememberShownCover(ownCover),
                choosing = choosing,
                onOwnPhoto = ownPhoto.takeIf { success.canSendCover && repo != null && ownSaver != null },
            )
        },
        onShare = shown?.takeIf { it.canShare }?.let { success -> { shareTrip(success) } },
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
                        say(context.getString(R.string.voice_send_failed))
                    } finally {
                        file.delete()
                    }
                }
            },
            onDismiss = { voiceStep = null },
        )
    }
}

/** The actions of « À prévoir », « Je m'en charge » and « Je ne peux plus » included. */
fun TripDetailViewModel.checklistActions(myId: String): ChecklistActions =
    ChecklistActions(this::addItem, this::editItem, this::setItemDone, this::deleteItem, this::takeItem, this::releaseItem, myId)

/** One for the whole app: the drives already asked are kept while it runs. */

private val sharedRoadRoutes: fr.familia.app.core.place.RoadRoutes by lazy {
    fr.familia.app.core.place.MapboxRoadRoutes(fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN)
}
