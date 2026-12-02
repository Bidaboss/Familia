package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.geometry.Offset
import fr.familia.app.core.ui.frenchDate
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsBoat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.trips.place.DayChoiceSheet
import fr.familia.app.feature.trips.place.DayPlan
import fr.familia.app.feature.trips.place.LodgingNights
import fr.familia.app.feature.trips.place.dayPlan
import fr.familia.app.feature.trips.place.nightsLabel
import fr.familia.app.feature.trips.place.placeKindIcon
import fr.familia.app.feature.trips.place.PlanDay
import fr.familia.app.feature.trips.place.LodgingMove
import androidx.compose.foundation.shape.CircleShape
import fr.familia.app.feature.trips.place.placeKindLabel
import fr.familia.app.feature.trips.place.stayDays

private val Ink = TripSheetColors.Ink
private val InkSoft = TripSheetColors.InkSoft

/** The cream tile of an accommodation (maquette A). */
private val LodgingCream = Color(0xFFFFF6E3)

/** « À caser »: pale yellow, dashed in a darker yellow, the chip in yellow with brown ink. */
private val ToPlaceYellow = Color(0xFFFFF1C2)
private val ToPlaceDash = Color(0xFFE0A526)
private val ChipYellow = Color(0xFFFFD970)
private val ChipInk = Color(0xFF4A3500)

/** The rounds of colour of the kinds of place, and the mark of the arrival and of the departure. */
private val RoundYellow = Color(0xFFFCEFD2)
private val RoundGreen = Color(0xFFE2F1E4)
private val RoundPink = Color(0xFFFBE4E6)
private val MarkBack = Color(0xFFEDE3FA)
private val MarkInk = Color(0xFF4B2A7A)

/** The places of [row] laid out on its stay (récit 122, DESIGN-GAZETTE-1 A). */
internal fun planOf(row: TimelineRow.Destination, actions: TimelineActions): DayPlan =
    dayPlan(row.step.id, row.start, row.end, actions.places[row.step.id].orEmpty())

/**
 * A destination laid out by day (récit 122, page d'un voyage v1 « carte par jour », ajouter-pastilles D
 * validée le 02/12): its accommodations in a yellow band with their nights, then each day of the stay
 * with its date on the thread at the left (« lun. 12 », « J2 »), one white card per moment and, for who
 * goes, a row of pastilles « Resto » « Spot » (and « Héberg. » from two destinations, [multi]) after
 * each moment and in a day with « Rien de prévu »; then « À caser » in dashed yellow, each with
 * « Choisir le jour ». [full] (the page of the destination) adds « Ajouter un hébergement ».
 */
@Composable
internal fun DayProgramme(row: TimelineRow.Destination, actions: TimelineActions, full: Boolean, multi: Boolean) {
    val plan = planOf(row, actions)
    val name = placeName(row.step)
    var choosing by remember { mutableStateOf<TripPlace?>(null) }
    val add = actions.onAddPlace
    val inset = Modifier.padding(start = DATE_RAIL)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plan.lodgings.forEach { Box(inset) { LodgingTile(it, actions) } }
        val aboard = actions.aboard
        if (plan.lodgings.isEmpty() && aboard != null && row.nights > 0) Box(inset) { AboardTile(aboard, nightsLabel(row.start, row.end)) }
        if (full && add != null) Box(inset) { AddButton(stringResource(R.string.destination_add_a11y, placeKindLabel(TripPlaceKind.Lodging)), stringResource(R.string.day_add_lodging)) { add(row.step.id, TripPlaceKind.Lodging, null) } }
        // Ajouter-pastilles D: the days follow each other on the thread, without a gap.
        Column {
            val kinds = gapKinds(multi)
            plan.days.forEach { day ->
                // Plusieurs destinations: the day one arrives and the day one leaves are marked.
                val mark = when {
                    day.number == 1 -> R.string.day_mark_arrival
                    day.date == row.end && plan.days.size > 1 -> R.string.day_mark_departure
                    else -> null
                }
                DayRow(day, actions, add?.let { a -> { kind: TripPlaceKind -> a(row.step.id, kind, day.date) } }, mark, kinds)
            }
        }
        if (plan.toPlace.isNotEmpty()) {
            Row(Modifier.padding(start = DATE_RAIL).fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.day_to_place), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.day_to_place_hint), style = MaterialTheme.typography.labelMedium, color = InkSoft)
            }
            Column(
                Modifier
                    .padding(start = DATE_RAIL)
                    .fillMaxWidth()
                    .drawBehind {
                        drawRoundRect(ToPlaceYellow, cornerRadius = CornerRadius(20.dp.toPx()))
                        drawRoundRect(
                            ToPlaceDash,
                            cornerRadius = CornerRadius(20.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))),
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                plan.toPlace.forEach { place -> PlaceLine(place, actions, onChooseDay = actions.onPlaceDay?.let { { choosing = place } }) }
            }
        }
    }
    val place = choosing
    val setDay = actions.onPlaceDay
    if (place != null && setDay != null) {
        DayChoiceSheet(
            name = place.name,
            destination = name,
            days = stayDays(row.start, row.end),
            chosen = place.day,
            onChoose = { day ->
                choosing = null
                setDay(place, day)
            },
            onDismiss = { choosing = null },
        )
    }
}

/** The column of the dates on the thread (ajouter-pastilles D): as wide as the rounds of « Le trajet » and their gap, the thread in its middle. */
internal val DATE_RAIL = 56.dp
private val RAIL_X = 24.dp
private val RailThread = Color(0xFFB8C7D0)
private val RailDate = Color(0xFF5B6B75)
private val RailNumber = Color(0xFF8496A0)
private val Knot = Color(0xFF1B3340)
private val ChipBack = Color(0xFFEAF5FA)
private val ChipBorder = Color(0xFF9DB7C4)
private val ChipInkBlue = Color(0xFF1B3340)

/** What a gap between two moments offers (ajouter-pastilles D): a restaurant and a spot, and an accommodation from two destinations. */
internal fun gapKinds(multi: Boolean): List<TripPlaceKind> =
    listOfNotNull(TripPlaceKind.Restaurant, TripPlaceKind.Spot, TripPlaceKind.Lodging.takeIf { multi })

/** « lun. 12 », the date of a day on the thread, in small letters. */
internal fun railDate(date: LocalDate): String = frenchDate(date, "EEE d").lowercase()

/**
 * A day of the stay (ajouter-pastilles D): its date on the thread at the left with its knot, read by
 * TalkBack as « lundi 12 avril, jour 2 »; at the right, one white card per moment (leaving and
 * arriving at an accommodation, the spots and the restaurants by hour) or « Rien de prévu », each
 * followed by the pastilles of [kinds] for who goes ([onAdd] not null).
 */
@Composable
private fun DayRow(day: PlanDay, actions: TimelineActions, onAdd: ((TripPlaceKind) -> Unit)?, mark: Int?, kinds: List<TripPlaceKind>) {
    val long = frenchDate(day.date, "EEEE d MMMM")
    val said = stringResource(R.string.day_rail_a11y, long, day.number)
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = RAIL_X.toPx()
                drawLine(RailThread, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            }
            .padding(bottom = 8.dp),
    ) {
        Column(Modifier.width(DATE_RAIL).padding(top = 6.dp).semantics(mergeDescendants = true) { contentDescription = said; heading() }) {
            Column(Modifier.background(TripPathColors.Sky).padding(start = 2.dp, top = 2.dp, bottom = 2.dp, end = 2.dp)) {
                Text(railDate(day.date), fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = RailDate, maxLines = 1, softWrap = false)
                Text(stringResource(R.string.day_rail_number, day.number), fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, color = RailNumber)
            }
            Box(Modifier.padding(start = RAIL_X + 1.dp - 4.5.dp, top = 6.dp).size(9.dp).clip(CircleShape).background(Knot))
            if (mark != null) {
                Text(
                    stringResource(mark),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MarkInk,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(MarkBack).padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (day.isEmpty) {
                MomentCard {
                    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                        Text(stringResource(R.string.day_nothing), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    }
                }
                if (onAdd != null) GapChips(kinds, long, onAdd)
            } else {
                day.moves.forEach { move ->
                    MomentCard { LodgingMoveLine(move, actions) }
                    if (onAdd != null) GapChips(kinds, long, onAdd)
                }
                day.places.forEach { place ->
                    MomentCard { PlaceLine(place, actions, onChooseDay = null) }
                    if (onAdd != null) GapChips(kinds, long, onAdd)
                }
            }
        }
    }
}

/** A moment of a day in its own white card. */
@Composable
private fun MomentCard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 8.dp, vertical = 2.dp)) { content() }
}

/**
 * The pastilles of a gap (ajouter-pastilles D): « Resto » « Spot » (« Héberg. »), 42 dp drawn in a zone
 * of 56 dp; a touch opens the form of that kind on that day, without a menu between.
 */
@Composable
private fun GapChips(kinds: List<TripPlaceKind>, day: String, onAdd: (TripPlaceKind) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        kinds.forEach { kind ->
            val (short, long) = when (kind) {
                TripPlaceKind.Restaurant -> R.string.day_chip_restaurant to R.string.timeline_add_restaurant
                TripPlaceKind.Spot -> R.string.day_chip_spot to R.string.timeline_add_spot
                TripPlaceKind.Lodging -> R.string.day_chip_lodging to R.string.timeline_add_lodging
            }
            val described = stringResource(R.string.day_chip_a11y, stringResource(long), day)
            Box(
                Modifier
                    .heightIn(min = 56.dp)
                    .widthIn(min = 56.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { onAdd(kind) }
                    .semantics { contentDescription = described },
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(ChipBack)
                        .border(1.5.dp, ChipBorder, RoundedCornerShape(21.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(placeKindIcon(kind), contentDescription = null, tint = ChipInkBlue, modifier = Modifier.size(18.dp))
                    Text(stringResource(short), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = ChipInkBlue, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

/** True when the destination has something to lay out by day. */
internal fun hasProgramme(row: TimelineRow.Destination, actions: TimelineActions): Boolean =
    actions.places[row.step.id].orEmpty().isNotEmpty()

@Composable
private fun LodgingTile(lodging: LodgingNights, actions: TimelineActions) {
    val place = lodging.place
    val nights = nightsLabel(lodging.checkIn, lodging.checkOut)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(LodgingCream)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.timeline_open, place.name)) { actions.onOpenPlace(place.id) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(placeKindIcon(TripPlaceKind.Lodging), contentDescription = null, tint = InkSoft, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(placeKindLabel(TripPlaceKind.Lodging) + " · " + nights, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Text("›", style = MaterialTheme.typography.titleMedium, color = InkSoft)
    }
}

/** The nights of a cruise (récit 125): « À bord » of the ship, in the cream of the accommodations, not a button. */
@Composable
private fun AboardTile(label: String, nights: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(LodgingCream)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.DirectionsBoat, contentDescription = null, tint = InkSoft, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(placeKindLabel(TripPlaceKind.Lodging) + " · " + nights, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
}

/** The round of colour of a kind of place: yellow for an accommodation, green for a spot, pink for a restaurant. */
@Composable
private fun KindRound(kind: TripPlaceKind) {
    val back = when (kind) {
        TripPlaceKind.Lodging -> RoundYellow
        TripPlaceKind.Spot -> RoundGreen
        TripPlaceKind.Restaurant -> RoundPink
    }
    Box(Modifier.size(40.dp).clip(CircleShape).background(back), contentAlignment = Alignment.Center) {
        Icon(placeKindIcon(kind), contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
    }
}

/** « Hôtel des Pins · Hébergement · arrivée · 5 nuits » (or « départ ») on its day; its page on a tap. */
@Composable
private fun LodgingMoveLine(move: LodgingMove, actions: TimelineActions) {
    val place = move.lodging.place
    val nights = java.time.temporal.ChronoUnit.DAYS.between(move.lodging.checkIn, move.lodging.checkOut).toInt().coerceAtLeast(1)
    val what = if (move.arrival) pluralStringResource(R.plurals.day_lodging_arrival, nights, nights) else stringResource(R.string.day_lodging_departure)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.timeline_open, place.name)) { actions.onOpenPlace(place.id) }
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KindRound(TripPlaceKind.Lodging)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(placeKindLabel(TripPlaceKind.Lodging) + " · " + what, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        if (move.arrival) place.arriveTime?.let { Text(formatTime(it), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink) }
    }
}

/** A white pill « + Ajouter », 56 dp high. */
@Composable
private fun AddButton(described: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = described }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.padding(start = 6.dp))
    }
}

/** A restaurant or a spot: its round of colour, its name and kind, its hour at the right; its page on a tap. Under « À caser », « Choisir le jour ». */
@Composable
private fun PlaceLine(place: TripPlace, actions: TimelineActions, onChooseDay: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.timeline_open, place.name)) { actions.onOpenPlace(place.id) }
                .heightIn(min = 64.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindRound(place.kind)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(placeKindLabel(place.kind), style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
            place.arriveTime?.let { Text(formatTime(it), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(start = 8.dp)) }
        }
        if (onChooseDay != null) {
            val described = stringResource(R.string.day_choose_a11y, place.name)
            Box(
                Modifier
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onChooseDay)
                    .semantics { contentDescription = described }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.day_choose),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = ChipInk,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(ChipYellow).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
