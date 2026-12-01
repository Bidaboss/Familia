package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import fr.familia.app.feature.trips.place.placeKindLabel
import fr.familia.app.feature.trips.place.stayDayLabel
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

/** Carte par jour: the head of a day, and the rounds of colour of the kinds of place. */
private val DayHead = Color(0xFFF1F6FA)
private val RoundYellow = Color(0xFFFCEFD2)
private val RoundGreen = Color(0xFFE2F1E4)
private val RoundPink = Color(0xFFFBE4E6)
private val MarkBack = Color(0xFFEDE3FA)
private val MarkInk = Color(0xFF4B2A7A)

/** The places of [row] laid out on its stay (récit 122, DESIGN-GAZETTE-1 A). */
internal fun planOf(row: TimelineRow.Destination, actions: TimelineActions): DayPlan =
    dayPlan(row.step.id, row.start, row.end, actions.places[row.step.id].orEmpty())

/**
 * A destination laid out by day (récit 122, page d'un voyage v1 « carte par jour »): its
 * accommodations in a yellow band with their nights, then one card per day of the stay
 * (« Lun. 12 avril · J2 ») with its lines by hour, « Rien de prévu » when empty and « + Ajouter »
 * for who goes, then « À caser » in dashed yellow: the places without a day, each with « Choisir le
 * jour ». [full] (the page of the destination) adds « Ajouter un hébergement ».
 */
@Composable
internal fun DayProgramme(row: TimelineRow.Destination, actions: TimelineActions, full: Boolean) {
    val plan = planOf(row, actions)
    val name = placeName(row.step)
    var choosing by remember { mutableStateOf<TripPlace?>(null) }
    val add = actions.onAddPlace
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plan.lodgings.forEach { LodgingTile(it, actions) }
        val aboard = actions.aboard
        if (plan.lodgings.isEmpty() && aboard != null && row.nights > 0) AboardTile(aboard, nightsLabel(row.start, row.end))
        if (full && add != null) AddButton(stringResource(R.string.destination_add_a11y, placeKindLabel(TripPlaceKind.Lodging)), stringResource(R.string.day_add_lodging)) { add(row.step.id, TripPlaceKind.Lodging, null) }
        // Page d'un voyage v1 (carte par jour): one card per day, empty days too, « + Ajouter » for who goes.
        plan.days.forEach { day ->
            // Plusieurs destinations: the day one arrives and the day one leaves are marked.
            val mark = when {
                day.number == 1 -> R.string.day_mark_arrival
                day.date == row.end && plan.days.size > 1 -> R.string.day_mark_departure
                else -> null
            }
            DayCard(day, actions, add?.let { a -> { kind: TripPlaceKind -> a(row.step.id, kind, day.date) } }, mark)
        }
        if (plan.toPlace.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.day_to_place), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.day_to_place_hint), style = MaterialTheme.typography.labelMedium, color = InkSoft)
            }
            Column(
                Modifier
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

/**
 * A day of the stay in its own white card (page d'un voyage v1, carte par jour): « Lun. 12 avril · J2 »
 * with « + Ajouter » (a restaurant or a spot that day) for who goes, then its lines by hour: leaving
 * and arriving at an accommodation, the spots and the restaurants; « Rien de prévu » when empty.
 */
@Composable
private fun DayCard(day: PlanDay, actions: TimelineActions, onAdd: ((TripPlaceKind) -> Unit)?, mark: Int? = null) {
    val label = stayDayLabel(day.date, day.number)
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)) {
        Row(
            Modifier.fillMaxWidth().background(DayHead).heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                fontWeight = FontWeight.ExtraBold,
                color = Ink,
                modifier = Modifier.weight(1f, fill = mark == null).semantics { heading() },
            )
            if (mark != null) {
                Text(
                    stringResource(mark),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MarkInk,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).background(MarkBack).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Spacer(Modifier.weight(1f))
            }
            if (onAdd != null) {
                val described = stringResource(R.string.day_add_a11y, label)
                Row(
                    Modifier
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) { adding = true }
                        .semantics(mergeDescendants = true) { contentDescription = described }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.destination_add), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        if (day.isEmpty) {
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                Text(stringResource(R.string.day_nothing), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }
        } else {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                day.moves.forEach { move -> LodgingMoveLine(move, actions) }
                day.places.forEach { PlaceLine(it, actions, onChooseDay = null) }
            }
        }
    }
    if (adding && onAdd != null) {
        DayAddSheet(label, onPick = { kind -> adding = false; onAdd(kind) }, onDismiss = { adding = false })
    }
}

/** « + Ajouter » of a day (carte par jour, à droite): a sheet with « Ajouter un restaurant » and « Ajouter un spot », dated that day. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DayAddSheet(label: String, onPick: (TripPlaceKind) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            )
            listOf(TripPlaceKind.Restaurant to R.string.timeline_add_restaurant, TripPlaceKind.Spot to R.string.timeline_add_spot).forEach { (kind, text) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) { onPick(kind) }
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    KindRound(kind)
                    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                }
            }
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
