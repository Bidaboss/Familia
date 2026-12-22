package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DirectionsBoat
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.isTightLine
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.feature.trips.place.DayChoiceSheet
import fr.familia.app.feature.trips.place.DayPlan
import fr.familia.app.feature.trips.place.LodgingMove
import fr.familia.app.feature.trips.place.LodgingNights
import fr.familia.app.feature.trips.place.PlanDay
import fr.familia.app.feature.trips.place.costText
import fr.familia.app.feature.trips.place.currencySymbol
import fr.familia.app.feature.trips.place.dayPlan
import fr.familia.app.feature.trips.place.durationText
import fr.familia.app.feature.trips.place.nightsLabel
import fr.familia.app.feature.trips.place.placeKindIcon
import fr.familia.app.feature.trips.place.placeKindLabel
import fr.familia.app.feature.trips.place.stayDays
import java.time.LocalDate
import java.time.LocalTime

private val Ink = TripSheetColors.Ink
private val InkSoft = TripSheetColors.InkSoft

/** The cream tile of an accommodation (maquette A). */
private val LodgingCream = Fam.SunPale

/** « À caser »: pale yellow, dashed in a darker yellow, the chip in yellow with brown ink. */
private val ToPlaceYellow = Fam.YellowPale
private val ToPlaceDash = Color(0xFFE0A526)
private val ChipYellow = Color(0xFFFFD970)
private val ChipInk = Color(0xFF4A3500)

/** The rounds of colour of the kinds of place, and the mark of the arrival and of the departure. */
private val RoundYellow = FamPastels[4]
private val RoundGreen = Fam.SuccessPale
private val RoundPink = Fam.DangerPale
/** Récit 138: an excursion in soft violet, its tag in violet or in sand for « À notre façon ». */
private val RoundViolet = FamPastels[3]
private val TagViolet = Fam.Mention
private val TagSand = Color(0xFFFCE6CC)
private val TagSandInk = Color(0xFF8A4B12)
private val MarkBack = Color(0xFFEDE3FA)
private val MarkInk = Color(0xFF4B2A7A)

/** The places of [row] laid out on its stay (récit 122, DESIGN-GAZETTE-1 A). */
internal fun planOf(row: TimelineRow.Destination, actions: TimelineActions): DayPlan =
    dayPlan(row.step.id, row.start, row.end, actions.places[row.step.id].orEmpty())

/**
 * A destination laid out by day (récit 122, page d'un voyage v1 « carte par jour », ajouter-pastilles,
 * décision finale du 02/12): its accommodations in a yellow band with their nights, then each day of
 * the stay with its date on the thread at the left (« lun. 12 », « J2 »), its white card and, for who
 * goes, the pastilles « Resto » « Spot » under it, « Rien de prévu » days too; then « À caser » in
 * dashed yellow, each with « Choisir le jour ». [full] (the page of the destination) adds « Ajouter un
 * hébergement »; elsewhere an accommodation is added from the « ＋ » of « Le trajet ».
 */
@Composable
internal fun DayProgramme(row: TimelineRow.Destination, actions: TimelineActions, full: Boolean) {
    val plan = planOf(row, actions)
    val name = placeName(row.step)
    var choosing by remember { mutableStateOf<TripPlace?>(null) }
    val add = actions.onAddPlace
    // Nothing is on the rail before the days: in very large text these lines take its width too, or « Hébergement » is cut.
    val inset = if (isVeryLargeText()) Modifier else Modifier.padding(start = dateRail())
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plan.lodgings.forEach { Box(inset) { LodgingTile(it, actions) } }
        val aboard = actions.aboard
        if (plan.lodgings.isEmpty() && aboard != null && row.nights > 0) Box(inset) { AboardTile(aboard, nightsLabel(row.start, row.end)) }
        if (full && add != null) Box(inset) { AddButton(stringResource(R.string.destination_add_a11y, placeKindLabel(TripPlaceKind.Lodging)), stringResource(R.string.day_add_lodging)) { add(row.step.id, TripPlaceKind.Lodging, null) } }
        // Ajouter-pastilles: the days follow each other on the thread, without a gap.
        // AUDIT-18: two empty days or more in a row are one line, opened into days by a touch.
        var opened by remember(row.step.id) { mutableStateOf(emptySet<LocalDate>()) }
        Column {
            dayRuns(plan.days, row.end).forEach { run ->
                if (run.size >= 2 && run.first().date !in opened) {
                    EmptyDaysRow(
                        run,
                        actions,
                        add?.let { a -> { kind: TripPlaceKind -> a(row.step.id, kind, run.first().date) } },
                        onOpen = { opened = opened + run.first().date },
                    )
                } else {
                    run.forEach { day ->
                        // Plusieurs destinations: the day one arrives and the day one leaves are marked.
                        val mark = when {
                            day.number == 1 -> R.string.day_mark_arrival
                            day.date == row.end && plan.days.size > 1 -> R.string.day_mark_departure
                            else -> null
                        }
                        DayRow(
                            day, actions, add?.let { a -> { kind: TripPlaceKind -> a(row.step.id, kind, day.date) } }, mark,
                            word = if (day.number == 1) wordLine(row, actions) else null,
                        )
                    }
                }
            }
        }
        if (plan.toPlace.isNotEmpty()) {
            Row(Modifier.padding(start = dateRail()).fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.day_to_place), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.day_to_place_hint), style = MaterialTheme.typography.labelMedium, color = InkSoft)
            }
            Column(
                Modifier
                    .padding(start = dateRail())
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
internal val DATE_RAIL = 64.dp

/**
 * The width of the rail of dates, which grows with the text (up to ×1.7): « mer. 14 » and « Arrivée »
 * no longer cut at 130 or 200 % (AUDIT-25, VOA-03).
 */
@Composable
internal fun dateRail(): Dp = DATE_RAIL * LocalDensity.current.fontScale.coerceIn(1f, 1.7f)
private val RAIL_X = 24.dp
private val RailThread = Fam.TripThread
private val RailDate = Fam.InkSoft
private val RailNumber = Fam.InkSoft
private val Knot = Fam.Ink
private val ChipBack = Color(0xFFEAF5FA)
private val ChipBorder = Fam.Edge
private val ChipInkBlue = Fam.Ink
private val DayDivider = Fam.Line

/** What the pastilles under a day add (ajouter-pastilles, décision finale): a restaurant and a spot, road trips too. */
internal val DAY_CHIP_KINDS = listOf(TripPlaceKind.Restaurant, TripPlaceKind.Spot)

/** The pastilles under a day: Resto and Spot, and « 🧭 Excursion » on a cruise (récit 138). */
internal fun dayChipKinds(cruise: Boolean): List<TripPlaceKind> =
    if (cruise) DAY_CHIP_KINDS + TripPlaceKind.Excursion else DAY_CHIP_KINDS

/** The emoji of a pastille under a day (ajouter-pastilles, l'admin, 02/12): 🍽️ for a restaurant, 📍 for a spot. */
internal fun chipEmoji(kind: TripPlaceKind): String = when (kind) {
    TripPlaceKind.Restaurant -> "🍽️"
    TripPlaceKind.Spot -> "📍"
    TripPlaceKind.Lodging -> "🛏️"
    TripPlaceKind.Excursion -> "🧭"
}

/** « lun. 12 », the date of a day on the thread, in small letters. */
internal fun railDate(date: LocalDate): String = frenchDate(date, "EEE d").lowercase()

/**
 * A day of the stay (ajouter-pastilles, décision finale): its date on the thread at the left with its
 * knot, read by TalkBack as « lundi 12 avril, jour 2 »; at the right, its white card with its lines by
 * hour (leaving and arriving at an accommodation, the spots and the restaurants) or « Rien de prévu »,
 * then the pastilles « Resto » « Spot » for who goes ([onAdd] not null).
 */
@Composable
private fun DayRow(
    day: PlanDay,
    actions: TimelineActions,
    onAdd: ((TripPlaceKind) -> Unit)?,
    mark: Int?,
    /** Accès au mot de l'étape A: the line of the word, under the first moment of the day of arrival. */
    word: (@Composable () -> Unit)? = null,
) {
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
        Column(Modifier.width(dateRail()).padding(top = 6.dp).semantics(mergeDescendants = true) { contentDescription = said; heading() }) {
            // « Arrivée » before the date, as it is read (VOA-117).
            if (mark != null) {
                Text(
                    stringResource(mark),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.ExtraBold,
                    color = MarkInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 4.dp).clip(FamRadius.SmallShape).background(MarkBack).padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            Column(Modifier.background(TripPathColors.Sky).padding(2.dp)) {
                Text(railDate(day.date), fontSize = FamSize.Note, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = RailDate, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                Text(stringResource(R.string.day_rail_number, day.number), fontSize = FamSize.Note, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = RailNumber)
            }
            Box(Modifier.padding(start = RAIL_X + 1.dp - 4.5.dp, top = 6.dp).size(9.dp).clip(CircleShape).background(Knot))
        }
        Box(Modifier.weight(1f)) {
            MomentCard {
              // Plus discrets A (02/12): the pastilles are inside the bottom of the card of the day, no row apart.
              Column {
                if (day.isEmpty) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                        Text(stringResource(R.string.day_nothing), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    }
                    word?.invoke()
                } else {
                    Column {
                        var first = true
                        day.moves.forEach { move ->
                            if (!first) MomentDivider()
                            first = false
                            LodgingMoveLine(move, actions)
                            if (word != null && day.moves.first() === move) word()
                        }
                        day.places.forEach { place ->
                            if (!first) MomentDivider()
                            first = false
                            PlaceLine(place, actions, onChooseDay = null)
                            if (word != null && day.moves.isEmpty() && day.places.first() === place) word()
                        }
                    }
                }
                if (onAdd != null) Box(Modifier.padding(start = 4.dp)) { DayChips(long, dayChipKinds(actions.cruise), onAdd) }
              }
            }
        }
    }
}

/**
 * Pure rule (AUDIT-18): the days of a stay cut in runs. Two empty days or more that follow each other
 * make one run; the day of arrival (day 1) and the day of departure ([end], when the stay has more
 * than one day) are always alone, and so is a day with something planned.
 */
internal fun dayRuns(days: List<PlanDay>, end: LocalDate): List<List<PlanDay>> {
    val runs = mutableListOf<MutableList<PlanDay>>()
    days.forEach { day ->
        val apart = day.number == 1 || (day.date == end && days.size > 1)
        val groupable = day.isEmpty && !apart
        val last = runs.lastOrNull()
        val lastGroupable = last != null && last.all { it.isEmpty && it.number != 1 && !(it.date == end && days.size > 1) }
        if (groupable && lastGroupable && last!!.last().date.plusDays(1) == day.date) last.add(day) else runs.add(mutableListOf(day))
    }
    return runs
}

/** « 15 → 19 mars », « 30 mars → 2 avril »: the first and the last day of a run of empty days. */
internal fun emptyRunDates(from: LocalDate, to: LocalDate): Pair<String, String> =
    if (from.month == to.month) frenchDate(from, "d") to frenchDate(to, "d MMMM") else frenchDate(from, "d MMMM") to frenchDate(to, "d MMMM")

/**
 * AUDIT-18: several empty days in a row on one line of the thread, « 15 → 19 mars · rien de prévu »,
 * with the pastilles Resto and Spot that add on the first of these days. A touch shows the days.
 */
@Composable
private fun EmptyDaysRow(run: List<PlanDay>, actions: TimelineActions, onAdd: ((TripPlaceKind) -> Unit)?, onOpen: () -> Unit) {
    val first = run.first()
    val last = run.last()
    val (from, to) = emptyRunDates(first.date, last.date)
    val said = stringResource(R.string.day_empty_run_a11y, frenchDate(first.date, "d MMMM"), frenchDate(last.date, "d MMMM"))
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = RAIL_X.toPx()
                drawLine(RailThread, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            }
            .padding(bottom = 8.dp),
    ) {
        Column(Modifier.width(dateRail()).padding(top = 6.dp).clearAndSetSemantics { }) {
            Column(Modifier.background(TripPathColors.Sky).padding(2.dp)) {
                Text(stringResource(R.string.day_rail_numbers, first.number, last.number), fontSize = FamSize.Note, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = RailNumber, maxLines = 1, softWrap = false)
            }
        }
        Box(Modifier.weight(1f)) {
            MomentCard {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.Button, onClick = onOpen)
                            // Read as one button that opens the days (relecture C1).
                            .clearAndSetSemantics {
                                contentDescription = said
                                role = Role.Button
                                onClick { onOpen(); true }
                            }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(stringResource(R.string.day_empty_run, from, to), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    }
                    if (onAdd != null) Box(Modifier.padding(start = 4.dp)) { DayChips(frenchDate(first.date, "EEEE d MMMM"), dayChipKinds(actions.cruise), onAdd) }
                }
            }
        }
    }
}

/** The thin line between two moments of a day, as on the maquette. */
@Composable
private fun MomentDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(DayDivider))
}

/** The white card of a day. */
@Composable
private fun MomentCard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Fam.Surface).padding(horizontal = 8.dp, vertical = 2.dp)) { content() }
}

/**
 * The pastilles under a day (ajouter-pastilles, décision finale): « Resto » « Spot », 34 dp drawn in a
 * zone of 56 dp; a touch opens the form of that kind on that day, without a menu between.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayChips(day: String, kinds: List<TripPlaceKind>, onAdd: (TripPlaceKind) -> Unit) {
    // One under the other when the line is too short (large text): « Spot » was cut.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        kinds.forEach { kind ->
            val (short, long) = when (kind) {
                TripPlaceKind.Restaurant -> R.string.day_chip_restaurant to R.string.timeline_add_restaurant
                TripPlaceKind.Spot -> R.string.day_chip_spot to R.string.timeline_add_spot
                TripPlaceKind.Lodging -> R.string.day_add_lodging to R.string.timeline_add_lodging
                TripPlaceKind.Excursion -> R.string.day_chip_excursion to R.string.timeline_add_excursion
            }
            val described = stringResource(R.string.day_chip_a11y, stringResource(long), day)
            Box(
                Modifier
                    .heightIn(min = 56.dp)
                    .widthIn(min = 56.dp)
                    .clip(FamRadius.CardShape)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { onAdd(kind) }
                    .semantics { contentDescription = described },
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    Modifier
                        .heightIn(min = 34.dp)
                        .clip(FamRadius.CardShape)
                        .background(ChipBack)
                        .border(1.5.dp, ChipBorder, FamRadius.CardShape)
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // As on the maquette (l'admin, 02/12): the emoji of the kind, then a tight bold 12 sp without the letter spacing of the body text.
                    Text(chipEmoji(kind), fontSize = FamSize.Note, lineHeight = 16.sp, modifier = Modifier.clearAndSetSemantics {})
                    Text(
                        stringResource(short),
                        fontSize = FamSize.Note,
                        lineHeight = 18.sp,
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.Bold,
                        color = ChipInkBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                        modifier = Modifier.padding(start = 4.dp),
                    )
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
            .clip(FamRadius.LargeShape)
            .background(LodgingCream)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.timeline_open, place.name)) { actions.onOpenPlace(place.id) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(placeKindIcon(TripPlaceKind.Lodging), contentDescription = null, tint = InkSoft, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, maxLines = if (isTightLine()) 3 else 1, overflow = TextOverflow.Ellipsis)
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
            .clip(FamRadius.LargeShape)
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

/** « Excursion · 3 h · 79 € » (récit 138): the kind, then the length and the price of an excursion when said. */
internal fun placeLineDetail(place: TripPlace, kind: String, symbol: String): String =
    if (place.kind != TripPlaceKind.Excursion) {
        kind
    } else {
        listOfNotNull(kind, place.durationMinutes?.let(::durationText), place.cost?.let { "${costText(it)} $symbol" }).joinToString(" · ")
    }

/** « ⚓ Du bateau » or « 🏠 À notre façon » under an excursion (récit 138): violet or sand, 14 sp (audit 11/12). */
@Composable
private fun ExcursionTag(byShip: Boolean) {
    Text(
        stringResource(if (byShip) R.string.excursion_by_ship else R.string.excursion_our_way),
        fontSize = FamSize.Note,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Bold,
        color = if (byShip) TagViolet else TagSandInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp).clip(FamRadius.SmallShape).background(if (byShip) RoundViolet else TagSand).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** The round of colour of a kind of place: yellow for an accommodation, green for a spot, pink for a restaurant. */
@Composable
internal fun KindRound(kind: TripPlaceKind) {
    val back = when (kind) {
        TripPlaceKind.Lodging -> RoundYellow
        TripPlaceKind.Spot -> RoundGreen
        TripPlaceKind.Restaurant -> RoundPink
        TripPlaceKind.Excursion -> RoundViolet
    }
    Box(Modifier.size(40.dp).clip(CircleShape).background(back), contentAlignment = Alignment.Center) {
        // Récit 138: the compass of the maquette for an excursion.
        if (kind == TripPlaceKind.Excursion) {
            Text(chipEmoji(kind), fontSize = FamSize.Figure, modifier = Modifier.clearAndSetSemantics {})
        } else {
            Icon(placeKindIcon(kind), contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
        }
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
            .clip(FamRadius.SmallShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.timeline_open, place.name)) { actions.onOpenPlace(place.id) }
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // In very large text the round is over the words: beside it, « Hébergement » was cut.
        val over = isVeryLargeText()
        if (!over) KindRound(TripPlaceKind.Lodging)
        Column(Modifier.weight(1f).padding(start = if (over) 0.dp else 12.dp)) {
            if (over) KindRound(TripPlaceKind.Lodging)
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
            .clip(FamRadius.Circle)
            .background(Fam.Surface)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = described }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
        Text(text, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.padding(start = 6.dp))
    }
}

/** A restaurant or a spot: its round of colour, its name and kind, its hour at the right; its page on a tap. Under « À caser », « Choisir le jour ». */
@Composable
private fun PlaceLine(place: TripPlace, actions: TimelineActions, onChooseDay: (() -> Unit)?) {
    // On a tight line, the hour goes under the name, which keeps its words whole; « Choisir le jour » always does.
    val tight = isTightLine()
    val line: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier
                .clip(FamRadius.SmallShape)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.timeline_open, place.name)) { actions.onOpenPlace(place.id) }
                .heightIn(min = 64.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindRound(place.kind)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, maxLines = if (tight || onChooseDay != null) 3 else 2, overflow = TextOverflow.Ellipsis)
                Text(placeLineDetail(place, placeKindLabel(place.kind), currencySymbol(actions.currency)), style = MaterialTheme.typography.bodySmall, color = InkSoft)
                place.byShip?.let { ship -> ExcursionTag(ship) }
                if (tight) place.arriveTime?.let { PlaceHour(it) }
            }
            if (!tight) place.arriveTime?.let { PlaceHour(it, Modifier.padding(start = 8.dp)) }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        line(Modifier.fillMaxWidth())
        if (onChooseDay != null) ChooseDay(place, onChooseDay, Modifier.align(Alignment.End))
    }
}

@Composable
private fun PlaceHour(hour: LocalTime, modifier: Modifier = Modifier) =
    Text(formatTime(hour), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Ink, modifier = modifier)

/** « Choisir le jour » of a place « À caser ». */
@Composable
private fun ChooseDay(place: TripPlace, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val described = elidedStringResource(R.string.day_choose_a11y, place.name)
    Box(
        modifier
            .heightIn(min = 56.dp)
            .clip(FamRadius.CardShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics { contentDescription = described }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.day_choose),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = ChipInk,
            modifier = Modifier.clip(FamRadius.CardShape).background(ChipYellow).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** What the line of the word of a destination offers (accès au mot de l'étape A, 03/12). */
internal sealed interface WordAccess {
    /** No word yet: « ✎ Écrire un mot sur cette étape ». */
    data object Write : WordAccess

    /** The word of [author] (one per step): « 💬 Le mot de Gaspard sur Port-Joie ». */
    data class Read(val author: String) : WordAccess
}

/**
 * The line of the word of [step], or none: a word written is read by all who see the trip (récit 88).
 * Since the story of the day (récit 142), no new word is offered.
 */
internal fun wordAccess(step: TripStep, actions: TimelineActions): WordAccess? {
    if (actions.onOpenWord == null) return null
    actions.words[step.id]?.let { return WordAccess.Read(it.authorName) }
    // La story du jour (récit 142) replaces the word of the step: a word written stays readable, no new one.
    return null
}

/** The line of the word of [row] for the card of its day of arrival, or null when there is none. */
private fun wordLine(row: TimelineRow.Destination, actions: TimelineActions): (@Composable () -> Unit)? {
    val access = wordAccess(row.step, actions) ?: return null
    val open = actions.onOpenWord ?: return null
    return { WordLine(access, placeName(row.step)) { open(row.step.id) } }
}

private val WordWriteBack = Color(0xFFF4F1FB)
private val WordWriteEdge = Color(0xFFCDBBF0)
private val WordWriteInk = Fam.Mention
private val WordReadBack = Color(0xFFFFF3F6)
private val WordReadEdge = Color(0xFFF3C3CF)
private val WordReadInk = Color(0xFF8A2A4A)
private val WordFace = Color(0xFFD9667F)

/**
 * Accès au mot de l'étape A: a line of 46 dp drawn in a touch zone of 56, violet « ✎ Écrire un mot
 * sur cette étape › », or pink with the face of its author « 💬 Le mot de Gaspard sur Port-Joie › ».
 */
@Composable
private fun WordLine(access: WordAccess, place: String, onOpen: () -> Unit) {
    val write = access is WordAccess.Write
    val text = when (access) {
        WordAccess.Write -> stringResource(R.string.day_word_write)
        is WordAccess.Read -> elidedStringResource(R.string.day_word_read, access.author, place)
    }
    val shape = FamRadius.LargeShape
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.Circle)
            .clickable(role = Role.Button, onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(shape)
                .background(if (write) WordWriteBack else WordReadBack)
                .border(1.5.dp, if (write) WordWriteEdge else WordReadEdge, shape)
                .padding(start = 12.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (access is WordAccess.Read) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(WordFace).border(2.dp, Fam.OnDark, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(access.author.take(1).uppercase(), color = Fam.OnDark, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text,
                color = if (write) WordWriteInk else WordReadInk,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("›", color = if (write) WordWriteInk else WordReadInk, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold)
        }
    }
}
