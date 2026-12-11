package fr.familia.app.feature.trips.detail

import fr.familia.app.feature.trips.TripOpenTiming
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.power.BatterySavingBanner
import fr.familia.app.core.power.rememberBatterySavingAtOpening
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.share.ShareButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.feature.trips.map.MapFailureLog
import fr.familia.app.feature.trips.map.backdropSheetShare
import fr.familia.app.feature.trips.map.MapUnavailable
import fr.familia.app.feature.trips.map.MapUnavailableNotice
import fr.familia.app.feature.trips.map.TripSatelliteMap
import fr.familia.app.feature.trips.list.animationsOff
import fr.familia.app.feature.trips.list.talkBackOn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import fr.familia.app.core.ui.FamiliaTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import fr.familia.app.feature.trips.TripCountdown
import fr.familia.app.feature.trips.tripCountdown
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.feature.trips.list.TripPart
import fr.familia.app.core.album.AlbumPhotosSection
import fr.familia.app.core.album.AlbumPhotosUiState
import fr.familia.app.core.album.PhotoActions
import fr.familia.app.core.album.previewAlbumPhotos
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripArrival
import fr.familia.app.core.model.TripItem
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.theme.ClayTint
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.formatDay
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.TripSectionTitle
import fr.familia.app.feature.trips.joinNames
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.contentDescription
import fr.familia.app.feature.trips.stepTypeIcon
import fr.familia.app.feature.trips.stepTypeLabel
import fr.familia.app.feature.trips.tripDatesLabel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.SkeletonList

/** One trip: its dates, who takes part, the steps and « bien arrivé ». Stateless. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    state: TripDetailUiState,
    onRetry: () -> Unit,
    onEditTrip: () -> Unit,
    onAddStep: () -> Unit,
    onEditStep: (stepId: String) -> Unit,
    onArrived: (stepId: String) -> Unit,
    onClearArrival: (stepId: String) -> Unit,
    onBack: () -> Unit,
    checklist: ChecklistActions = ChecklistActions(),
    photos: AlbumPhotosUiState = AlbumPhotosUiState(),
    photoActions: PhotoActions = PhotoActions(),
    /** « Partager » (récit 31): null while the switch is off. */
    onShare: (() -> Unit)? = null,
    /** The illustrated path of R1 bis (maquette R6). */
    illustrated: Boolean = false,
    /** « 18 photos » of the illustrated path: the album of the trip. */
    onSeePhotos: () -> Unit = {},
    /**
     * « Ma valise » (récit 62), while packingList is on: « À prévoir » becomes « Pour tout le monde »
     * in « À emporter », with these bags under it. Null: the checklist as before.
     */
    packing: (@Composable () -> Unit)? = null,
    /** The part to show first (récit 80: « Étapes » or « À prévoir » from the list); null: the top. */
    openAt: TripPart? = null,
    /** « La carte » (récit 87), offered once the trip has a step; null elsewhere. */
    onOpenMap: (() -> Unit)? = null,
    /** « Le mot de l'étape » (récit 88), from a step. */
    onOpenWord: ((stepId: String) -> Unit)? = null,
    /** « Valise » (récit 98), for those who go; the number of things left to do on the round button. */
    onOpenPacking: (() -> Unit)? = null,
    packingCount: Int = 0,
    /** « Documents » (récit 105, règle 41): for those who go; null for the followers. */
    onOpenDocuments: (() -> Unit)? = null,
    /** Public Mapbox token of this APK: with it the home is the satellite map and a sheet (récit 100); blank: the drawn path. */
    satelliteToken: String = "",
    /** The home of a planned trip (règle 10): the photo added for the trip, or its landscape. */
    cover: (@Composable (TripDetailUiState.Success) -> Unit)? = null,
    /** « Le trajet » (règle 16): open a step, − / + on the nights; null: open only. */
    timeline: TimelineActions? = null,
    /** « Ajout rapide » (récit 104, règle 35): during the trip, for those who go; null elsewhere. */
    quickAdd: QuickAdd? = null,
    /** « Enrichir avec une IA » (récit 106, règle 30): a small button under the trip, for those who go; null elsewhere. */
    onOpenEnrich: (() -> Unit)? = null,
    /** Pastille « À savoir » (03/12): its sheet, for everyone who sees the trip; null: no pill. */
    /** « À savoir »: its own screen, like « Documents ». */
    onOpenAbout: (() -> Unit)? = null,
    /** « 📷 Stories » (récit 142): the screen of the stories and the story of today; null: neither. */
    stories: TripStoriesEntry? = null,
    /** The card « Aujourd'hui » with « Tracer ma journée » (récit 151), for those who go, during the trip; null: none. */
    todayCard: fr.familia.app.feature.trips.trace.TodayCardContent? = null,
) {
    val success = state as? TripDetailUiState.Success
    val path = illustrated && success != null
    val fab = rememberFabScroll()
    Scaffold(
        modifier = Modifier.nestedScroll(fab.connection),
        // Fiche F1: on the path the map goes under the status bar and the top is drawn over it.
        contentWindowInsets = if (path) androidx.compose.foundation.layout.WindowInsets.navigationBars else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!path) FamiliaTopBar(
                title = {
                    Text(success?.trip?.title ?: stringResource(R.string.trip_title), maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = { BackButton(onClick = onBack) },
                // The path draws its own top (fiche F1): this bar is only for the plain list.
                containerColor = Color.Transparent,
                actions = {
                    if (success?.canManage == true) {
                        TextButton(
                            onClick = onEditTrip,
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) {
                            Text(stringResource(R.string.trip_edit))
                        }
                    }
                    if (onShare != null && success != null) ShareButton(onClick = onShare)
                    HelpButton(ScreenHelp.TripDetail)
                },
            )
        },
        floatingActionButton = {
            if (success?.isParticipant == true) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    quickAdd?.let { QuickAddButton(it) }
                    // No big dark « + » at the bottom right (l'admin, 26/11): the « + » of the path adds at the end.
                    // DESIGN-99 A (E-10): on the path, steps are added by the « + » of « Le trajet »; no floating button over the cards.
                    if (!illustrated) {
                        FamiliaFab(stringResource(R.string.trip_add_step), onClick = onAddStep, expanded = fab.expanded)
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                TripDetailUiState.Loading -> SkeletonList(Modifier.padding(16.dp))
                TripDetailUiState.Missing -> EmptyState(
                    icon = Icons.Outlined.CardTravel,
                    title = stringResource(R.string.trip_missing_title),
                    body = stringResource(R.string.trip_missing_body),
                )
                TripDetailUiState.Error -> EmptyState(
                    icon = Icons.Outlined.CardTravel,
                    title = stringResource(R.string.trips_error_title),
                    body = stringResource(R.string.trips_error_body),
                    action = {
                        Button(onClick = onRetry, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.action_retry))
                        }
                    },
                )
                is TripDetailUiState.Success -> if (illustrated) {
                    PathContent(
                        state, onEditStep, onArrived, onClearArrival, checklist, photos, photoActions, onSeePhotos, packing, openAt, onOpenMap, onOpenWord, onOpenPacking, packingCount, satelliteToken, cover, timeline, onOpenDocuments, onOpenEnrich,
                        onBack = onBack,
                        onEditTrip = onEditTrip.takeIf { state.canManage },
                        onShare = onShare,
                        onOpenAbout = onOpenAbout,
                        stories = stories,
                        todayCard = todayCard,
                    )
                } else {
                    Content(state, onEditStep, onArrived, onClearArrival, checklist, photos, photoActions, packing, onOpenMap, onOpenWord)
                }
            }
        }
    }
}

@Composable
private fun Content(
    state: TripDetailUiState.Success,
    onEditStep: (String) -> Unit,
    onArrived: (String) -> Unit,
    onClearArrival: (String) -> Unit,
    checklist: ChecklistActions,
    photos: AlbumPhotosUiState,
    photoActions: PhotoActions,
    packing: (@Composable () -> Unit)?,
    onOpenMap: (() -> Unit)? = null,
    onOpenWord: ((stepId: String) -> Unit)? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Room at the bottom so the add button never hides the last step.
        contentPadding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 8.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
        verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
    ) {
        item(key = "summary") { Summary(state) }
        if (state.sendFailed) {
            item(key = "failed") {
                Text(
                    stringResource(R.string.trip_arrival_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item(key = "steps-title") { TripSectionTitle(stringResource(R.string.trip_steps)) }
        if (state.steps.isEmpty()) {
            item(key = "no-steps") {
                Text(
                    stringResource(if (state.isParticipant) R.string.trip_no_steps_participant else R.string.trip_no_steps),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.steps, key = { "step-${it.id}" }) { step ->
            StepCard(
                step = step,
                today = state.today,
                isParticipant = state.isParticipant,
                onEdit = { onEditStep(step.id) },
                onArrived = { onArrived(step.id) },
                onClearArrival = { onClearArrival(step.id) },
                onOpenWord = onOpenWord?.let { open -> { open(step.id) } },
            )
        }
        // The steps come first: on the way, « Bien arrivé » matters more than the figures, the photos and what to bring.
        tripFigures(state.trip, state.steps, photos.photos.size)?.let { figures ->
            item(key = "figures") { TripFiguresTile(figures) }
        }
        item(key = "photos-title") { TripSectionTitle(stringResource(R.string.trip_photos)) }
        item(key = "photos") {
            val empty = if (photos.canAdd) R.string.trip_photos_empty_participant else R.string.trip_photos_empty
            AlbumPhotosSection(photos, photoActions, stringResource(empty))
        }
        // « À prévoir » is for those who go (récit 86): a follower sees the steps, the photos and « bien arrivé ».
        if (state.isParticipant) {
            item(key = "checklist-title") { TripSectionTitle(stringResource(if (packing != null) R.string.packing_title else R.string.trip_checklist)) }
            item(key = "checklist") { PackingOrChecklist(state, checklist, packing) }
        }
        if (onOpenMap != null && state.steps.isNotEmpty()) {
            item(key = "map") { ClayLink(stringResource(R.string.trip_map_title), onClick = onOpenMap) }
        }
    }
}

/**
 * The trip as an illustrated path (R1 bis, maquette R6): the strip of the days on the sky, the path
 * through the days around the chosen one, then the chosen day with « Photos » and
 * « Comptes ». The carnet below holds the steps of that day, what to bring and the photos.
 */
@Composable
private fun PathContent(
    state: TripDetailUiState.Success,
    onEditStep: (String) -> Unit,
    onArrived: (String) -> Unit,
    onClearArrival: (String) -> Unit,
    checklist: ChecklistActions,
    photos: AlbumPhotosUiState,
    photoActions: PhotoActions,
    onSeePhotos: () -> Unit,
    packing: (@Composable () -> Unit)?,
    openAt: TripPart? = null,
    onOpenMap: (() -> Unit)? = null,
    onOpenWord: ((stepId: String) -> Unit)? = null,
    onOpenPacking: (() -> Unit)? = null,
    packingCount: Int = 0,
    satelliteToken: String = "",
    cover: (@Composable (TripDetailUiState.Success) -> Unit)? = null,
    timeline: TimelineActions? = null,
    onOpenDocuments: (() -> Unit)? = null,
    onOpenEnrich: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onEditTrip: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    /** « À savoir »: its own screen, like « Documents ». */
    onOpenAbout: (() -> Unit)? = null,
    stories: TripStoriesEntry? = null,
    todayCard: fr.familia.app.feature.trips.trace.TodayCardContent? = null,
) {
    val days = remember(state.trip.startDate, state.trip.endDate) { TripDays.of(state.trip) }
    // The day of the card: today during the trip, else its first day (no strip of days any more: « Le trajet » shows them all).
    val chosen = TripDays.firstShown(days, state.today)
    val daySteps = TripDays.stepsOf(state.steps, chosen, days)
    val places = daySteps.map { it.place }.distinct()
    val label = when {
        chosen == state.today && places.isNotEmpty() -> stringResource(R.string.trip_day_today_place, places.first())
        chosen == state.today -> stringResource(R.string.day_today)
        else -> places.firstOrNull()
    }
    val listState = rememberLazyListState()
    // Fiche F1 §5.1: the big photo card heads the sheet before, during and after the trip.
    val withCover = cover != null
    // « Bien arrivé » stays at hand on the day of the step only (DESIGN-102 A), for those who go.
    val nextStep = remember(state.steps, state.today) { StepArrivalDay.stepOfToday(state.steps, state.today) }
    val showNext = nextStep != null && state.isParticipant
    val context = androidx.compose.ui.platform.LocalContext.current
    val placed = remember(state.steps) { state.steps.filter { it.hasPosition } }
    // A new try each time the trip opens (retour d'essai du 24/11): a failure is never kept for hours.
    var mapFailed by remember { mutableStateOf(false) }
    var mapCause by remember { mutableStateOf<String?>(null) }
    var mapTry by remember { mutableStateOf(0) }
    val mapAllowed = remember { !talkBackOn(context) }
    // Règle 46: under 20 % unplugged, or with Android's saver, no satellite map (the path instead).
    val saving = rememberBatterySavingAtOpening()
    // The sheet and its heights stay when the map fails (spec A3): « Carte indisponible » and « Réessayer » above it.
    val mapLayout = satelliteToken.isNotBlank() && mapAllowed && !saving && placed.isNotEmpty()
    val satellite = mapLayout && !mapFailed
    // Page d'un voyage v1 A et C: « Valise », « Documents » and, when no globe nor map is shown, « Carte », right under the top.
    val packingLabel = stringResource(R.string.trip_quick_packing)
    val packingDescription = if (packingCount == 0) stringResource(R.string.packing_round_ready) else pluralStringResource(R.plurals.packing_round_todo, packingCount, packingCount)
    val documentsLabel = stringResource(R.string.trip_quick_documents)
    val documentsDescription = stringResource(R.string.documents_round_description)
    val mapLabel = stringResource(R.string.trip_quick_map)
    val mapDescription = stringResource(R.string.trip_map_open_description)
    val aboutLabel = stringResource(R.string.trip_quick_about)
    val aboutDescription = stringResource(R.string.about_places_description)
    val storiesLabel = stringResource(R.string.trip_quick_stories)
    val storiesDescription = stringResource(R.string.trip_quick_stories_description)
    val storiesTodo = stringResource(R.string.trip_quick_stories_todo)
    val hasDestinations = remember(state.trip, state.steps) { tripTimeline(state.trip, state.steps).destinations.isNotEmpty() }
    val quickTools = buildList {
        if (onOpenPacking != null && state.isParticipant) add(TripTool(packingLabel, packingDescription, onOpenPacking, badge = packingCount))
        if (onOpenDocuments != null && state.isParticipant) add(TripTool(documentsLabel, documentsDescription, onOpenDocuments))
        // Pastille « À savoir » (03/12): urgences, the anecdote, the language and the currency of each destination.
        if (onOpenAbout != null && hasDestinations) add(TripTool(aboutLabel, aboutDescription, onOpenAbout))
        // Récit 142 (accès A): « Stories », its orange dot when a day is to complete.
        if (stories != null) add(TripTool(storiesLabel, if (stories.dot) storiesTodo else storiesDescription, stories.onOpen, dot = stories.dot))
        // The satellite map is already above the sheet (règle 23): « Carte » only without it (battery, TalkBack, no map).
        if (onOpenMap != null && state.steps.isNotEmpty() && !satellite) add(TripTool(mapLabel, mapDescription, onOpenMap))
    }
    val todayStory = stories?.today
    val notebookIndex = (if (withCover) 1 else 0) + 2 + (if (quickTools.isNotEmpty()) 1 else 0) + (if (todayStory != null) 1 else 0) + (if (todayCard != null) 1 else 0) + (if (state.sendFailed) 1 else 0) + (if (showNext) 2 else 0)
    // Opened from « Étapes » or « À prévoir » of the list: that part first, once.
    var opened by rememberSaveable(state.trip.id) { mutableStateOf(false) }
    LaunchedEffect(openAt) {
        if (opened || openAt == null) return@LaunchedEffect
        opened = true
        when (openAt) {
            TripPart.Steps -> listState.scrollToItem(notebookIndex)
            // « À prévoir » has its own screen now (récit 98): the list opens « Valise » directly.
            TripPart.ToBring -> Unit
        }
    }
    // An « APK de publication » without its token says so in « Plantages » (a test APK has none on purpose).
    LaunchedEffect(Unit) { if (satelliteToken.isBlank()) MapFailureLog.record(context, MapUnavailable.NoToken()) }
    // The sheet has three heights: low (the map above), high, and the whole screen (règle 8).
    // Fiche F1 §2: the sheet opens in the middle (48 %).
    var level by rememberSaveable(state.trip.id) { mutableStateOf(1) }
    // E-60: the screen of the trip is there; the log says how long after the touch.
    LaunchedEffect(state.trip.id) { TripOpenTiming.reached("écran") }
    val expanded = level >= 1
    var selected by rememberSaveable(state.trip.id) { mutableStateOf<Int?>(null) }
    // Back first puts the map back as it was (règle 25, « Retour dézoome »); it never lowers the sheet:
    // it goes straight to the screen before (l'admin, 26/11).
    androidx.activity.compose.BackHandler(enabled = mapLayout && selected != null) { selected = null }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    // Three heights as on the prototype (DESIGN-98 A): 22 % at the bottom, 48 % in the middle, the whole screen.
    val lowHeight = maxHeight * backdropSheetShare(0)
    val sheetHeight by androidx.compose.animation.core.animateDpAsState(
        maxHeight * backdropSheetShare(level),
        label = "sheet",
    )
    if (mapLayout && mapFailed) {
        MapUnavailableNotice(
            onRetry = { mapFailed = false; mapTry++ },
            reason = mapCause,
            modifier = Modifier.fillMaxWidth().height(maxHeight - lowHeight),
        )
    }
    if (satellite) key(mapTry) {
        val next = remember(state.steps) { placed.indexOfFirst { it.arrival == null } }
        TripSatelliteMap(
            token = satelliteToken,
            points = placed.map { GeoPoint(it.lat!!, it.lng!!) },
            names = placed.map { it.place },
            arrived = placed.map { it.arrival != null },
            labels = remember(state.steps) { mapLabels(placed, tripTimeline(state.trip, state.steps)) },
            // The first photo of each destination in its round (récit 110, règle 7): only photos this person can see.
            photoPaths = remember(placed, timeline?.photos) { fr.familia.app.feature.trips.map.markerPhotoPaths(placed.map { it.id }, timeline?.photos.orEmpty()) },
            nextIndex = next,
            selected = selected,
            onSelect = { selected = it },
            intro = !animationsOff(context),
            sheetHigh = expanded,
            bottomPaddingDp = lowHeight.value.toDouble(),
            onFailed = { mapCause = it.detail; mapFailed = true },
            settingsAtTop = true,
            // E-59: in the middle, a touch on the map lowers the sheet one height.
            onEmptyTap = { if (level == 1 && selected == null) level = 0 },
            modifier = Modifier.fillMaxSize(),
        )
    }
    val countdown = tripCountdown(state.trip.startDate, state.trip.endDate, state.today)
    // Fiche F1 §3: the top floats over the map; on the whole screen the sheet covers it.
    if (mapLayout && level < 2) {
        TripHeader(state.trip, state.participants, countdown, onBack, onEditTrip, onShare, showCredit = satellite)
    }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .then(if (mapLayout) Modifier.height(sheetHeight).clip(RoundedCornerShape(topStart = FamRadius.Large, topEnd = FamRadius.Large)).background(TripPathColors.Sky).sheetDrag(level) { level = it.coerceIn(0, 2) } else Modifier.fillMaxSize()),
    ) {
    if (!mapLayout) {
        TripHeader(
            state.trip, state.participants, countdown, onBack, onEditTrip, onShare, showCredit = false,
            modifier = Modifier.background(state.trip.landscape.palette.sky).padding(bottom = 8.dp),
        )
    }
    if (mapLayout && level == 2) Spacer(Modifier.statusBarsPadding())
    if (mapLayout) SheetHandle(level, onLevel = { level = it.coerceIn(0, 2) })
    // Page d'un voyage v1 A: once the photo is gone up, a band keeps the name of the trip and its nights in view.
    val coverIndex = if (saving) 1 else 0
    val coverGone by remember(withCover, coverIndex) { derivedStateOf { withCover && listState.firstVisibleItemIndex > coverIndex } }
    val line = remember(state.trip, state.steps) { tripTimeline(state.trip, state.steps) }
    Box(Modifier.weight(1f)) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        // Room at the bottom so the add button never hides the last line.
        contentPadding = PaddingValues(bottom = FamiliaFabDefaults.ListBottomSpace),
    ) {
        if (saving) {
            item(key = "battery") { BatterySavingBanner(Modifier.padding(horizontal = ClaySpacing.screen, vertical = 8.dp)) }
        }
        if (withCover && cover != null) {
            item(key = "cover") { Box(Modifier.padding(horizontal = ClaySpacing.screen, vertical = 8.dp)) { cover(state) } }
        }
        if (!satellite) item(key = "path") { TripPathIllustration(days, chosen, state.today, label, landscape = state.trip.landscape) }
        // Page d'un voyage v1 A: the dates and their pencil, who goes with « Avec l'IA », then Valise, Documents (and Carte).
        item(key = "dates") {
            TripDatesRow(state.trip, onEditTrip, Modifier.padding(start = 12.dp, end = 16.dp, top = 4.dp))
        }
        item(key = "people") {
            Row(Modifier.fillMaxWidth().padding(horizontal = ClaySpacing.screen, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                TripPeopleRow(state.people, state.participants, Modifier.weight(1f))
                if (onOpenEnrich != null && state.isParticipant) TripEnrichPill(onOpenEnrich, Modifier.padding(start = 8.dp))
            }
        }
        if (quickTools.isNotEmpty()) {
            item(key = "quick") { TripQuickButtons(quickTools, Modifier.padding(horizontal = ClaySpacing.screen, vertical = 4.dp)) }
        }
        // Récit 151 (maquette A): « Aujourd'hui », « Tracer ma journée » at its head, then the places of the day.
        if (todayCard != null) {
            item(key = "today") { fr.familia.app.feature.trips.trace.TodayCard(todayCard, Modifier.padding(horizontal = ClaySpacing.screen, vertical = 6.dp)) }
        }
        // Récit 142 (écran A): the story of today, for those who go, during the trip.
        if (todayStory != null) {
            item(key = "story-today") { TodayStoryCard(todayStory, Modifier.padding(horizontal = ClaySpacing.screen, vertical = 6.dp)) }
        }
        if (state.sendFailed) {
            item(key = "failed") {
                Text(
                    stringResource(R.string.trip_arrival_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
                )
            }
        }
        if (showNext && nextStep != null) {
            item(key = "next-title") {
                TripSectionTitle(stringResource(R.string.timeline_next), Modifier.padding(horizontal = ClaySpacing.screen), color = TripSheetColors.Ink)
            }
            item(key = "next-${nextStep.id}") {
                StepCard(
                    step = nextStep,
                    today = state.today,
                    isParticipant = state.isParticipant,
                    onEdit = { onEditStep(nextStep.id) },
                    onArrived = { onArrived(nextStep.id) },
                    onClearArrival = { onClearArrival(nextStep.id) },
                    onOpenWord = onOpenWord?.let { open -> { open(nextStep.id) } },
                    modifier = Modifier.padding(horizontal = ClaySpacing.screen, vertical = ClaySpacing.between / 2),
                )
            }
        }
        item(key = "timeline") {
            Box(Modifier.padding(horizontal = ClaySpacing.screen, vertical = 8.dp)) {
                TripTimelineSection(state.trip, state.steps, timeline ?: TimelineActions(onOpen = onEditStep), today = state.today)
            }
        }
        item(key = "photos-title") {
            // E-50: on the cream sheet, the title in dark ink, never the red of the theme.
            TripSectionTitle(stringResource(R.string.trip_photos), Modifier.padding(horizontal = ClaySpacing.screen), color = TripSheetColors.Ink)
        }
        item(key = "photos") {
            val empty = if (photos.canAdd) R.string.trip_photos_empty_participant else R.string.trip_photos_empty
            Box(Modifier.padding(horizontal = ClaySpacing.screen, vertical = 8.dp)) {
                AlbumPhotosSection(photos, photoActions, stringResource(empty))
            }
        }
    }
    if (coverGone) TripStickyBand(state.trip.title, line.planned, line.total, Modifier.align(Alignment.TopCenter))
    }
    }
    }
}

/**
 * The handle of the sheet (règles 7 and 8, retour E-59): the whole width × 72 dp at the top of the
 * sheet. A drag of 32 dp or a quick flick goes one height further or back; a touch goes to the next
 * height (low → middle → whole screen, whole screen → middle); on the whole screen an arrow of
 * 56 dp at the top left lowers it.
 */
@Composable
internal fun SheetHandle(level: Int, onLevel: (Int) -> Unit) {
    var dragged by remember { mutableStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val label = stringResource(if (level == 2) R.string.trip_sheet_lower else R.string.trip_sheet_raise)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_HANDLE_HEIGHT)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { dragged += it },
                onDragStopped = { velocity ->
                    onLevel(sheetLevelAfterDrag(level, dragged / density, velocity / density))
                    dragged = 0f
                },
            )
            .clickable(role = Role.Button, onClickLabel = label) { onLevel(sheetLevelAfterTap(level)) },
        contentAlignment = Alignment.Center,
    ) {
        // Fiche F1 §2: a grey bar of 44 × 5 dp; on the whole screen an arrow at the top left instead.
        if (level < 2) Box(Modifier.size(width = 44.dp, height = 5.dp).clip(FamRadius.Circle).background(Fam.Edge))
        if (level == 2) {
            androidx.compose.material3.IconButton(onClick = { onLevel(1) }, modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(56.dp)) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Filled.ArrowDownward,
                    contentDescription = stringResource(R.string.trip_sheet_lower),
                    tint = TripPathColors.Ink,
                )
            }
        }
    }
}

/** E-59: the zone of the handle, the whole width of the sheet. */
internal val SHEET_HANDLE_HEIGHT = 72.dp

/** E-59: a drag of this many dp, or a flick this fast (dp per second), goes to the next height. */
internal const val SHEET_DRAG_DP = 32f
internal const val SHEET_FLICK_DP_PER_S = 600f

/** Pure rule (E-59): the height after a drag of [draggedDp] (up is negative) ending at [velocityDp] dp/s. */
internal fun sheetLevelAfterDrag(level: Int, draggedDp: Float, velocityDp: Float): Int {
    val up = draggedDp <= -SHEET_DRAG_DP || velocityDp <= -SHEET_FLICK_DP_PER_S
    val down = draggedDp >= SHEET_DRAG_DP || velocityDp >= SHEET_FLICK_DP_PER_S
    return when {
        up && !down -> (level + 1).coerceAtMost(2)
        down && !up -> (level - 1).coerceAtLeast(0)
        else -> level
    }
}

/** Pure rule (E-59): a touch on the handle goes to the next height, and back to the middle from the whole screen. */
internal fun sheetLevelAfterTap(level: Int): Int = if (level >= 2) 1 else level + 1

/**
 * E-59: a drag anywhere in the sheet moves it once its content cannot scroll further: the list
 * scrolls first, what is left of the drag goes to the sheet.
 */
internal fun Modifier.sheetDrag(level: Int, onLevel: (Int) -> Unit): Modifier = composed {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val currentLevel = androidx.compose.runtime.rememberUpdatedState(level)
    val currentOnLevel = androidx.compose.runtime.rememberUpdatedState(onLevel)
    val connection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var left = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) left += available.y
                return Offset.Zero
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                // A finger moving down drags the content down (positive y); the sheet goes down then.
                val next = sheetLevelAfterDrag(currentLevel.value, left / density, 0f)
                left = 0f
                if (next != currentLevel.value) currentOnLevel.value(next)
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }
    nestedScroll(connection)
}

/** « À prévoir » as before, or, with packingList (récit 62), « Pour tout le monde » then the bags. */
@Composable
private fun PackingOrChecklist(state: TripDetailUiState.Success, checklist: ChecklistActions, packing: (@Composable () -> Unit)?) {
    if (packing == null) {
        TripChecklist(state.items, state.assignees, state.isParticipant, checklist)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.packing_everyone), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        TripChecklist(state.items, state.assignees, state.isParticipant, checklist)
        packing()
    }
}

/** « 4 nuits avant le départ », « Demain », « Jour 2 sur 6 »; nothing once the trip is over. */
@Composable
private fun CountdownLine(countdown: TripCountdown, color: Color = Color.Unspecified) {
    val text = when (countdown) {
        is TripCountdown.NightsBefore -> pluralStringResource(R.plurals.trip_countdown_nights, countdown.nights, countdown.nights)
        TripCountdown.Tomorrow -> stringResource(R.string.trip_countdown_tomorrow)
        TripCountdown.DepartureDay -> stringResource(R.string.trip_countdown_today)
        is TripCountdown.During -> stringResource(R.string.trip_countdown_during, countdown.day, countdown.of)
        TripCountdown.Over -> return
    }
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
}

@Composable
private fun Summary(state: TripDetailUiState.Success) {
    val variant = FamiliaClay.colors.onTintVariant(ClayTint.Family)
    // The point of the screen: when and with whom (DESIGN-11).
    ClayCard(Modifier.fillMaxWidth(), tint = ClayTint.Family, emphasis = true) {
        CountdownLine(tripCountdown(state.trip.startDate, state.trip.endDate, state.today))
        ClayCardTitle(tripDatesLabel(state.trip, state.today), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.trip_with, joinNames(state.participants)),
            style = MaterialTheme.typography.bodyLarge,
            color = variant,
        )
        Text(
            pluralStringResource(R.plurals.trip_followers, state.followers, state.followers),
            style = MaterialTheme.typography.bodyMedium,
            color = variant,
        )
        Text(
            stringResource(R.string.trip_created_by, state.trip.creatorName),
            style = MaterialTheme.typography.bodyMedium,
            color = variant,
        )
    }
}

@Composable
private fun StepCard(
    step: TripStep,
    today: LocalDate,
    isParticipant: Boolean,
    onEdit: () -> Unit,
    onArrived: () -> Unit,
    onClearArrival: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWord: (() -> Unit)? = null,
) {
    val variant = FamiliaClay.colors.onTintVariant(ClayTint.Plain)
    ClayCard(
        modifier = modifier.fillMaxWidth(),
        onClick = if (isParticipant) onEdit else null,
        onClickLabel = stringResource(R.string.trip_step_edit_action),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(stepTypeIcon(step.type), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stepTypeLabel(step.type), style = MaterialTheme.typography.labelLarge, color = variant)
                Text(step.place, style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.trip_step_depart, whenLabel(step.departDate, step.departTime, today)),
            style = MaterialTheme.typography.bodyMedium,
            color = variant,
        )
        if (step.arriveDate != null || step.arriveTime != null) {
            Text(
                stringResource(R.string.trip_step_arrive, whenLabel(step.arriveDate ?: step.departDate, step.arriveTime, today)),
                style = MaterialTheme.typography.bodyMedium,
                color = variant,
            )
        }
        step.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Spacer(Modifier.height(8.dp))
        val arrival = step.arrival
        // Not the day of the step (DESIGN-102 A): no « Bien arrivé » weeks before the departure.
        if (arrival != null) {
            ArrivedRow(arrival, today, isParticipant, onClearArrival)
        } else if (StepArrivalDay.isOpen(step, today)) {
            if (isParticipant) {
                FilledTonalButton(onClick = onArrived, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.trip_arrived_action))
                }
            } else {
                Text(stringResource(R.string.trip_not_arrived), style = MaterialTheme.typography.bodyMedium, color = variant)
            }
        }
        // The word of the step (récit 88): written by a participant, read by the followers.
        if (onOpenWord != null && StepArrivalDay.hasStarted(step, today)) {
            TextButton(onClick = onOpenWord, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.word_title)) }
        }
    }
}

/** « Bien arrivé, signalé par Lou à 9 h 52 », with « Annuler » for a participant. */
@Composable
private fun ArrivedRow(arrival: TripArrival, today: LocalDate, isParticipant: Boolean, onClearArrival: () -> Unit) {
    val at = arrival.at?.atZone(FAMILY_ZONE)
    val label = if (at == null) {
        stringResource(R.string.trip_arrived_by, arrival.name)
    } else {
        stringResource(R.string.trip_arrived_by_at, arrival.name, whenLabel(at.toLocalDate(), at.toLocalTime(), today))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
    }
    if (isParticipant) {
        TextButton(onClick = onClearArrival, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(R.string.trip_arrived_undo))
        }
    }
}

/** "samedi 10 juillet, 8 h 15", or the day alone; it always follows other words. */
@Composable
private fun whenLabel(day: LocalDate, time: LocalTime?, today: LocalDate): String {
    val date = formatDay(day, today).lowercase(Locale.FRANCE)
    return if (time == null) date else stringResource(R.string.trip_day_time, date, formatTime(time))
}

/** Fictional trip for previews and screenshots. */
internal fun previewTripDetail(isParticipant: Boolean = true, withPositions: Boolean = false): TripDetailUiState.Success {
    val start = LocalDate.of(2027, 8, 2)
    return TripDetailUiState.Success(
        trip = Trip("1", "Corse", start, LocalDate.of(2027, 8, 16), listOf("a", "b", "c"), listOf("a", "b", "c", "d"), "a", "Camille"),
        participants = listOf("Camille", "Inès", "Noé"),
        followers = 11,
        steps = listOf(
            TripStep(
                "s1", StepType.Flight, "Ajaccio", start, LocalTime.of(8, 15), start, LocalTime.of(9, 40), "Vol AF 7520",
                arrival = TripArrival(Instant.parse("2027-08-02T07:52:00Z"), "b", "Inès"),
            ),
            TripStep("s2", StepType.Lodging, "Gîte de Porto", start, LocalTime.of(16, 0), LocalDate.of(2027, 8, 9), null, null),
            TripStep("s3", StepType.Car, "Bonifacio", LocalDate.of(2027, 8, 9), LocalTime.of(10, 0), LocalDate.of(2027, 8, 9), LocalTime.of(13, 30), null),
        ).let { steps ->
            if (!withPositions) steps else steps.zip(listOf(41.92 to 8.74, 42.27 to 8.70, 41.39 to 9.16)) { s, p -> s.copy(lat = p.first, lng = p.second) }
        },
        canManage = true,
        isParticipant = isParticipant,
        today = start,
        items = listOf(
            TripItem("i1", "Réserver la voiture", "b", "Inès", done = false),
            TripItem("i2", "Crème solaire", null, null, done = false),
            TripItem("i3", "Billets d'avion", "a", "Camille", done = true),
        ),
        assignees = listOf(ItemAssignee("a", "Camille"), ItemAssignee("b", "Inès"), ItemAssignee("c", "Noé")),
    )
}

@FamiliaPreviews
@Composable
private fun TripDetailScreenPreview() {
    FamiliaTheme { Surface { TripDetailScreen(previewTripDetail(), {}, {}, {}, {}, {}, {}, {}, photos = previewAlbumPhotos()) } }
}

@FamiliaPreviews
@Composable
private fun TripDetailPathPreview() {
    FamiliaTheme {
        Surface {
            TripDetailScreen(
                previewTripDetail().copy(today = LocalDate.of(2027, 8, 3)),
                {}, {}, {}, {}, {}, {}, {},
                photos = previewAlbumPhotos(),
                illustrated = true,
            )
        }
    }
}
