package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import fr.familia.app.core.theme.Fredoka
import fr.familia.app.R
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.place.NamedPlace
import fr.familia.app.core.place.PlacePhoto
import fr.familia.app.core.place.foldedName
import fr.familia.app.core.place.PlacePhotos
import fr.familia.app.core.power.rememberBatterySaving
import fr.familia.app.feature.trips.PlaceCover
import fr.familia.app.feature.trips.list.animationsOff
import fr.familia.app.feature.trips.list.talkBackOn
import fr.familia.app.feature.trips.list.tripLength
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.trips.map.GeoPoint
import kotlinx.coroutines.delay

/** One image of the cover: a place and its point, when the step has one; [fromStep] false for the title of a trip without a destination. */
data class CoverPlace(val name: String, val point: GeoPoint?, val fromStep: Boolean = true, val stepId: String? = null)

/**
 * The places of the cover (règle 10): the destinations only, in the order of the trip, never a transport
 * nor its departure (retour du 25/11 soir), at most [MAX_COVER_PLACES], each once. A trip without a
 * destination (made before the stays, often only flights, drives and activities) shows where its
 * transports arrive and its activities, never a departure. Without any of them, the title of the trip
 * and the drawn landscape.
 */
fun coverPlaces(trip: Trip, steps: List<TripStep>): List<CoverPlace> {
    val stays = tripTimeline(trip, steps).destinations.map { it.step }
    val shown = stays.ifEmpty { steps.sortedWith(compareBy<TripStep>({ it.departDate }, { it.departTime })) }
    val places = shown.map { step ->
        // The point of a transport is the one of the whole route: only its arrival name is asked.
        val point = step.takeIf { it.hasPosition && !isRoute(it) }?.let { GeoPoint(it.lat!!, it.lng!!) }
        CoverPlace(placeName(step), point, stepId = step.id)
    }.filter { it.name.isNotEmpty() }.distinctBy { it.name.lowercase() }
    return places.ifEmpty { listOf(CoverPlace(trip.title, null, fromStep = false)) }.take(MAX_COVER_PLACES)
}

/** The key of the photo of the name of the trip among the photos chosen with « Autre photo » (récit 124). */
const val TRIP_COVER_KEY = "_trip"

/** The key of the photo of their own sent for the cover (récit 124 b); its address is a path of Storage. */
const val OWN_COVER_KEY = "_own"

/**
 * A photo of the covers ready to show: the photo of their own (a path of Storage, récit 124 b)
 * becomes its link, the others stay as they are. Null while the link of a photo of their own comes.
 */
@Composable
fun rememberShownCover(photo: PlacePhoto?): PlacePhoto? {
    val storage = fr.familia.app.core.photo.LocalPhotoStorage.current
    val path = photo?.url?.takeUnless { it.startsWith("https://") }
    var link by androidx.compose.runtime.remember(path, storage) { mutableStateOf(path?.let { storage?.knownUrl(it) }) }
    LaunchedEffect(path, storage) {
        if (path == null || storage == null || link != null) return@LaunchedEffect
        link = try {
            storage.downloadUrl(path)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    return if (path == null) photo else link?.let { PlacePhoto(it, photo.credit) }
}

/** The covers with the photo of their own ready to show ([rememberShownCover]). */
@Composable
fun rememberShownCovers(covers: Map<String, PlacePhoto>): Map<String, PlacePhoto> {
    val own = rememberShownCover(covers[OWN_COVER_KEY])
    return if (OWN_COVER_KEY !in covers) covers else (covers - OWN_COVER_KEY) + listOfNotNull(own?.let { OWN_COVER_KEY to it })
}

/** The place named by the title of the trip, looked for once (récit 124); null while looking or when the name is no sure place. */
@Composable
fun rememberTripNamePlace(title: String, photos: PlacePhotos?): NamedPlace? {
    var found by androidx.compose.runtime.remember(title, photos) { mutableStateOf<NamedPlace?>(null) }
    LaunchedEffect(title, photos) { found = photos?.ofTripName(title) }
    return found
}

/**
 * The places of the cover with the name of the trip first (récit 124): the place it names
 * (« Les Cyclades »), else, when a photo was chosen by hand for the name and the name changed since,
 * that photo under the title; then the destinations, each once. Without either, [coverPlaces]. A
 * photo of their own ([own], récit 124 b) comes first instead of the photo of the name.
 */
fun coverPlacesWithName(trip: Trip, steps: List<TripStep>, named: NamedPlace?, chosenForName: Boolean, own: Boolean = false): List<CoverPlace> {
    val places = coverPlaces(trip, steps)
    val first = when {
        // Récit 124 b: the photo of their own takes the place of the photo of the name.
        own -> CoverPlace(trip.title, null, fromStep = false, stepId = OWN_COVER_KEY)
        named != null -> CoverPlace(named.title, GeoPoint(named.lat, named.lng), stepId = TRIP_COVER_KEY)
        chosenForName -> CoverPlace(trip.title, null, fromStep = false, stepId = TRIP_COVER_KEY)
        else -> return places
    }
    return (listOf(first) + places.filter { it.fromStep }).distinctBy { foldedName(it.name) }.take(MAX_COVER_PLACES)
}

/** A transport written « Paris → Bordeaux »: its point is not the one of its arrival. */
private fun isRoute(step: TripStep): Boolean = step.type != StepType.Lodging && step.type != StepType.Activity && '→' in step.place

const val MAX_COVER_PLACES = 5

/** The time an image stays before the next one. */
private const val SLIDE_MILLIS = 4_000L

/**
 * The big photo card of a trip (règle 10, fiche F1 §5.1): the photo of the main place, or several that
 * go by every 4 s (stopped with « Pause », when the phone asks for no animation, or with TalkBack so the
 * page does not change under the reading). Over it: « ● Voyage programmé » (« En cours », « Terminé »),
 * the name of the place shown, the name of the trip, its month, its days and its kilometres.
 */
@Composable
fun TripCoverCarousel(
    trip: Trip,
    steps: List<TripStep>,
    photos: PlacePhotos?,
    modifier: Modifier = Modifier,
    today: java.time.LocalDate = java.time.LocalDate.now(),
    /** The photos chosen with « Autre photo », by step id, the same for the whole family. */
    covers: Map<String, PlacePhoto> = emptyMap(),
    /** « Autre photo » on the place shown; null for those who do not take part in the trip. */
    onOtherPhoto: ((CoverPlace) -> Unit)? = null,
    /** True while the other photo is looked for: the button waits. */
    choosing: Boolean = false,
    /**
     * Récit 124 b: a photo of their own for the cover, for the creator, the admin principal and a
     * chef de famille of the trip (a URI of the gallery, or null to remove it); null for the others.
     */
    onOwnPhoto: ((String?) -> Unit)? = null,
) {
    // Récit 124: the place of the name of the trip first, then its destinations.
    val places = coverPlacesWithName(trip, steps, rememberTripNamePlace(trip.title, photos), TRIP_COVER_KEY in covers, OWN_COVER_KEY in covers)
    var sheetFor by androidx.compose.runtime.remember { mutableStateOf<CoverPlace?>(null) }
    val pager = rememberPagerState { places.size }
    val context = LocalContext.current
    var paused by rememberSaveable { mutableStateOf(animationsOff(context) || talkBackOn(context)) }
    // Règle 46: the carousel stops turning by itself while the battery is saved.
    val saving = rememberBatterySaving()
    LaunchedEffect(paused, saving, places.size) {
        if (paused || saving || places.size < 2) return@LaunchedEffect
        while (true) {
            delay(SLIDE_MILLIS)
            pager.animateScrollToPage((pager.currentPage + 1) % places.size)
        }
    }
    val figures = tripFigures(trip, steps, 0)
    val days = tripLength(trip)
    val phase = when {
        today.isBefore(trip.startDate) -> R.string.trip_cover_planned
        today.isAfter(trip.endDate) -> R.string.trip_cover_over
        else -> R.string.trip_cover_ongoing
    }
    Box(modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp))) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val place = places[page]
            Box(
                Modifier.fillMaxSize().semantics {
                    contentDescription = context.getString(R.string.trip_cover_slide, page + 1, places.size, place.name)
                },
            ) {
                PlaceCover(
                    // Without a step, the name is the free title of the trip: it never goes to Wikipedia (B1 of #586).
                    place.name.takeIf { place.fromStep }, place.point, trip.landscape, photos, Modifier.fillMaxSize(),
                    // Retour du 25/11 soir : the credits are at the bottom of the trip (TripPhotoCredits), not on the photo.
                    showCredit = false,
                    chosen = place.stepId?.let { covers[it] },
                )
            }
        }
        // « ● Voyage programmé »: dark blue at 85 %, 24 dp high (F1).
        Row(
            Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 14.dp).height(24.dp)
                .clip(RoundedCornerShape(12.dp)).background(CoverBlue.copy(alpha = 0.85f)).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White))
            Text(stringResource(phase), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                .padding(start = 16.dp, end = 16.dp, top = 34.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // The place of the photo shown, above the name of the trip.
            Text(
                places.getOrNull(pager.currentPage)?.name.orEmpty(),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset(x = (-8).dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Text(trip.title, fontFamily = Fredoka, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.Bottom) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    CoverFigure(frenchDate(trip.startDate, "MMMM"), trip.startDate.year.toString())
                    CoverFigure("$days", pluralStringResource(R.plurals.trip_cover_figure_days, days))
                    figures?.distanceKm?.let { km ->
                        CoverFigure(java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(km), stringResource(R.string.trip_cover_figure_km))
                    }
                }
                if (places.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                        repeat(places.size) { i ->
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (i == pager.currentPage) Color.White else Color.White.copy(alpha = 0.5f)))
                        }
                    }
                }
            }
        }
        val shown = places.getOrNull(pager.currentPage)
        // The first photo is the one of the trip: those who may send their own choose there (récit 124 b).
        val canOther = onOtherPhoto != null && shown?.stepId != null && shown.stepId != OWN_COVER_KEY && shown.point != null
        val withOwn = onOwnPhoto != null && shown != null && pager.currentPage == 0
        Row(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
            // « Autre photo » (demande de l'admin du 25/11 soir): the next photo around the destination shown, for everyone.
            if (shown != null && (canOther || withOwn)) {
                IconButton(
                    onClick = {
                        // The carousel stops on the place whose photo changes.
                        paused = true
                        if (withOwn) sheetFor = shown else onOtherPhoto?.invoke(shown)
                    },
                    enabled = !choosing,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.trip_cover_other_photo, shown.name),
                        tint = Color.White.copy(alpha = if (choosing) 0.5f else 1f),
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(CoverBlue.copy(alpha = 0.7f)).padding(12.dp),
                    )
                }
            }
            if (places.size > 1) {
                IconButton(
                    onClick = { paused = !paused },
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = stringResource(if (paused) R.string.trip_cover_play else R.string.trip_cover_pause),
                        tint = Color.White,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(CoverBlue.copy(alpha = 0.7f)).padding(12.dp),
                    )
                }
            }
        }
    }
    val sheet = sheetFor
    if (sheet != null && onOwnPhoto != null) {
        CoverPhotoSheet(
            place = sheet,
            onOther = onOtherPhoto?.takeIf { sheet.stepId != null && sheet.stepId != OWN_COVER_KEY && sheet.point != null }?.let { other -> { other(sheet) } },
            onPicked = { uri -> onOwnPhoto(uri) },
            onRemove = if (OWN_COVER_KEY in covers) ({ onOwnPhoto(null) }) else null,
            onDismiss = { sheetFor = null },
        )
    }
}

/**
 * « Photo du voyage » (récit 124 b): « Autre photo » when the place has others around it,
 * « Choisir dans la galerie », and « Retirer la photo envoyée » when there is one.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CoverPhotoSheet(
    place: CoverPlace,
    onOther: (() -> Unit)?,
    onPicked: (String) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val gallery = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { fr.familia.app.core.photo.keepPhotoAccess(context, listOf(it)) }
        uri?.let { onPicked(it.toString()) }
        onDismiss()
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.trip_cover_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            )
            if (onOther != null) {
                CoverSheetRow(Icons.Filled.Refresh, stringResource(R.string.trip_cover_sheet_other)) {
                    onDismiss()
                    onOther()
                }
            }
            CoverSheetRow(Icons.Outlined.PhotoLibrary, stringResource(R.string.trip_cover_sheet_gallery)) {
                gallery.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            if (onRemove != null) {
                CoverSheetRow(Icons.Outlined.Delete, stringResource(R.string.trip_cover_sheet_remove)) {
                    onDismiss()
                    onRemove()
                }
            }
        }
    }
}

@Composable
private fun CoverSheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null)
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** The dark blue of the labels over the photo (F1: rgb(23,51,63)). */
private val CoverBlue = Color(0xFF17333F)

/** « août » over « 2027 », « 8 » over « JOURS » (F1: 19 sp heavy, then 12 sp capitals). */
@Composable
private fun CoverFigure(value: String, label: String) {
    Column {
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1)
        Text(label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
    }
}

/**
 * « Crédits des photos » at the bottom of a trip (retour du 25/11 soir): folded by default, it lists
 * the author and licence of each photo of the cover, as the licences of Wikimedia Commons ask. The
 * photos are the ones already looked for by the cover (kept in memory by [PlacePhotos]). Nothing
 * shows while no photo was found.
 */
@Composable
fun TripPhotoCredits(trip: Trip, steps: List<TripStep>, photos: PlacePhotos?, modifier: Modifier = Modifier, covers: Map<String, PlacePhoto> = emptyMap()) {
    if (photos == null) return
    val places = coverPlacesWithName(trip, steps, rememberTripNamePlace(trip.title, photos), TRIP_COVER_KEY in covers, OWN_COVER_KEY in covers)
    var credits by androidx.compose.runtime.remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    LaunchedEffect(places, photos, covers) {
        val found = mutableListOf<Pair<String, String>>()
        // The free title of a trip without a destination never goes to Wikipedia, as on the cover.
        for (place in places.filter { it.fromStep || it.stepId?.let(covers::containsKey) == true }) {
            // « Autre photo »: the photo chosen for the family, else the one found.
            val photo = place.stepId?.let { covers[it] } ?: photos.of(place.name, place.point?.lat, place.point?.lng)
            if (photo != null && found.none { it.second == photo.credit }) found += place.name to photo.credit
        }
        credits = found
    }
    if (credits.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.trip_photo_credits)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClickLabel = stringResource(if (open) R.string.trip_photo_credits_hide else R.string.trip_photo_credits_show)) { open = !open }
                .semantics { stateDescription = if (open) "ouvert" else "replié" }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TripSheetColors.Ink, modifier = Modifier.weight(1f))
            Icon(
                if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = TripSheetColors.Ink,
            )
        }
        if (open) {
            credits.forEach { (place, credit) ->
                Text(
                    stringResource(R.string.trip_photo_credit_line, place, credit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TripSheetColors.Ink,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}
