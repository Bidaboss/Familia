package fr.familia.app.feature.trips.detail

import fr.familia.app.core.ui.isLargeText
import androidx.compose.foundation.background
import fr.familia.app.core.ui.elidedStringResource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoLibrary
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.R
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.place.PlacePhoto
import fr.familia.app.feature.trips.PlaceCover
import fr.familia.app.feature.trips.list.tripLength
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

/** One image of the cover: a place and its point, when the step has one; [fromStep] false for the title of a trip without a destination. */
data class CoverPlace(val name: String, val point: GeoPoint?, val fromStep: Boolean = true)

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
        CoverPlace(placeName(step), point)
    }.filter { it.name.isNotEmpty() }.distinctBy { it.name.lowercase() }
    return places.ifEmpty { listOf(CoverPlace(trip.title, null, fromStep = false)) }.take(MAX_COVER_PLACES)
}

/**
 * The photo sent for the cover ready to show: its path of Storage becomes its link. Null while the
 * link comes, or when there is no photo.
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

/** A transport written « Paris → Bordeaux »: its point is not the one of its arrival. */
private fun isRoute(step: TripStep): Boolean = step.type != StepType.Lodging && step.type != StepType.Activity && '→' in step.place

const val MAX_COVER_PLACES = 5

/**
 * The big photo card of a trip (règle 10, fiche F1 §5.1): the photo added by hand for the trip
 * (récit 124 b), else its drawn landscape; no photo is looked for any more (demande du 29/11 soir).
 * Over it: « ● Voyage programmé » (« En cours », « Terminé »), its first destination, the name of
 * the trip, its month, its days and its kilometres.
 */
@Composable
fun TripCoverCard(
    trip: Trip,
    steps: List<TripStep>,
    modifier: Modifier = Modifier,
    today: java.time.LocalDate = java.time.LocalDate.now(),
    /** The photo added by hand, ready to show ([rememberShownCover]); null: the drawn landscape. */
    cover: PlacePhoto? = null,
    /** True while the photo is sent or removed: the button waits. */
    choosing: Boolean = false,
    /**
     * Récit 124 b: a photo of their own for the cover, for the creator, the admin principal and a
     * chef de famille of the trip (a URI of the gallery, or null to remove it); null for the others.
     */
    onOwnPhoto: ((String?) -> Unit)? = null,
) {
    val place = coverPlaces(trip, steps).first()
    val departure = coverDeparture(steps)
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val phase = when {
        today.isBefore(trip.startDate) -> R.string.trip_cover_planned
        today.isAfter(trip.endDate) -> R.string.trip_cover_over
        else -> R.string.trip_cover_ongoing
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Page d'un voyage v1 A (01/12): the photo carries only the kind, the photo button, the name and where it leaves from.
    Box(Modifier.fillMaxWidth().height(210.dp).clip(FamRadius.LargeShape)) {
        // No search: the photo added by hand, else the landscape (photos = null).
        PlaceCover(trip.title, null, trip.landscape, null, Modifier.fillMaxSize(), showCredit = false, chosen = cover)
        // « ● Voyage programmé »: dark blue at 85 %, 24 dp high (F1).
        Row(
            Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 14.dp).heightIn(min = 24.dp)
                .clip(FamRadius.SmallShape).background(CoverBlue.copy(alpha = 0.85f)).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // « Type de voyage » (demande du 29/11): its picture in place of the dot, its name after the phase.
            if (trip.kind == fr.familia.app.core.model.TripKind.Classic) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White))
            } else {
                Text(fr.familia.app.feature.trips.edit.tripKindEmoji(trip.kind), fontSize = FamSize.Note, modifier = Modifier.clearAndSetSemantics {})
            }
            Text(tripPill(stringResource(phase), trip.kind), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                .padding(start = 16.dp, end = 16.dp, top = 34.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // 2 lines, a little smaller in large text: « Croisière en Norvège » was cut at 130 % (AUDIT-25, VOA-20).
            Text(
                trip.title,
                fontFamily = titleFontFamily,
                fontSize = if (isLargeText()) FamSize.Hero else FamSize.Display,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Where it leaves from, else its first destination, under the name; never « Venise » under « Venise ».
            val under = departure?.let { elidedStringResource(R.string.trip_cover_departure, it) }
                ?: place.name.takeIf { place.fromStep && !it.equals(trip.title.trim(), ignoreCase = true) }
            if (under != null) {
                Text(under, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // « Photo du voyage » (récit 124 b): only for those who may add one; a cream round of 44 dp, 56 dp to touch.
        if (onOwnPhoto != null) {
            IconButton(
                onClick = { sheetOpen = true },
                enabled = !choosing,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(56.dp),
            ) {
                Icon(
                    Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.trip_cover_sheet_title),
                    tint = CoverBlue.copy(alpha = if (choosing) 0.5f else 1f),
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(CoverCream.copy(alpha = 0.95f)).padding(11.dp),
                )
            }
        }
    }
    TripFiguresBar(trip, steps)
    }
    if (sheetOpen && onOwnPhoto != null) {
        CoverPhotoSheet(
            onPicked = { uri -> onOwnPhoto(uri) },
            onRemove = if (cover != null) ({ onOwnPhoto(null) }) else null,
            onDismiss = { sheetOpen = false },
        )
    }
}

/** « Photo du voyage » (récit 124 b): « Choisir dans la galerie », and « Retirer la photo envoyée » when there is one. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CoverPhotoSheet(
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
private val CoverBlue = Fam.Ink
private val CoverCream = Fam.Cream

/** « août » over « 2027 », « 8 » over « JOURS » (F1: 19 sp heavy, then 12 sp capitals). */
/**
 * « 14 jours · 4 421 km » (page d'un voyage v1 A, AUDIT-19): the figures of the trip in a white bar
 * of their own under the photo, never over it. The kilometres only once two steps are on the map.
 */
@Composable
fun TripFiguresBar(trip: Trip, steps: List<TripStep>, modifier: Modifier = Modifier) {
    val days = tripLength(trip)
    val km = tripFigures(trip, steps, 0)?.distanceKm
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(FamRadius.LargeShape).background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // AUDIT-19: no month here, the dates are written once, « 11 → 16 avril 2027 » with its pencil.
        BarFigure("$days", pluralStringResource(R.plurals.trip_cover_figure_days, days), Modifier.weight(1f))
        if (km != null) {
            BarFigure(java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(km), stringResource(R.string.trip_cover_figure_km), Modifier.weight(1f))
        }
    }
}

@Composable
private fun BarFigure(value: String, label: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = FamSize.Title, fontWeight = FontWeight.Black, color = CoverBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label.uppercase(), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Fam.InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis, letterSpacing = 0.8.sp)
    }
}

/**
 * Where the trip leaves from (page d'un voyage v1 A, « Départ de … »): the start of its first
 * transport written « Paris → Bordeaux », when the trip begins with one; null otherwise.
 */
fun coverDeparture(steps: List<TripStep>): String? {
    val first = steps.minWithOrNull(compareBy<TripStep>({ it.departDate }, { it.departTime }, { if (it.type == StepType.Lodging) 1 else 0 })) ?: return null
    if (!isRoute(first)) return null
    return first.place.substringBefore('→').trim().takeIf { it.isNotEmpty() }
}

/** « Voyage programmé · Croisière » (demande de l'admin du 29/11): the kind follows the phase, a classic trip says only the phase. */
@Composable
fun tripPill(phase: String, kind: fr.familia.app.core.model.TripKind): String =
    if (kind == fr.familia.app.core.model.TripKind.Classic) phase
    else stringResource(R.string.trip_pill_with_kind, phase, stringResource(fr.familia.app.feature.trips.edit.tripKindLabel(kind)))
