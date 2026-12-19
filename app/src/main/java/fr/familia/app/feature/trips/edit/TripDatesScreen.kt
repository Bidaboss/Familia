package fr.familia.app.feature.trips.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.R
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.ui.BackButton
import fr.familia.app.feature.trips.detail.TripPathColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

/** The days chosen so far: the start alone after one touch, both after two. */
data class DateRange(val start: LocalDate?, val end: LocalDate?) {
    /** Nights between the start and the end; null while the end is not chosen. */
    val nights: Long? get() = if (start != null && end != null) ChronoUnit.DAYS.between(start, end) else null

    /** Both days are chosen: the page saves and closes; a trip of one day (start = end) counts (E-63). */
    val complete: Boolean get() = start != null && end != null
}

/**
 * One touch on [day] (fiche F4): the first one is the start, the second the end; a day before the start
 * becomes the new start, and a touch once both are chosen starts again. The same day twice: one day.
 */
fun pickDay(range: DateRange, day: LocalDate): DateRange = when {
    range.start == null || range.end != null -> DateRange(day, null)
    day < range.start -> DateRange(day, null)
    ChronoUnit.DAYS.between(range.start, day) >= MAX_PAST_TRIP_DAYS -> DateRange(day, null)
    else -> DateRange(range.start, day)
}

/** How far the calendar goes forward. */
const val DATES_MONTHS_AHEAD = 36L

/**
 * The first day that can be touched (retour du 25/11 soir): today, or the start of a trip already
 * dated in the past, so that its own days stay shown and can be kept.
 */
fun firstPickableDay(start: LocalDate?, today: LocalDate): LocalDate = if (start != null && start < today) start else today

/** How long the chosen trip shows before the page closes by itself, once the last day is touched. */
const val AUTO_CLOSE_MS = 450L

/** One line of the calendar: the name of a month, or a week of it (null: a day of another month). */
sealed interface CalendarLine {
    data class Month(val month: YearMonth) : CalendarLine
    data class Week(val month: YearMonth, val days: List<LocalDate?>) : CalendarLine
}

/** The months from [first] to [last], each with its weeks from Monday; a week has seven places. */
fun calendarLines(first: YearMonth, last: YearMonth): List<CalendarLine> {
    val lines = mutableListOf<CalendarLine>()
    var month = first
    while (month <= last) {
        lines += CalendarLine.Month(month)
        val lead = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
        val cells: List<LocalDate?> = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week -> lines += CalendarLine.Week(month, week + List(7 - week.size) { null }) }
        month = month.plusMonths(1)
    }
    return lines
}

/**
 * Vague 2 D: the light blue sheet of the trips, the white cards, the days of the trip in light blue and
 * the first and last days in dark blue.
 */
private val Cream = TripPathColors.Sky
private val Ink = Fam.Ink
private val InRange = Fam.TripSky
private val Ends = Fam.Ink
private val FieldEdge = Fam.Ink
private val SaveDisabled = Fam.Edge

private val headerDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.FRANCE)
private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
private val spokenDay = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)

/**
 * « Dates du voyage » (fiche F4): the whole screen, the months one under the other, the trip from the
 * start to the end highlighted. Days before today are pale and cannot be touched (retour du 25/11 soir).
 */
@Composable
fun TripDatesDialog(
    start: LocalDate?,
    end: LocalDate?,
    onSave: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
    /** Only the end is chosen, between the day after [start] and [latest] (« Départ » of a destination, fiche F5). */
    fixedStart: Boolean = false,
    latest: LocalDate? = null,
    title: String? = null,
) {
    // E-63: the dialog draws under the system bars and keeps its own margins, else on an edge-to-edge
    // phone the bottom bar went under the gesture bar and « Enregistrer » could not be seen.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        TripDatesScreen(start, end, onSave, onDismiss, fixedStart, latest, title)
    }
}

/** Stateless but for the days being chosen. */
@Composable
fun TripDatesScreen(
    start: LocalDate?,
    end: LocalDate?,
    onSave: (LocalDate, LocalDate) -> Unit,
    onBack: () -> Unit,
    fixedStart: Boolean = false,
    latest: LocalDate? = null,
    title: String? = null,
) {
    var range by rememberSaveable(stateSaver = DateRangeSaver) { mutableStateOf(DateRange(start, end)) }
    val today = remember { familyToday() }
    // Retour du 25/11 soir : no day before today; a trip already dated in the past keeps its own days.
    val earliest = firstPickableDay(start, today)
    val opensOn = YearMonth.from(start ?: today)
    val first = YearMonth.from(earliest)
    val last = maxOf(YearMonth.from(today).plusMonths(DATES_MONTHS_AHEAD), YearMonth.from(end ?: opensOn))
    val lines = remember(first, last) { calendarLines(first, last) }
    // Retour du 25/11 soir : touching the last day saves and closes, after a short look at the band.
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(closing, range) {
        val chosenStart = range.start
        val chosenEnd = range.end
        if (closing && chosenStart != null && chosenEnd != null) {
            delay(AUTO_CLOSE_MS)
            onSave(chosenStart, chosenEnd)
        }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = lines.indexOf(CalendarLine.Month(opensOn)).coerceAtLeast(0))
    Surface(Modifier.fillMaxSize(), color = Cream, contentColor = Ink) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.shadow(4.dp).background(Cream).statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(shape = CircleShape, color = Color.White, contentColor = Ink, shadowElevation = 2.dp) { BackButton(onClick = onBack) }
                    Text(
                        title ?: stringResource(R.string.trip_dates_title),
                        fontFamily = titleFontFamily,
                        fontSize = FamSize.Large,
                        fontWeight = FontWeight.Bold,
                        // 2 lines: beside Back and « Enregistrer » it read « Dates du vo… » at 100 % (AUDIT-25, VOA-16).
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    // « Enregistrer » at the top (retour du 25/11 soir): at the bottom it went under the
                    // gesture bar on some phones, and the dates could not be saved.
                    val chosenStart = range.start
                    val chosenEnd = range.end
                    Button(
                        onClick = { if (chosenStart != null && chosenEnd != null) onSave(chosenStart, chosenEnd) },
                        enabled = range.complete && !closing,
                        shape = FamRadius.Circle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Ink,
                            contentColor = Color.White,
                            disabledContainerColor = SaveDisabled,
                            disabledContentColor = Color.White,
                        ),
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.trip_dates_save), fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold) }
                }
                // Vague 2 D: « Départ » and « Retour » as two fields on a white card, the nights always under them.
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(FamRadius.LargeShape).background(Color.White).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeaderDay(stringResource(if (fixedStart) R.string.destination_arrival else R.string.trip_dates_start), range.start, Modifier.weight(1f))
                        HeaderDay(stringResource(if (fixedStart) R.string.trip_dates_leave else R.string.trip_dates_end), range.end, Modifier.weight(1f))
                    }
                    val nights = range.nights
                    Text(
                        when {
                            nights == null && range.start == null -> stringResource(R.string.trip_dates_pick_start)
                            nights == null -> stringResource(R.string.trip_dates_pick_end)
                            nights == 0L -> stringResource(R.string.trip_dates_single_day)
                            else -> pluralStringResource(R.plurals.trip_dates_nights, nights.toInt(), nights.toInt())
                        },
                        fontSize = FamSize.Text,
                        fontWeight = FontWeight.Bold,
                        color = Ink.copy(alpha = 0.8f),
                        modifier = Modifier.padding(start = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(36.dp).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                    DayOfWeek.entries.forEach { day ->
                        Text(
                            day.getDisplayName(TextStyle.NARROW, Locale.FRANCE),
                            fontSize = FamSize.Text,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = Ink.copy(alpha = 0.75f),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(FamRadius.LargeShape).background(Color.White),
                state = listState,
            ) {
                items(lines, key = { line -> line.key() }) { line ->
                    when (line) {
                        is CalendarLine.Month -> Text(
                            line.month.format(monthName),
                            fontFamily = titleFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 18.dp, top = 20.dp, bottom = 6.dp).semantics { heading() },
                        )
                        is CalendarLine.Week -> Row(Modifier.fillMaxWidth()) {
                            line.days.forEach { day ->
                                Box(Modifier.weight(1f).height(56.dp)) {
                                    if (day != null) {
                                        val fixed = range.start
                                        val open = day >= earliest && (!fixedStart || (fixed != null && day > fixed && (latest == null || day <= latest)))
                                        DayCell(day, range, past = day < today || !open, enabled = open, onPick = {
                                            range = if (fixedStart) DateRange(fixed, day) else pickDay(range, day)
                                            if (range.complete) closing = true
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // The bar of the bottom (E-63): fixed above the calendar that scrolls, out of the gesture bar.
            Column(Modifier.fillMaxWidth().shadow(4.dp).background(Cream).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { closing = false; range = DateRange(null, null) },
                        enabled = range.start != null && !fixedStart,
                        modifier = Modifier.heightIn(min = 56.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = Fam.Ink),
                    ) {
                        Text(stringResource(R.string.trip_dates_clear), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, textDecoration = TextDecoration.Underline)
                    }
                }
            }
        }
    }
}

private fun CalendarLine.key(): String = when (this) {
    is CalendarLine.Month -> "m$month"
    is CalendarLine.Week -> "w$month-${days.firstNotNullOf { it }}"
}

@Composable
private fun HeaderDay(label: String, day: LocalDate?, modifier: Modifier) {
    // A field to read (vague 2 D), not to type: the day is chosen on the calendar under it.
    Column(
        modifier
            .heightIn(min = 56.dp)
            .border(1.5.dp, FieldEdge, FamRadius.CardShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Ink.copy(alpha = 0.7f))
        Text(
            day?.format(headerDate) ?: stringResource(R.string.trip_dates_none),
            fontSize = FamSize.Body,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A day of 56 high: dark round at the start and the end, the sand band between, paler in the past. */
@Composable
private fun DayCell(day: LocalDate, range: DateRange, past: Boolean, enabled: Boolean, onPick: () -> Unit) {
    val start = range.start
    val end = range.end
    val isStart = day == start
    val isEnd = day == end
    val inside = start != null && end != null && day > start && day < end
    val spoken = day.format(spokenDay)
    val described = when {
        isStart && isEnd -> stringResource(R.string.trip_dates_day_only, spoken)
        isStart -> stringResource(R.string.trip_dates_day_start, spoken)
        isEnd -> stringResource(R.string.trip_dates_day_end, spoken)
        inside -> stringResource(R.string.trip_dates_day_in, spoken)
        else -> spoken
    }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(enabled = enabled, role = Role.Button, onClick = onPick)
            .semantics(mergeDescendants = true) { contentDescription = described },
        contentAlignment = Alignment.Center,
    ) {
        // The band of the trip goes under the rounds, from the middle of the start to the middle of the end.
        val band = start != null && end != null && start != end && (inside || isStart || isEnd)
        if (band) {
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(if (isStart) Color.Transparent else InRange))
                Box(Modifier.weight(1f).fillMaxHeight().background(if (isEnd) Color.Transparent else InRange))
            }
        }
        if (isStart || isEnd) Box(Modifier.size(44.dp).background(Ends, CircleShape))
        Text(
            day.dayOfMonth.toString(),
            fontSize = FamSize.Lead,
            fontWeight = FontWeight.ExtraBold,
            color = when {
                isStart || isEnd -> Color.White
                past -> Fam.InkSoft
                else -> Ink
            },
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

private val DateRangeSaver = androidx.compose.runtime.saveable.listSaver<DateRange, String?>(
    save = { listOf(it.start?.toString(), it.end?.toString()) },
    restore = { DateRange(it[0]?.let(LocalDate::parse), it[1]?.let(LocalDate::parse)) },
)
