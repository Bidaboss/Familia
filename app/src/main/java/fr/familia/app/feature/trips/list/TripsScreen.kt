package fr.familia.app.feature.trips.list

import fr.familia.app.core.ui.talkBackOn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.family.FamilyPhotos
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.TravelPlace
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripLandscape
import fr.familia.app.core.navigation.AccountButton
import fr.familia.app.core.power.EcoLine
import fr.familia.app.core.power.rememberBatterySaving
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPicto
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.core.ui.usefulTextMaxLines
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.PlaceCover
import fr.familia.app.feature.trips.TripOpenTiming
import fr.familia.app.feature.trips.carnet.ManualTrip
import fr.familia.app.feature.trips.carnet.manualGroups
import fr.familia.app.feature.trips.detail.SheetHandle
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.detail.drawLandscape
import fr.familia.app.feature.trips.detail.height
import fr.familia.app.feature.trips.detail.palette
import fr.familia.app.feature.trips.detail.rememberSheetMotion
import fr.familia.app.feature.trips.detail.rememberShownCover
import fr.familia.app.feature.trips.detail.sheetDrag
import fr.familia.app.feature.trips.joinNames
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.feature.trips.map.GlobeHealth
import java.time.LocalDate

/** A part of a trip that the card of the next trip opens directly. */
enum class TripPart { Steps, ToBring }

/**
 * The trips the member follows (récit 80, DESIGN-52 B): « À venir » shows the path to the next
 * trip, then the others; « Souvenirs » the past ones in a grid. The colors of the inside of a trip,
 * whatever the theme. Stateless.
 */
@Composable
fun TripsScreen(
    state: TripsUiState,
    onRetry: () -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    onAddTrip: () -> Unit,
    /** Null when the list is a tab of the bar: nothing to go back to. */
    onBack: (() -> Unit)?,
    onOpenAlbums: (() -> Unit)? = null,
    /** Public Mapbox token of this APK; blank: no globe, the drawn landscape stays (récit 99). */
    globeToken: String = "",
    /** « Carnet de baroudeur » (récit 107); null: no button. */
    onOpenCarnet: (() -> Unit)? = null,
    /** The destinations the member added by hand to the carnet (règle 38): in Souvenirs and a mark on the globe. */
    handAdded: List<TravelPlace> = emptyList(),
    /** The member's avatar at the far right of the bar (E-62), which opens the account sheet; null: none. */
    account: Member? = null,
    onAccount: (() -> Unit)? = null,
) {
    var souvenirs by rememberSaveable { mutableStateOf(false) }
    var globeStopped by rememberSaveable { mutableStateOf(false) }
    // The globe gave up (slow phone, no network, Mapbox error): the landscape from now on, and for 6 h on this phone.
    var globeFailed by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val success = state as? TripsUiState.Success
    val globeAllowed = remember { GlobeHealth.usable(context) && !talkBackOn(context) }
    // Règle 46: no globe while the battery is saved (under 20 % unplugged, or Android's saver).
    val saving = rememberBatterySaving()
    // Retour du 25/11 soir : the globe turns even when no trip is planned yet, the sheet saying so under it.
    // AUDIT-16: the globe and its sheet do not wait for the trips: back from a trip, the list keeps its height
    // while it loads, instead of the whole screen for a second then the sheet going down.
    val globeOn = tripsGlobeOn(globeToken, globeAllowed, globeFailed, saving)
    val markers = if (success == null || !globeOn) {
        emptyList()
    } else if (souvenirs) {
        success.past.mapNotNull { s -> s.place?.let { GlobeMarker(it, false, s.trip.id, s.placeName.orEmpty()) } }
    } else {
        (success.ongoing + success.upcoming).mapNotNull { s -> s.place?.let { GlobeMarker(it, false, s.trip.id, s.placeName.orEmpty()) } }
            .let { list -> list.mapIndexed { i, m -> if (i == 0) m.copy(highlighted = true) else m } }
    }
    // Opening a trip from the globe (E-60): the camera starts to fly there and the trip opens after a third of a second; a second touch opens it at once.
    var flight by remember { mutableStateOf<GlobeFlight?>(null) }
    var flights by remember { mutableStateOf(0) }
    val still = remember { animationsOff(context) }
    androidx.compose.runtime.LaunchedEffect(flight?.id) {
        flight?.let {
            kotlinx.coroutines.delay(OPEN_AFTER_FLIGHT_MILLIS)
            flight = null
            onOpenTrip(it.tripId)
        }
    }
    val openTrip: (String) -> Unit = { id ->
        TripOpenTiming.touched()
        val place = success?.let { (it.ongoing + it.upcoming + it.past).firstOrNull { s -> s.trip.id == id }?.place }
        if (globeOn && place != null && !still && flight == null) {
            flights++
            flight = GlobeFlight(flights, id, place)
        } else {
            flight = null
            onOpenTrip(id)
        }
    }
    // E-24, DESIGN-98 A: the sheet of the trips has the three heights of the prototype, the middle first.
    // AUDIT-9: Retour leaves « Voyages » whatever the height, as on the page of a trip.
    var level by rememberSaveable { mutableStateOf(1) }
    // Low sheet, more globe: it keeps its centre above the sheet.
    // E-65: where the top of the sheet is, from the bottom of the screen, for the globe above it.
    var screenBottom by remember { mutableStateOf(0f) }
    var sheetTop by remember { mutableStateOf(0f) }
    // AUDIT-8: the sheet follows the finger; the globe frames itself again only once the sheet is put down.
    val motion = rememberSheetMotion()
    var globeInset by remember { mutableStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(motion) {
        androidx.compose.runtime.snapshotFlow { if (motion.moving) null else (screenBottom - sheetTop).coerceAtLeast(0f) }
            .collect { inset -> if (inset != null) globeInset = inset }
    }
    // Over the globe the top bar sits on the night sky.
    val dark = globeOn
    val skyColor = if (dark) Color.Transparent else TripPathColors.Sky
    Box(Modifier.fillMaxSize().onGloballyPositioned { screenBottom = it.positionInRoot().y + it.size.height }.then(if (dark) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Fam.NightSky, Fam.NightSkyDeep))) else Modifier)) {
    val fab = rememberFabScroll()
    CompositionLocalProvider(LocalContentColor provides TripPathColors.Ink) {
        Scaffold(
            modifier = Modifier.nestedScroll(fab.connection),
            containerColor = skyColor,
            contentColor = TripPathColors.Ink,
            topBar = {
                Column(Modifier.background(skyColor).statusBarsPadding()) {
                    TripsTopBar(onBack, onDark = dark, onOpenCarnet = onOpenCarnet, account = account, onAccount = onAccount)
                }
            },
            // E-28: the yellow pill of the prototype, floating bottom right over the list, not a dark bar.
            // E-68: the sheet goes down to the bottom of the screen, under the navigation bar, its content above it.
            contentWindowInsets = if (globeOn) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            floatingActionButton = {
                // E-68: the sheet low leaves no room under « À venir | Souvenirs »: the button comes back with the sheet up.
                if (success?.canCreate == true && !(globeOn && level == 0)) Box(Modifier.navigationBarsPadding()) { NewTripButton(onAddTrip, fab.expanded) }
            },
        ) { padding ->
            // E-69: the globe lies inside the content of the Scaffold, not under it: the surface of a
            // Scaffold takes every touch, and the globe never had its drag, its dots or its long touch.
            if (globeOn) {
                TripsGlobe(
                    token = globeToken,
                    markers = markers,
                    handAdded = handAdded.map { GeoPoint(it.lat, it.lng) },
                    souvenirs = souvenirs,
                    stopped = globeStopped,
                    flight = flight,
                    onFailed = { GlobeHealth.markFailed(context); globeFailed = true },
                    onOpenTrip = { id -> openTrip(id) },
                    accent = fr.familia.app.core.theme.LocalClayStyle.current.tabPill,
                    // Demande de l'admin du 29/11: zoomed out as far as it goes on arrival.
                    zoom = GLOBE_ARRIVAL_ZOOM,
                    // E-65: the whole screen, the camera keeping the sheet as its bottom padding.
                    bottomInsetDp = with(LocalDensity.current) { globeInset.toDp().value },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
              val sheet = motion.height(maxHeight, level, sheeted = globeOn)
              if (globeOn && level < 2) {
                GlobeCredit(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 72.dp, bottom = sheet + 8.dp))
                GlobeAnimSwitch(
                    on = !globeStopped,
                    onToggle = { globeStopped = !globeStopped },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = sheet + 4.dp),
                )
              }
              Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(sheet)
                    .onGloballyPositioned { sheetTop = it.positionInRoot().y }
                    .then(if (globeOn) Modifier.clip(RoundedCornerShape(topStart = FamRadius.Large, topEnd = FamRadius.Large)).background(TripPathColors.Sky).sheetDrag(motion, level) { level = it.coerceIn(0, 2) } else Modifier),
              ) {
              if (globeOn) SheetHandle(level, motion, onLevel = { level = it.coerceIn(0, 2) })
              // Liste des voyages, option A (décision de l'admin du 01/12): the title of the side shown in big, and one
              // pill on the right for the other side, « 📷 Souvenirs » without a number, or the suitcases and « À venir ».
              // The hand-added destinations (règle 38) count too: a member with only those sees « Souvenirs ».
              if (success != null && !(success.isEmpty && handAdded.isEmpty())) {
                  TripsTitle(
                      souvenirs,
                      onChoose = { souvenirs = it },
                      Modifier.padding(start = 16.dp, end = 16.dp, top = if (globeOn) 0.dp else 8.dp, bottom = 4.dp),
                  )
              }
              // Économie d'énergie (maquette economie-energie-v3, validée le 04/12): one green line « 🔋 18 % ·
              // économie d'énergie » and its « i », instead of the big block; the sheet says why.
              if (saving) EcoLine(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
              Box(Modifier.weight(1f).fillMaxWidth().then(if (globeOn) Modifier.navigationBarsPadding() else Modifier)) {
                when (state) {
                    TripsUiState.Loading -> SkeletonList(Modifier.padding(16.dp))
                    TripsUiState.Error -> ErrorState(onRetry = onRetry, title = stringResource(R.string.trips_error_title))
                    is TripsUiState.Success -> when {
                        state.isEmpty && handAdded.isEmpty() && !state.canCreate -> EmptyState(
                            icon = Icons.Outlined.CardTravel,
                            title = stringResource(R.string.trips_empty_title),
                            body = stringResource(R.string.trips_empty_body_child),
                            action = onOpenAlbums?.let { open -> { ClayLink(stringResource(R.string.trips_empty_albums), onClick = open) } },
                            mascot = true,
                        )
                        souvenirs -> Souvenirs(state, openTrip, handAdded, onOpenCarnet)
                        // Économie d'énergie: neither globe nor drawn landscape, the tiles of the trips come up
                        // in their place, in the order of the dates (04/12). Both come back once plugged in.
                        else -> Coming(state, openTrip, withLandscape = !globeOn && !saving)
                    }
                }
              }
              }
            }
        }
    }
    }
}

/** The round « Retour », « Voyages » (or [title]) in the title font, the round « ? ». */
@Composable
internal fun TripsTopBar(
    onBack: (() -> Unit)?,
    title: String = stringResource(R.string.trips_title),
    help: ScreenHelp = ScreenHelp.Trips,
    onDark: Boolean = false,
    onOpenCarnet: (() -> Unit)? = null,
    account: Member? = null,
    onAccount: (() -> Unit)? = null,
    /** A round button of the screen before « ? » (the « ⋯ » of the page of a place). */
    menu: (@Composable () -> Unit)? = null,
    /** 2 on the forms, so that « Le mot de l'étape » is whole on a small phone. */
    titleLines: Int = 1,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onBack != null) Surface(shape = CircleShape, color = Fam.Surface, contentColor = TripPathColors.Ink) { BackButton(onClick = onBack) }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (onDark) Fam.OnDark else TripPathColors.Ink,
            // Short on room (E-62): the title gives way, never the 56 dp buttons.
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
        )
        // « Carnet de baroudeur » (récit 107): the round button left of « ? », as in the prototype.
        if (onOpenCarnet != null) {
            Surface(shape = CircleShape, color = Fam.Surface, contentColor = TripPathColors.Ink) {
                IconButton(onClick = onOpenCarnet, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.BarChart, contentDescription = stringResource(R.string.carnet_open))
                }
            }
        }
        menu?.invoke()
        Surface(shape = CircleShape, color = Fam.Surface, contentColor = TripPathColors.Ink) { HelpButton(help) }
        // E-62: the same avatar as the other tabs, at the far right: avatar, aide, carnet from right to left.
        if (account != null && onAccount != null) AccountButton(account, onAccount)
    }
}

/**
 * Option A of the list (décision de l'admin du 01/12): « À venir » (or « Souvenirs ») in big, and on
 * the right a white pill to the other side: « 📷 Souvenirs », or the two suitcases and « À venir ».
 * 44 dp seen, 56 dp to touch. No number, no two-button switch.
 */
@Composable
private fun TripsTitle(souvenirs: Boolean, onChoose: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(if (souvenirs) R.string.trips_souvenirs else R.string.trips_upcoming),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TripPathColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        val other = stringResource(if (souvenirs) R.string.trips_upcoming else R.string.trips_souvenirs)
        Box(
            Modifier
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.trips_switch_to, other), onClick = { onChoose(!souvenirs) }),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .shadow(2.dp, CircleShape)
                    .background(Fam.Surface, CircleShape)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (souvenirs) {
                    FamiliaPicto(Picto.Luggage, height = 24.dp)
                } else {
                    Text("📷", fontSize = FamSize.Body, modifier = Modifier.clearAndSetSemantics { })
                }
                Text(other, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TripPathColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The credit of Mapbox and of the Esri images, just above the sheet that covers the one of the map. */
@Composable
internal fun GlobeCredit(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.trip_map_credit),
        fontSize = FamSize.Note,
        color = Fam.OnDark,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
        style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Fam.PhotoShade, androidx.compose.ui.geometry.Offset(0f, 1f), blurRadius = 4f)).inRunningFont(),
    )
}

/**
 * The small dark « Anim » box at the bottom right of the globe (E-39, prototype): it stops and starts
 * the rotation (an animation longer than 5 s can always be stopped). 56 dp to touch.
 */
@Composable
private fun GlobeAnimSwitch(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    // AUDIT-22: pause while the globe turns, play once it is stopped, instead of the word « Anim ».
    val label = stringResource(if (on) R.string.globe_list_anim_stop else R.string.globe_list_anim_start)
    androidx.compose.material3.IconButton(onClick = onToggle, modifier = modifier.size(56.dp)) {
        Box(
            Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Fam.TripPill),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                if (on) androidx.compose.material.icons.Icons.Filled.Pause else androidx.compose.material.icons.Icons.Filled.PlayArrow,
                contentDescription = label,
                tint = Fam.OnDark,
            )
        }
    }
}

/** « ＋ Nouveau voyage »: the one creation button of every menu (spec boutons-creation). */
@Composable
private fun NewTripButton(onClick: () -> Unit, expanded: Boolean) {
    FamiliaFab(stringResource(R.string.trips_add), onClick = onClick, expanded = expanded)
}

/** « À venir »: the landscape to the next trip and its card on the dune, then the others on the sand. */
@Composable
private fun Coming(
    state: TripsUiState.Success,
    onOpenTrip: (String) -> Unit,
    withLandscape: Boolean = true,
) {
    val plan = tripsPathPlan(state.ongoing, state.upcoming)
    val hero = plan.hero
    val goal = when {
        hero == null -> LandscapeGoal.Nothing(stringResource(R.string.trips_next_adventure))
        plan.heroOngoing -> {
            val days = tripLength(hero.trip)
            val day = tripDayNumber(hero.trip, state.today)
            LandscapeGoal.Ongoing(day, days, stringResource(R.string.trips_day_of, day, days))
        }
        else -> LandscapeGoal.Next
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = FamiliaFabDefaults.ListBottomSpace)) {
        val landscape = hero?.trip?.landscape ?: TripLandscape.Dunes
        // E-36: over the globe there is no landscape, so no sand band under the cards either.
        val ground = if (withLandscape) landscape.palette.near else Color.Transparent
        if (withLandscape) item(key = "landscape") { TripsLandscape(goal, stringResource(R.string.day_today), landscape = landscape) }
        item(key = "hero") {
            Box(Modifier.fillMaxWidth().background(ground).padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (hero != null) {
                    HeroCard(hero, plan.heroOngoing, state.today, onOpenTrip)
                } else {
                    Text(
                        stringResource(if (state.canCreate) R.string.trips_none_coming else R.string.trips_none_coming_child),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TripPathColors.Ink,
                        modifier = Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Fam.Surface).padding(16.dp),
                    )
                }
            }
        }
        rows(R.string.trips_now, "now", plan.now, state.today, ground, onOpenTrip)
        // Retour du 29/11 : les voyages de « Ensuite » prennent la même grande carte que le premier.
        // Option A (décision de l'admin du 01/12): no more « Ensuite » title, the next trips simply follow.
        rows(null, "then", plan.next, state.today, ground, onOpenTrip, big = true)
        item(key = "sand") { Spacer(Modifier.fillMaxWidth().heightIn(min = 24.dp).background(ground)) }
    }
}

private fun LazyListScope.rows(
    title: Int?,
    key: String,
    trips: List<TripSummary>,
    today: LocalDate,
    ground: Color,
    onOpenTrip: (String) -> Unit,
    /** The big photo card of the next trip, for each one (« Ensuite »); else a small line. */
    big: Boolean = false,
) {
    if (trips.isEmpty()) return
    if (title != null) item(key = "title-$key") {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TripPathColors.Ink,
            modifier = Modifier.fillMaxWidth().background(ground).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        )
    }
    items(trips, key = { "$key-${it.trip.id}" }) { summary ->
        Box(Modifier.fillMaxWidth().background(ground).padding(horizontal = 16.dp, vertical = if (big) 8.dp else 6.dp)) {
            if (big) HeroCard(summary, ongoing = false, today, onOpenTrip) else TripRow(summary, today, onClick = { onOpenTrip(summary.trip.id) })
        }
    }
}

/** « Dans 142 nuits », « Demain », « Aujourd'hui » (récit 109: the nights before the departure). */
@Composable
private fun waitLabel(trip: Trip, today: LocalDate): String = when (val days = daysUntil(trip, today)) {
    0 -> stringResource(R.string.day_today)
    1 -> stringResource(R.string.day_tomorrow)
    else -> pluralStringResource(R.plurals.trips_in_nights, days, days)
}

/** What TalkBack reads of a trip: « La Samoure, du dimanche 11 au vendredi 16 avril 2027, dans 142 jours, avec Inès et Hugo ». */
@Composable
private fun tripDescription(summary: TripSummary, extra: String?): String {
    val trip = summary.trip
    val from = fr.familia.app.core.ui.frenchDate(trip.startDate, "EEEE d MMMM yyyy")
    val to = fr.familia.app.core.ui.frenchDate(trip.endDate, "EEEE d MMMM yyyy")
    val parts = listOfNotNull(
        trip.title,
        if (trip.startDate == trip.endDate) from else stringResource(R.string.trips_dates_spoken, from, to),
        extra,
        // VOA-109: the mark of the family of a shared trip, drawn on the card, was silent.
        summary.shownFamily?.let { stringResource(R.string.trips_family_spoken, it.name) },
        summary.participants.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.trip_with, joinNames(it)).replaceFirstChar { c -> c.lowercase() } },
    )
    return parts.joinToString(", ")
}

/**
 * The card of the next trip (E-30, E-31, E-32), as the prototype: the photo of the place fills the
 * card; over it « Voyage programmé » top left, « Dans 142 nuits » top right, and at the bottom, on a
 * dark gradient, the name, the first and last days, then the month, the days and the kilometres. The whole card opens the trip;
 * Étapes and À prévoir are only inside it.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(
    summary: TripSummary,
    ongoing: Boolean,
    today: LocalDate,
    onOpenTrip: (String) -> Unit,
) {
    val trip = summary.trip
    val wait = if (ongoing) stringResource(R.string.trips_day_of, tripDayNumber(trip, today), tripLength(trip)) else waitLabel(trip, today)
    val description = tripDescription(summary, wait.lowercase())
    val openLabel = stringResource(R.string.trips_open_action)
    val days = tripLength(trip)
    // The first and the last day, under the name (retour du 25/11 soir) : « Du 11 au 16 avril 2027 ».
    val (from, to) = tripRangeEnds(trip, weekday = false)
    val dates = if (trip.startDate == trip.endDate) stringResource(R.string.trips_hero_date_single, to) else stringResource(R.string.trips_hero_dates, from, to)
    val figures = listOfNotNull(
        HeroFigure("$days", pluralStringResource(R.plurals.trips_figure_days, days)),
        summary.distanceKm?.let { HeroFigure(java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(it), stringResource(R.string.trips_figure_km)) },
    )
    // VOA-01 (audit 18/12): the card grows with the text instead of a fixed 240 dp, so at 200 % the name
    // no longer runs over the pills: the cover fills the box, and one Column lays out pills then name.
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp)
            .clip(FamRadius.LargeShape)
            .clickable(role = Role.Button, onClick = { onOpenTrip(trip.id) })
            .clearAndSetSemantics { contentDescription = "$description. $openLabel" },
    ) {
        // The photo added by hand for the trip (récit 124 b), else the drawn landscape: no photo is looked
        // for any more (demande du 29/11 soir). The labels always show (E-30).
        // The cover of a trip of another family is in its own files (07/12).
        Box(Modifier.matchParentSize()) {
        fr.familia.app.core.family.FamilyPhotos(summary.family?.id) {
            PlaceCover(
                place = trip.title,
                point = null,
                landscape = trip.landscape,
                photos = null,
                modifier = Modifier.fillMaxSize(),
                chosen = fr.familia.app.feature.trips.detail.rememberShownCover(summary.cover),
                showCredit = false,
            )
        }
        }
        Column(Modifier.fillMaxWidth().heightIn(min = 240.dp), verticalArrangement = Arrangement.SpaceBetween) {
        // AUDIT-1 (17/12): « Voyage programmé » and « Dans N nuits » overlapped on a narrow card; they share
        // a line when they fit, else « Dans N nuits » goes under the first pill.
        FlowRow(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
        Row(
            Modifier
                .clip(FamRadius.CardShape)
                .background(Fam.TripPill)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // « Type de voyage » (demande du 29/11): on the tile, its picture takes the place of the dot,
            // the pill stays short beside « Dans 133 nuits »; the photo of the trip says its name.
            if (trip.kind == fr.familia.app.core.model.TripKind.Classic) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Fam.Surface))
            } else {
                val kindName = stringResource(fr.familia.app.feature.trips.edit.tripKindLabel(trip.kind))
                Text(
                    fr.familia.app.feature.trips.edit.tripKindEmoji(trip.kind),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { contentDescription = kindName },
                )
            }
            Text(
                stringResource(if (ongoing) R.string.trips_now_label else R.string.trip_cover_planned),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Fam.OnDark,
                maxLines = usefulTextMaxLines(),
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            wait,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = TripPathColors.Ink,
            maxLines = usefulTextMaxLines(),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clip(FamRadius.CardShape).background(Fam.Surface).padding(horizontal = 10.dp, vertical = 5.dp),
        )
        }
        Column(
            Modifier
                .fillMaxWidth()
                // VOA-102 (AUDIT-36): dark from the first line of the name, whatever its height; only the 34 dp above fade.
                .drawBehind {
                    val fade = (34.dp.toPx() / size.height).coerceAtMost(1f)
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, fade to HERO_SHADE, 1f to Fam.PhotoShade.copy(alpha = 0.7f)))
                }
                .padding(start = 16.dp, end = 16.dp, top = 34.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(trip.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Fam.OnDark, maxLines = 2, overflow = TextOverflow.Ellipsis)
            summary.shownFamily?.let { fr.familia.app.feature.families.FamilyMark(it, Modifier.clip(FamRadius.CardShape).background(Fam.Surface).padding(horizontal = 8.dp, vertical = 2.dp)) }
            // Large text (19 sp bold): over a pale photo or the sand, white keeps the 3:1 of large text.
            // VOA-01: on up to 2 lines, so « Du 11 au 16 avril 2027 » is never cut. It stays at 19 sp bold: under
            // 18,66 it is no longer large text, and white on the sand would need 4,5:1 (VoyageScreensContrastTest).
            Text(dates, style = MaterialTheme.typography.titleMedium, fontSize = FamSize.Band, fontWeight = FontWeight.Bold, color = Fam.OnDark, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.Bottom) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                figures.forEach { figure ->
                    Column {
                        Text(figure.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Fam.OnDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(figure.label.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Fam.OnDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // Ceux qui partent (demande du 07/12): the participants of the trip, informative only (the card opens it).
            HeroFaces(summary.people)
            }
        }
        }
    }
}

/**
 * Up to [MAX_HERO_FACES] rounds of 36 dp, ringed with white and overlapping a little, then « +n » in a
 * white round (demande du 07/12). Read with the card: the names are already in its description.
 */
@Composable
private fun HeroFaces(people: List<fr.familia.app.core.model.Member>) {
    if (people.isEmpty()) return
    val shown = heroFaces(people.size)
    Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
        people.take(shown.faces).forEach { member ->
            fr.familia.app.core.ui.MemberAvatar(member, size = 36.dp, modifier = Modifier.border(2.dp, Fam.OnDark, CircleShape))
        }
        if (shown.more > 0) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Fam.Surface).border(2.dp, Fam.OnDark, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("+${shown.more}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = TripPathColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Behind the first line of the name of the next trip: on a white photo, white keeps 4.5:1 on it (ShadeContrastTest). */
internal val HERO_SHADE = Fam.PhotoShade.copy(alpha = 0.55f)

/** How many faces show and how many more are counted in « +n ». */
internal data class HeroFacesCount(val faces: Int, val more: Int)

internal const val MAX_HERO_FACES = 4

internal fun heroFaces(count: Int): HeroFacesCount =
    if (count <= MAX_HERO_FACES) HeroFacesCount(count, 0) else HeroFacesCount(MAX_HERO_FACES, count - MAX_HERO_FACES)

/** A figure under the name of the next trip: « avril » over « 2027 », « 6 » over « JOURS ». */
private data class HeroFigure(val value: String, val label: String)

/** A line of « Ensuite » or « En ce moment »: the small landscape, the title, the dates, the faces and when. */
@Composable
private fun TripRow(summary: TripSummary, today: LocalDate, onClick: () -> Unit) {
    val trip = summary.trip
    val (from, to) = tripRangeEnds(trip, weekday = false)
    val dates = if (trip.startDate == trip.endDate) to else stringResource(R.string.trips_dates_short, from, to)
    val ongoing = !trip.startDate.isAfter(today)
    val pill = if (ongoing) stringResource(R.string.trips_day_of, tripDayNumber(trip, today), tripLength(trip)) else waitLabel(trip, today)
    val description = tripDescription(summary, pill.lowercase())
    Row(
        Modifier
            .fillMaxWidth()
            .clip(FamRadius.LargeShape)
            .background(Fam.Surface)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MiniLandscape(trip.landscape, Modifier.size(64.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(trip.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = TripPathColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(dates, style = MaterialTheme.typography.bodyMedium, color = TripPathColors.InkSoft)
            summary.shownFamily?.let { fr.familia.app.feature.families.FamilyMark(it) }
            Text(
                pill,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = TripPathColors.Ink,
                modifier = Modifier.clip(FamRadius.CardShape).background(TripPathColors.Sun).padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TripPathColors.InkSoft)
    }
}

/** The landscape of the trip in small (récit 81). [pale]: for a past trip, which has no cover. */
@Composable
internal fun MiniLandscape(landscape: TripLandscape, modifier: Modifier, pale: Boolean = false) {
    androidx.compose.foundation.Canvas(modifier.clip(FamRadius.CardShape).alpha(if (pale) 0.55f else 1f)) {
        drawLandscape(landscape)
    }
}

/**
 * A card of « Souvenirs »: a past trip, or a trip added by hand to the carnet (règle 38), one card
 * for all its places (retour de l'admin du 29/11).
 */
internal sealed interface SouvenirItem {
    val date: LocalDate
    val key: String

    data class Trip(val summary: TripSummary) : SouvenirItem {
        override val date: LocalDate get() = summary.trip.startDate
        override val key: String get() = "past-" + summary.trip.id
    }

    data class HandAdded(val trip: ManualTrip) : SouvenirItem {
        override val date: LocalDate get() = trip.start
        override val key: String get() = "hand-" + trip.places.first().id
    }
}

/** « Souvenirs »: the past trips, most recent first, two by row. */
@Composable
private fun Souvenirs(state: TripsUiState.Success, onOpenTrip: (String) -> Unit, handAdded: List<TravelPlace> = emptyList(), onOpenCarnet: (() -> Unit)? = null) {
    val columns = if (isLargeText()) 1 else 2
    // The trips and the hand-added trips (règle 38, one card each, its places inside) together, the most recent first.
    val cards = (state.past.map { SouvenirItem.Trip(it) } + manualGroups(handAdded).map { SouvenirItem.HandAdded(it) }).sortedByDescending { it.date }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "intro") {
            Text(
                stringResource(if (cards.isEmpty()) R.string.trips_souvenirs_empty else R.string.trips_souvenirs_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = TripPathColors.InkSoft,
            )
        }
        items(souvenirRows(cards, columns), key = { row -> row.first().key }) { row ->
            val only = row.singleOrNull()
            if (only is SouvenirItem.HandAdded) {
                // Retour du 29/11: a trip of the carnet has the same card here as in the carnet, the whole width.
                fr.familia.app.feature.trips.carnet.ManualTripCard(only.trip, people = emptyList(), onEdit = null, onLeave = null, onOpen = onOpenCarnet)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { card ->
                        if (card is SouvenirItem.Trip) SouvenirCard(card.summary, Modifier.weight(1f)) { onOpenTrip(card.summary.trip.id) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SouvenirCard(summary: TripSummary, modifier: Modifier, onClick: () -> Unit) {
    val trip = summary.trip
    val days = tripLength(trip)
    val line = stringResource(R.string.trips_dates_and_length, tripMonthLabel(trip), pluralStringResource(R.plurals.trips_days, days, days))
    val description = tripDescription(summary, null)
    Column(
        modifier
            .clip(FamRadius.LargeShape)
            .background(Fam.Surface)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        // VOA-19: the photo chosen for the trip, else its drawn landscape.
        FamilyPhotos(summary.family?.id) {
            val cover = rememberShownCover(summary.cover)
            val picture = Modifier.fillMaxWidth().aspectRatio(1.45f)
            if (cover == null) {
                MiniLandscape(trip.landscape, picture, pale = true)
            } else {
                PlaceCover(place = trip.title, point = null, landscape = trip.landscape, photos = null, modifier = picture, showCredit = false, chosen = cover)
            }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(trip.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TripPathColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = TripPathColors.InkSoft)
        }
    }
}

/**
 * The rows of « Souvenirs », in the order of [cards]: the trips of the app [columns] by row, a trip
 * added by hand to the carnet alone on its row, the whole width (retour du 29/11).
 */
internal fun souvenirRows(cards: List<SouvenirItem>, columns: Int): List<List<SouvenirItem>> {
    val rows = mutableListOf<List<SouvenirItem>>()
    var current = mutableListOf<SouvenirItem>()
    cards.forEach { card ->
        if (card is SouvenirItem.HandAdded) {
            if (current.isNotEmpty()) rows += current
            current = mutableListOf()
            rows += listOf(card)
        } else {
            current += card
            if (current.size == columns) { rows += current; current = mutableListOf() }
        }
    }
    if (current.isNotEmpty()) rows += current
    return rows
}

/** Fictional trips for previews and screenshots. */
internal fun previewTrips(): TripsUiState.Success {
    fun trip(id: String, title: String, start: LocalDate, end: LocalDate) =
        Trip(id, title, start, end, listOf("a", "b"), listOf("a", "b", "c"), "a", "Camille")
    return TripsUiState.Success(
        ongoing = emptyList(),
        upcoming = listOf(
            TripSummary(trip("2", "La Samoure", LocalDate.of(2027, 4, 11), LocalDate.of(2027, 4, 16)).copy(kind = fr.familia.app.core.model.TripKind.Cruise), listOf("Camille", "Inès", "Noé"), isParticipant = true),
            TripSummary(trip("4", "Annecy", LocalDate.of(2027, 7, 3), LocalDate.of(2027, 7, 10)), listOf("Inès", "Noé")),
        ),
        past = listOf(TripSummary(trip("3", "Ski à Morzine", LocalDate.of(2026, 2, 13), LocalDate.of(2026, 2, 20)), listOf("Inès"))),
        today = LocalDate.of(2026, 11, 20),
    )
}

@FamiliaPreviews
@Composable
private fun TripsScreenPreview() {
    FamiliaTheme { Surface { TripsScreen(previewTrips(), {}, {}, {}, {}) } }
}

/** Pure rule (AUDIT-16): the globe with its sheet, or the list on the whole screen; never waits for the trips to load. */
internal fun tripsGlobeOn(token: String, allowed: Boolean, failed: Boolean, saving: Boolean): Boolean =
    token.isNotBlank() && allowed && !failed && !saving
