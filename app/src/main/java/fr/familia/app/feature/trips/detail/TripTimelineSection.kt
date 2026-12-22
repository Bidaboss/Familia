package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.TripVoiceNote
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.place.PlacePhoto
import fr.familia.app.core.place.PlacePhotos
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.KeptWords
import fr.familia.app.core.ui.WordsBeside
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.usefulTextMaxLines
import fr.familia.app.feature.trips.PlaceCover
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.feature.trips.place.placeKindIcon
import fr.familia.app.feature.trips.step.StepAddKind
import fr.familia.app.feature.trips.stepTypeIcon
import fr.familia.app.feature.trips.stepTypeLabel
import fr.familia.app.feature.trips.voice.voiceDuration
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

/** What « Le trajet » does: open a step, change the nights of a stay, take back a change. */
class TimelineActions(
    val onOpen: (stepId: String) -> Unit = {},
    /** Null for who does not go: they see the nights, without − and +. */
    val onNights: ((stayId: String, delta: Int) -> NightsChange)? = null,
    val onUndo: (List<TripStep>) -> Unit = {},
    /** The places programmed under each destination, by its step id (règle 18), from [placesByStep]. */
    val places: Map<String, List<TripPlace>> = emptyMap(),
    val onOpenPlace: (placeId: String) -> Unit = {},
    /** Null for who does not go: they see the programme, without « + ». [day]: the day of the stay it is added to (récit 122), null for none. */
    val onAddPlace: ((stepId: String, kind: TripPlaceKind, day: LocalDate?) -> Unit)? = null,
    /** « Choisir le jour » of a place (récit 122): the day of the stay, null for « À caser ». Null for who does not go. */
    val onPlaceDay: ((place: TripPlace, day: LocalDate?) -> Unit)? = null,
    /** Null for who does not go: no « + » between the elements (DESIGN-99 A). A destination or a transport from [day]. */
    val onInsertStep: ((kind: StepAddKind, day: LocalDate) -> Unit)? = null,
    /** « Enrichir avec une IA » in the menu of a « + »; null when it is not offered. */
    val onEnrich: (() -> Unit)? = null,
    /** The photos of each destination (récit 104, règle 31), from [stepPhotos]; and the album opened on one of them. */
    val photos: Map<String, List<AlbumPhoto>> = emptyMap(),
    val onOpenPhoto: (photoId: String) -> Unit = {},
    /** The photos that fall in no destination, « Sans étape », and the album they are in. */
    val withoutStep: Int = 0,
    val onSeePhotos: () -> Unit = {},
    /** Null for who adds no photo; else the photos chosen go under the destination [stepId] (récit 104, partie 2). */
    val onAddPhoto: ((stepId: String) -> Unit)? = null,
    /** The voice notes of each destination (récit 104, partie 3b), oldest first; the one playing. */
    val voiceNotes: Map<String, List<TripVoiceNote>> = emptyMap(),
    val playingVoiceId: String? = null,
    val onPlayVoice: (TripVoiceNote) -> Unit = {},
    /** Null for a note this member may not remove. */
    val canDeleteVoice: (TripVoiceNote) -> Boolean = { false },
    val onDeleteVoice: (TripVoiceNote) -> Unit = {},
    /** The photos of the places (Wikimedia), for the picture of each destination card (F2 §1). */
    val placePhotos: PlacePhotos? = null,
    /** A cruise (récit 125): the nights are « À bord » (of the ship, when named) unless an accommodation is added. Null otherwise. */
    val aboard: String? = null,
    /** Récit 138: a cruise offers « Excursion » under each day and in the « ＋ ». Excursions already added show on any trip. */
    val cruise: Boolean = false,
    /** The ISO code of the money of the trip (règle 42), for the price of an excursion; null is the euro. */
    val currency: String? = null,
    /** Récit 140: the photo chosen for each destination, by its step id, before the one found automatically. */
    val stepCovers: Map<String, PlacePhoto> = emptyMap(),
    /** Récit 140: « Changer la photo » of a destination, for who may change the trip; null otherwise. */
    val onStepCover: ((stepId: String, choice: StepCoverChoice) -> Unit)? = null,
    /** True while a photo of a step is being sent. */
    val choosingStepCover: Boolean = false,
    /** Récit 140: the photos already added to the trip, to choose the one of a step from. */
    val tripPhotos: List<AlbumPhoto> = emptyList(),
    /** Accès au mot de l'étape A (03/12): the word of each destination, by its step id, and its page; null hides the line. */
    val words: Map<String, fr.familia.app.core.model.TripWord> = emptyMap(),
    val onOpenWord: ((stepId: String) -> Unit)? = null,
    /** Today, for « Écrire un mot »: a word is not written before its step starts (récit 88). */
    val today: LocalDate? = null,
)

/**
 * Where a « + » of « Le trajet » adds (DESIGN-99 A): after « Le voyage commence » (index 0) and
 * after each element. [day]: the day the new element starts; [destinationId]: the destination
 * its accommodation, restaurant or spot goes under (the one before, else the next, else none).
 */
data class InsertSpot(val day: LocalDate, val destinationId: String?, val after: TripStep?, val destinationName: String? = null)

internal fun insertSpots(trip: Trip, rows: List<TimelineRow>): List<InsertSpot> {
    val firstDestination = rows.firstOrNull { it is TimelineRow.Destination }?.step?.id
    var lastDestination: String? = null
    val spots = mutableListOf(InsertSpot(trip.startDate, firstDestination, null))
    rows.forEach { row ->
        val day = when (row) {
            is TimelineRow.Destination -> row.end
            is TimelineRow.Move -> row.step.arriveDate ?: row.step.departDate
        }.coerceIn(trip.startDate, trip.endDate)
        if (row is TimelineRow.Destination) lastDestination = row.step.id
        val next = rows.dropWhile { it !== row }.drop(1).firstOrNull { it is TimelineRow.Destination }?.step?.id
        spots += InsertSpot(day, lastDestination ?: next, row.step)
    }
    val names = rows.filterIsInstance<TimelineRow.Destination>().associate { it.step.id to placeName(it.step) }
    return spots.map { it.copy(destinationName = it.destinationId?.let(names::get)) }
}

/** The places of each destination, the accommodation first, then the restaurants and the spots, each by time then name. */
internal fun placesByStep(places: List<TripPlace>): Map<String, List<TripPlace>> =
    places.groupBy { it.stepId }.mapValues { (_, list) ->
        list.sortedWith(compareBy<TripPlace>({ it.kind.ordinal }, { it.arriveTime ?: LocalTime.MAX }, { it.name.lowercase() }))
    }

/** « Annuler » after a change of nights: time enough to read the band, then to touch it (VOA-11). */
private const val UNDO_MILLIS = 10_000L

/** A change of nights that may be taken back: the stay touched, its name, the steps as they were. */
private class NightsUndo(val stayId: String, val name: String, val before: List<TripStep>)

/** « 🚗 320 km » between two stops of a road trip (récit 125), on the thread. */
@Composable
private fun RoadLeg(km: Int) {
    Text(
        stringResource(R.string.timeline_road_leg, km),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = Ink,
        modifier = Modifier.padding(start = ROUND_SIZE + 12.dp).heightIn(min = 24.dp),
    )
}

/**
 * « Le trajet » (règles 7, 16, 18, DESIGN-68 A): « Le voyage commence », the destinations numbered
 * 1 to n with their dates and their nights (− and + for those who go), the transports between
 * with their distance, « Le voyage se termine ». After a change of nights, « Annuler » for 10 s,
 * under the destination touched.
 */
@Composable
fun TripTimelineSection(trip: Trip, steps: List<TripStep>, actions: TimelineActions, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    val line = remember(trip, steps) { tripTimeline(trip, steps) }
    // Plusieurs destinations (page d'un voyage v1): the ones the person opened or closed, kept while in the trip.
    val opened = remember(line, today) { openedByDefault(line.destinations, today) }
    var flipped by rememberSaveable(trip.id) { mutableStateOf(emptyList<String>()) }
    var undo by remember { mutableStateOf<NightsUndo?>(null) }
    var blocked by remember { mutableStateOf<Pair<String, NightsBlock>?>(null) }
    LaunchedEffect(undo) {
        if (undo != null) {
            delay(UNDO_MILLIS)
            undo = null
        }
    }
    // Fiche F2 §1: no card and no title on screen, the blocks hang on a thin grey-blue line through the rounds.
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val x = ROUND_SIZE.toPx() / 2
                drawLine(Thread, Offset(x, ROUND_SIZE.toPx() / 2), Offset(x, size.height - ROUND_SIZE.toPx() / 2), strokeWidth = 2.dp.toPx())
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val title = stringResource(R.string.timeline_title)
        EndRow(
            text = stringResource(R.string.timeline_start),
            day = trip.startDate,
            icon = Icons.Outlined.Home,
            round = Deep,
            // « Le trajet » stays a heading for TalkBack (F2 point 4), on the first block.
            headingText = title,
            trailing = { PlannedPill(line.planned, line.total) },
        )
        if (line.rows.isEmpty()) {
            Text(
                stringResource(R.string.timeline_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = Ink,
                modifier = Modifier.fillMaxWidth().clip(FamRadius.CardShape).background(Color.White).padding(12.dp),
            )
        }
        val spots = remember(trip, line) { insertSpots(trip, line.rows) }
        val hasDestination = line.destinations.isNotEmpty()
        // VOA-108: the free nights at their place in the trip, with their days, not all at its head.
        val gaps = remember(trip, line) { if (hasDestination) nightGaps(trip, line.rows).associateBy { it.afterIndex } else emptyMap() }
        gaps[-1]?.let { NightGapRow(it, actions) }
        // E-57: one row of 56 dp per « + »; retour du 25/11 soir: a transport has its « + » on the row above it, not beside it.
        if (line.rows.firstOrNull() !is TimelineRow.Move) spots.firstOrNull()?.let { InsertPoint(it, actions, hasDestination) }
        val legs = remember(trip, line) { roadTripLegs(trip, line.rows) }
        line.rows.forEachIndexed { index, row ->
            legs[index]?.let { km -> RoadLeg(km) }
            when (row) {
                is TimelineRow.Destination -> {
                    val plus = changeNights(trip, steps, row.step, 1)
                    val id = row.step.id
                    DestinationRow(
                    trip = trip,
                    row = row,
                    expanded = (id in opened) != (id in flipped),
                    onToggle = { flipped = if (id in flipped) flipped - id else flipped + id },
                    plusBlocked = plus is NightsChange.Blocked,
                    actions = actions,
                    // The phrase only where it is true: the last destination, already at the return (retour du 29/11).
                    blocked = blocked?.takeIf { it.first == row.step.id }?.second
                        ?: (plus as? NightsChange.Blocked)?.why?.takeIf { it == NightsBlock.AtReturn },
                    onChange = { delta ->
                        val onNights = actions.onNights ?: return@DestinationRow
                        when (val change = onNights(row.step.id, delta)) {
                            is NightsChange.Steps -> { undo = NightsUndo(row.step.id, placeName(row.step), change.changed); blocked = null }
                            is NightsChange.Blocked -> blocked = row.step.id to change.why
                        }
                    },
                    )
                    undo?.takeIf { it.stayId == id }?.let { change ->
                        NightsUndoBand(change.name) { actions.onUndo(change.before); undo = null }
                    }
                }
                is TimelineRow.Move -> PlusAndMove(spots.getOrNull(index), row, actions, hasDestination)
            }
            gaps[index]?.let { NightGapRow(it, actions) }
            if (insertAfter(line.rows, index)) spots.getOrNull(index + 1)?.let { InsertPoint(it, actions, hasDestination) }
        }
        if (actions.withoutStep > 0) {
            val label = pluralStringResource(R.plurals.timeline_photos_without_step, actions.withoutStep, actions.withoutStep)
            FamTextButton("$label ›", onClick = actions.onSeePhotos, modifier = Modifier.padding(start = ROUND_SIZE))
        }
        EndRow(text = stringResource(R.string.timeline_end), day = trip.endDate, icon = Icons.Outlined.Flag, round = EndRound, trailing = {})
    }
}

/** « Nuits de Bergen changées · Annuler », under the destination touched, where the eyes are (VOA-11). */
@Composable
private fun NightsUndoBand(name: String, onUndo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(FamRadius.SmallShape).background(Deep).padding(start = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(elidedStringResource(R.string.timeline_changed, name), color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        // On the dark band: neither the words of a link nor their edge would show there.
        TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(R.string.timeline_undo), color = TripSheetColors.Highlight, fontWeight = FontWeight.Bold)
        }
    }
}

/** « Du 9 au 16 août : aucune destination », and « Ajouter une destination » from that day for who goes. */
@Composable
private fun NightGapRow(gap: NightGap, actions: TimelineActions) {
    val sameMonth = gap.from.year == gap.to.year && gap.from.month == gap.to.month
    val from = frenchDate(gap.from, if (sameMonth) "d" else "d MMMM")
    Column(
        Modifier.padding(start = ROUND_SIZE + 8.dp).fillMaxWidth().clip(FamRadius.SmallShape).background(TripSheetColors.Warning).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(stringResource(R.string.timeline_gap, from, frenchDate(gap.to, "d MMMM")), style = MaterialTheme.typography.bodyMedium, color = TripSheetColors.OnWarning)
        actions.onInsertStep?.let { insert ->
            FamTextButton(
                stringResource(R.string.timeline_add_destination),
                onClick = { insert(StepAddKind.Destination, gap.from) },
                icon = Icons.Outlined.Add,
            )
        }
    }
}

/** « Bordeaux » out of « Bordeaux, Gironde, France ». */
internal fun placeName(step: TripStep): String = step.place.substringAfterLast('→').substringBefore(',').trim().ifEmpty { step.place }

private fun shortDay(day: LocalDate): String = frenchDate(day, "EEE d MMM")

/**
 * The menu of a « + » of the timeline (F2 §2, page d'un voyage v1 B): the same six actions in three
 * groups, « Sur le trajet » (destination, transport), « Dans {destination} » (accommodation, spot,
 * restaurant) and the AI, each icon in a round of its colour. Where it adds, and who may add.
 */
@Composable
fun TimelineAddMenu(expanded: Boolean, onDismiss: () -> Unit, spot: InsertSpot, actions: TimelineActions, hasDestination: Boolean) {
    val insert = actions.onInsertStep ?: return
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = FamRadius.LargeShape,
        containerColor = Color.White,
    ) {
        MenuGroupTitle(stringResource(R.string.timeline_add_group_route))
        InsertItem(stringResource(R.string.timeline_add_destination), Icons.Outlined.Add, MenuBlue) { onDismiss(); insert(StepAddKind.Destination, spot.day) }
        InsertItem(stringResource(R.string.timeline_add_transport), Icons.Outlined.DirectionsCar, MenuBlue) { onDismiss(); insert(StepAddKind.Transport, spot.day) }
        val addPlace = actions.onAddPlace
        val destination = spot.destinationId
        // F2 point 6: an accommodation, a spot or a restaurant belongs to a destination; none yet, not offered.
        if (addPlace != null && destination != null && hasDestination) {
            HorizontalDivider(color = MenuLine)
            MenuGroupTitle(spot.destinationName?.let { stringResource(R.string.timeline_add_group_in, it) } ?: stringResource(R.string.timeline_add_group_here))
            listOfNotNull(
                Triple(TripPlaceKind.Lodging, R.string.timeline_add_lodging, MenuYellow),
                Triple(TripPlaceKind.Spot, R.string.timeline_add_spot, MenuGreen),
                Triple(TripPlaceKind.Restaurant, R.string.timeline_add_restaurant, MenuPink),
                // Récit 138: « Ajouter une excursion », a cruise only.
                Triple(TripPlaceKind.Excursion, R.string.timeline_add_excursion, MenuExcursion).takeIf { actions.cruise },
            ).forEach { (kind, label, tint) ->
                InsertItem(stringResource(label), placeKindIcon(kind), tint) { onDismiss(); addPlace(destination, kind, null) }
            }
        }
        actions.onEnrich?.let { enrich ->
            HorizontalDivider(color = MenuLine)
            InsertItem(stringResource(R.string.timeline_add_enrich), Icons.Outlined.AutoAwesome, MenuPurple) { onDismiss(); enrich() }
        }
    }
}

/** « SUR LE TRAJET », « DANS BERGEN »: a small title of a group of the menu. */
@Composable
private fun MenuGroupTitle(text: String) {
    Text(
        text.uppercase(),
        fontSize = FamSize.Note,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp,
        color = InkMenuSoft,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp).semantics { heading() },
    )
}

/**
 * « Le voyage commence » and « Le voyage se termine » (F2 §1): a 48 dp round on the line, the text, the
 * day in capitals. The [trailing] pill goes under the words when it would break one (« commenc / e »,
 * audit design 19/12, AUDIT-1).
 */
@Composable
private fun EndRow(text: String, day: LocalDate, icon: ImageVector, round: Color, trailing: @Composable () -> Unit, headingText: String? = null) {
    val spokenDay = frenchDate(day, "EEEE d MMMM yyyy")
    val dayText = frenchDate(day, "EEE d MMMM yyyy").uppercase(java.util.Locale.FRANCE)
    val textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = FamSize.Lead, fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading)
    val dayStyle = MaterialTheme.typography.labelMedium.copy(fontSize = FamSize.Note, letterSpacing = 0.3.sp, fontWeight = FontWeight.ExtraBold, lineBreak = LineBreak.Heading)
    WordsBeside(
        words = listOf(KeptWords(text, textStyle), KeptWords(dayText, dayStyle)),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        lead = ROUND_SIZE + 12.dp,
        stackedIndent = ROUND_SIZE + 12.dp,
        stackedGap = 4.dp,
        start = {
            Row(
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = listOfNotNull(headingText, text, spokenDay).joinToString(", ")
                    if (headingText != null) heading()
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(ROUND_SIZE).clip(CircleShape).background(round), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(text, style = textStyle, color = Ink)
                    Text(dayText, style = dayStyle, color = InkSoft)
                }
            }
        },
    ) { trailing() }
}

/**
 * « 7/7 nuits planifiées » (F2 §1): a white pill with a small ring of progress. Once every night is
 * planned, « ✓ 13/13 » on light green (page d'un voyage v1 A).
 */
@Composable
internal fun PlannedPill(planned: Int, total: Int) {
    val description = pluralStringResource(R.plurals.timeline_planned_a11y, planned, planned, total)
    val done = total > 0 && planned >= total
    Row(
        Modifier
            .heightIn(min = 38.dp)
            .clip(FamRadius.LargeShape)
            .background(if (done) PlannedGreenBack else Color.White.copy(alpha = 0.75f))
            .padding(horizontal = 10.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (done) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = PlannedGreen, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.timeline_planned_done, planned, total),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = FamSize.Note),
                color = PlannedGreen,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 4.dp),
            )
            return@Row
        }
        CircularProgressIndicator(
            progress = { if (total == 0) 1f else (planned.toFloat() / total).coerceIn(0f, 1f) },
            modifier = Modifier.size(22.dp),
            strokeWidth = 3.dp,
            color = Deep,
            trackColor = TripSheetColors.Track,
        )
        Text(
            pluralStringResource(R.plurals.timeline_planned, total, planned, total),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = FamSize.Note),
            color = Ink,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

private val PlannedGreen = Fam.Success
private val PlannedGreenBack = Fam.SuccessPale

/**
 * A destination (F2 §1): a white card 76 dp high, rounded 32 — the photo of the place with its
 * number (the one of the round on the map, règle 7), the name and the dates, then − nuitées +.
 * Under it, its places, photos and voice notes in compact rows (F2 point 1).
 */
@Composable
private fun DestinationRow(
    trip: Trip,
    row: TimelineRow.Destination,
    plusBlocked: Boolean,
    actions: TimelineActions,
    blocked: NightsBlock?,
    onChange: (Int) -> Unit,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
) {
    val name = placeName(row.step)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Page d'un voyage v1 (carte par jour): the name on the whole width, its dates, then « Nuits − 5 + » on the line under.
        Column(Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(6.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 76.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp)) {
                PlaceCover(
                    place = name,
                    point = row.step.lat?.let { lat -> row.step.lng?.let { GeoPoint(lat, it) } },
                    landscape = trip.landscape,
                    photos = actions.placePhotos,
                    showCredit = false,
                    modifier = Modifier.fillMaxSize().clip(FamRadius.LargeShape),
                    // Récit 140: the photo chosen for this destination, before the one found.
                    chosen = rememberShownCover(actions.stepCovers[row.step.id]),
                )
                Box(
                    Modifier.align(Alignment.BottomEnd).sizeIn(minWidth = 24.dp, minHeight = 24.dp).clip(CircleShape).background(Deep).border(2.dp, Color.White, CircleShape).padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(row.number.toString(), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium.copy(fontSize = FamSize.Note))
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
                    .clip(FamRadius.SmallShape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.timeline_open, name)) { actions.onOpen(row.step.id) }
                    .heightIn(min = 56.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("$name ›", style = MaterialTheme.typography.titleMedium.copy(fontSize = FamSize.Title), fontWeight = FontWeight.Bold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.timeline_dates, shortDay(row.start), shortDay(row.end)),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = FamSize.Note),
                    fontWeight = FontWeight.Bold,
                    color = InkSoft,
                    // The day of leaving was cut from 130 % (VOA-104, AUDIT-36).
                    maxLines = usefulTextMaxLines(),
                    overflow = TextOverflow.Ellipsis,
                )
                if (!expanded) {
                    Text(
                        destinationSummaryText(row, actions),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onToggle != null) {
                val described = stringResource(if (expanded) R.string.timeline_fold_a11y else R.string.timeline_unfold_a11y, name)
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onToggle)
                        .semantics { contentDescription = described },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Ink,
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(TripSheetColors.Track.copy(alpha = 0.5f)).padding(10.dp),
                    )
                }
            }
        }
        if (expanded) Row(Modifier.fillMaxWidth().padding(start = 74.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.timeline_nights_label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = InkSoft, modifier = Modifier.weight(1f))
            val canChange = actions.onNights != null
            if (canChange) {
                NightsButton("−", stringResource(R.string.timeline_less_a11y, name), enabled = row.nights > 1) { onChange(-1) }
            }
            Column(
                Modifier.widthIn(min = 52.dp).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(row.nights.toString(), style = MaterialTheme.typography.titleLarge.copy(fontSize = FamSize.Figure), fontWeight = FontWeight.Black, color = Ink)
                Text(
                    pluralStringResource(R.plurals.timeline_nights_word, row.nights),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = FamSize.Note),
                    color = InkSoft,
                )
            }
            if (canChange) {
                NightsButton("+", stringResource(R.string.timeline_more_a11y, name), enabled = !plusBlocked) { onChange(1) }
            }
        }
        }
        if (!expanded) return@Column
        if (actions.onNights != null && blocked != null) {
            Text(
                stringResource(nightsBlockText(blocked)),
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
                modifier = Modifier.padding(start = ROUND_SIZE + 8.dp),
            )
        }
        val photos = actions.photos[row.step.id].orEmpty()
        val notes = actions.voiceNotes[row.step.id].orEmpty()
        // Récit 122, carte par jour: the accommodation band, then every day of the stay, then « À caser ».
        // Ajouter-pastilles (décision finale): the dates of the days sit on the thread, in the column of the rounds.
        DayProgramme(row, actions, full = false)
        // E-50: no card with only the add-photo icon; the photos are added from the page of the destination.
        if (photos.isNotEmpty() || notes.isNotEmpty()) {
            Column(
                Modifier.padding(start = ROUND_SIZE + 8.dp).fillMaxWidth().clip(FamRadius.CardShape).background(Color.White).padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                if (photos.isNotEmpty()) StepPhotoStrip(photos, name, actions.onOpenPhoto, actions.onAddPhoto?.let { add -> { add(row.step.id) } })
                notes.forEach { note -> VoiceNoteRow(note, actions) }
            }
        }
    }
}

/**
 * Which destinations open by default (page d'un voyage v1, plusieurs destinations): all of them up
 * to two; from three, only the one under way, else the next, else the last.
 */
internal fun openedByDefault(destinations: List<TimelineRow.Destination>, today: LocalDate): Set<String> {
    if (destinations.size <= 2) return destinations.map { it.step.id }.toSet()
    val current = destinations.firstOrNull { today.isBefore(it.end) } ?: destinations.lastOrNull()
    return setOfNotNull(current?.step?.id)
}

/** What a folded destination holds: its nights, its spots and its restaurants (« 3 nuits · 2 spots · 1 restaurant »). */
internal data class DestinationSummary(val nights: Int, val spots: Int, val restaurants: Int)

internal fun destinationSummary(row: TimelineRow.Destination, places: List<TripPlace>): DestinationSummary =
    DestinationSummary(row.nights, places.count { it.kind == TripPlaceKind.Spot }, places.count { it.kind == TripPlaceKind.Restaurant })

@Composable
private fun destinationSummaryText(row: TimelineRow.Destination, actions: TimelineActions): String {
    val places = actions.places[row.step.id].orEmpty()
    val summary = destinationSummary(row, places)
    return buildList {
        add(pluralStringResource(R.plurals.timeline_summary_nights, summary.nights, summary.nights))
        if (places.none { it.kind == TripPlaceKind.Lodging }) actions.aboard?.takeIf { summary.nights > 0 }?.let { add(it) }
        if (summary.spots > 0) add(pluralStringResource(R.plurals.timeline_summary_spots, summary.spots, summary.spots))
        if (summary.restaurants > 0) add(pluralStringResource(R.plurals.timeline_summary_restaurants, summary.restaurants, summary.restaurants))
    }.joinToString(" · ")
}

/** − or + of the nights: a 56 × 56 dp zone (B1 of #593), the sign in dark ink, pale when it cannot change. */
@Composable
private fun NightsButton(sign: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(56.dp)
            .clip(FamRadius.CardShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(sign, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (enabled) Ink else TripSheetColors.OnDisabled.copy(alpha = 0.5f))
    }
}

/**
 * The photos of a destination (règle 31): the first four, 56 dp each, each said by TalkBack and
 * opening the album on it; « + N » opens the album on the fifth; « Ajouter une photo » files the
 * photos chosen under this destination (récit 104, partie 2), for those who add photos.
 */
@Composable
internal fun StepPhotoStrip(photos: List<AlbumPhoto>, destination: String, onOpen: (String) -> Unit, onAdd: (() -> Unit)?) {
    if (photos.isEmpty() && onAdd == null) return
    val shape = FamRadius.SmallShape
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        photos.take(STRIP_PHOTOS).forEach { photo ->
            StorageImage(
                path = photo.thumbnailPath,
                contentDescription = elidedStringResource(R.string.album_photo_by, photo.authorName),
                modifier = Modifier
                    .size(56.dp)
                    .clip(shape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.album_photo_open)) { onOpen(photo.id) },
            )
        }
        if (photos.size > STRIP_PHOTOS) {
            val more = photos.size - STRIP_PHOTOS
            val spoken = pluralStringResource(R.plurals.timeline_photos_a11y, photos.size, photos.size, destination)
            Box(
                Modifier
                    .size(56.dp)
                    .clip(shape)
                    .clickable(role = Role.Button) { onOpen(photos[STRIP_PHOTOS].id) }
                    .semantics { contentDescription = spoken },
                contentAlignment = Alignment.Center,
            ) {
                Text("+ $more", color = Deep, fontWeight = FontWeight.Bold)
            }
        }
        if (onAdd != null) {
            val add = stringResource(R.string.timeline_photo_add, destination)
            Box(
                Modifier
                    .size(56.dp)
                    .clip(shape)
                    .border(1.dp, Deep.copy(alpha = 0.4f), shape)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .semantics { contentDescription = add },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = Deep)
            }
        }
    }
}

private const val STRIP_PHOTOS = 4

/** « Note vocale de Lou, 0:42 »: listen or stop (56 dp), and remove it for its author or who manages the trip. */
@Composable
internal fun VoiceNoteRow(note: TripVoiceNote, actions: TimelineActions) {
    val playing = actions.playingVoiceId == note.id
    var confirm by rememberSaveable(note.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { actions.onPlayVoice(note) }, modifier = Modifier.size(56.dp)) {
            Icon(
                if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = stringResource(if (playing) R.string.voice_stop_playing else R.string.voice_play),
                tint = Deep,
            )
        }
        Text(
            elidedStringResource(R.string.voice_note_by, note.authorName, voiceDuration(note.seconds)),
            style = MaterialTheme.typography.bodyMedium,
            color = Deep,
            modifier = Modifier.weight(1f),
        )
        if (actions.canDeleteVoice(note)) {
            IconButton(onClick = { confirm = true }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.voice_delete), tint = InkSoft)
            }
        }
    }
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.voice_delete_confirm),
            confirm = stringResource(R.string.dialog_delete_voice),
            danger = true,
            onConfirm = { confirm = false; actions.onDeleteVoice(note) },
            onDismiss = { confirm = false },
        )
    }
}

/**
 * A « + » between two blocks of the timeline (DESIGN-99 A, F2 §1): a white round of 48 dp with a
 * cream border on the line, opening the menu of F2 §2 there. Nothing for who does not go.
 */
/**
 * E-57: whether a lone « + » follows row [index]. A transport has its « + » on its own row, before
 * it: after a transport, and before one, there is no other « + ».
 */
internal fun insertAfter(rows: List<TimelineRow>, index: Int): Boolean =
    rows.getOrNull(index) !is TimelineRow.Move && rows.getOrNull(index + 1) !is TimelineRow.Move

/**
 * The « + » before a transport, then the transport. Retour du 25/11 soir: on the same row, one could
 * not tell whether the « + » added above or below the transport; it now stands on its own row, between
 * the block before and the transport, like every other « + » of the timeline.
 */
@Composable
private fun PlusAndMove(spot: InsertSpot?, row: TimelineRow.Move, actions: TimelineActions, hasDestination: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (spot != null && actions.onInsertStep != null) InsertPoint(spot, actions, hasDestination)
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(ROUND_SIZE))
            MoveRow(row, onOpen = { actions.onOpen(row.step.id) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun InsertPoint(spot: InsertSpot, actions: TimelineActions, hasDestination: Boolean) {
    if (actions.onInsertStep == null) return
    var open by remember { mutableStateOf(false) }
    val spoken = spot.after?.let { stringResource(R.string.timeline_insert_after_a11y, placeName(it)) } ?: stringResource(R.string.timeline_insert_start_a11y)
    // Plus discrets A (02/12): a ＋ of 26 dp on the thread, steps 34 dp apart. Its row takes only
    // PLUS_ROW in the column (34 dp with the two gaps of 8 dp), its zone of 56 dp goes over the gaps
    // and stays above its neighbours for a touch.
    Box(
        Modifier
            .zIndex(1f)
            .layout { measurable, constraints ->
                val zone = measurable.measure(constraints.copy(minHeight = 0))
                val height = PLUS_ROW.roundToPx()
                layout(zone.width, height) { zone.place(0, (height - zone.height) / 2) }
            },
    ) {
        Box(
            Modifier
                .offset(x = (-4).dp)
                .size(56.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = spoken },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(PLUS_SIZE).clip(CircleShape).background(PlusCream).border(2.dp, PlusRing, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = PlusRing, modifier = Modifier.size(18.dp))
            }
        }
        TimelineAddMenu(open, { open = false }, spot, actions, hasDestination)
    }
}

@Composable
private fun InsertItem(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, round: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = FamSize.Body), fontWeight = FontWeight.ExtraBold, color = Ink) },
        leadingIcon = {
            Box(Modifier.size(40.dp).clip(CircleShape).background(round), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
            }
        },
        onClick = onClick,
        modifier = Modifier.heightIn(min = 56.dp),
    )
}

/** The time by road of a car or a bus (retour du 25/11 soir); null in previews and tests: as the crow flies then. */
val LocalRoadRoutes = androidx.compose.runtime.staticCompositionLocalOf<fr.familia.app.core.place.RoadRoutes?> { null }

/** By road for a car or a bus; as the crow flies for a plane, a train, a boat. */
internal fun goesByRoad(type: StepType): Boolean = type == StepType.Car || type == StepType.Bus

@Composable
private fun MoveRow(row: TimelineRow.Move, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label = stepTypeLabel(row.step.type)
    val roads = LocalRoadRoutes.current
    val from = row.from
    val to = row.step
    val road by androidx.compose.runtime.produceState<fr.familia.app.core.place.RoadRoute?>(null, roads, from?.lat, from?.lng, to.lat, to.lng, to.type) {
        var found: fr.familia.app.core.place.RoadRoute? = null
        if (roads != null && goesByRoad(to.type) && from != null && from.hasPosition && to.hasPosition) {
            found = roads.between(from.lat!!, from.lng!!, to.lat!!, to.lng!!)
        }
        value = found
    }
    // « 4 h 35 de route · 452 km » once the road is known; until then, or without it, as the crow flies.
    val distance = road?.let { stringResource(R.string.timeline_road, fr.familia.app.core.place.roadTime(it.minutes), it.km) }
        ?: row.km?.let { stringResource(R.string.timeline_km, it) }
    // B of #602: the touch zone is the Box of 56 dp; the white band of 48 dp (E-57) is drawn inside it.
    Box(
        modifier
            .padding(start = 4.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.timeline_open, placeName(row.step)), onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(FamRadius.CardShape)
                .background(Color.White.copy(alpha = 0.55f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(stepTypeIcon(row.step.type), contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
            Text(
                listOfNotNull(label, row.step.place.takeIf { it.isNotBlank() }, distance).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(start = 10.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val Ink = TripSheetColors.Ink
private val InkSoft = TripSheetColors.InkSoft
private val Deep = TripSheetColors.Deep

/** F2 §1: the rounds of the timeline, its thin line, the border of a « + », the round of the arrival, the menu. */
private val ROUND_SIZE = 48.dp
private val Thread = Color(0xFFB8C7D0)

/** The ＋ between the steps (plus discrets A): 26 dp cream with a dark ring, in a row of 18 dp (34 dp between two steps). */
private val PLUS_SIZE = 26.dp
private val PLUS_ROW = 18.dp
private val PlusCream = Fam.Cream
private val PlusRing = Fam.Ink
private val EndRound = Fam.Edge
private val MenuLine = Fam.Line
private val InkMenuSoft = Fam.InkSoft
private val MenuBlue = Color(0xFFE3EEF8)
private val MenuYellow = FamPastels[4]
private val MenuGreen = Fam.SuccessPale
private val MenuPink = Fam.DangerPale
private val MenuExcursion = FamPastels[3]
private val MenuPurple = Color(0xFFEFE6FA)

/** What a blocked « − » or « + » says, in few words. */
internal fun nightsBlockText(why: NightsBlock): Int = when (why) {
    NightsBlock.OneNight -> R.string.timeline_one_night
    NightsBlock.AtReturn -> R.string.timeline_at_return
    NightsBlock.Full -> R.string.timeline_full
}
