package fr.familia.app.feature.trips.trace

import fr.familia.app.core.theme.FamEmoji
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.SharedTrace
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.feature.trips.detail.KindRound
import fr.familia.app.core.ui.animationsOff
import java.time.LocalDate
import java.time.LocalTime

private val Ink = Fam.TripNavy
private val InkSoft = Fam.InkSoft
private val Line = Fam.Line
private val PinBack = Fam.TripSky
private val Running = Fam.Eco
private val RunningBand = Fam.EcoPale
private val RunningInk = Fam.Eco
private val ArrivedBack = Fam.SuccessPale
private val ArrivedInk = Fam.Success
private val ButtonDark = Fam.TripNavy

/** A place of today in the card « Aujourd'hui » (maquette A): its kind, name, hour or « Bien arrivé ». */
data class TodayPlace(val id: String, val kind: TripPlaceKind, val name: String, val time: LocalTime?, val arrived: Boolean)

/** The switch « Tracer ma journée »: null when not offered (a child, a follower, outside the days). */
class TraceSwitch(
    /** The trace of this trip and day that runs on this phone, or null: off. */
    val live: TraceLive?,
    val onToggle: (Boolean) -> Unit,
    /** A trace of today is kept on this phone: « Mon tracé du jour » under the switch. */
    val traced: Boolean = false,
    /** Opens « Mon tracé » of today (écran E). */
    val onOpen: () -> Unit = {},
)

/** What the card « Aujourd'hui » shows (récit 151, maquette écrans A and D). */
class TodayCardContent(
    val date: LocalDate,
    val place: String?,
    val trace: TraceSwitch?,
    val places: List<TodayPlace>,
    val onOpenPlace: (String) -> Unit,
    /** Lot 3 (DESIGN-1): the traces shared today, a map with a line per person. */
    val shared: List<SharedTrace> = emptyList(),
    val sharedColors: Map<String, Int> = emptyMap(),
    val member: (String) -> Member? = { null },
)

/**
 * The card « Aujourd'hui · mer. 13 avril · La Plage » of the page of a trip, for those who go,
 * during the trip: « Tracer ma journée » at its head (adults), then the places of the day.
 */
@Composable
fun TodayCard(content: TodayCardContent, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.trace_today_title, frenchDate(content.date, "EEE d MMMM")),
                fontSize = FamSize.Text,
                fontWeight = FontWeight.ExtraBold,
                color = Ink,
                modifier = Modifier.semantics { heading() },
            )
            content.place?.let {
                Text(
                    " · $it",
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    color = InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        content.trace?.let { trace ->
            TraceRow(trace)
            if (trace.live == null && trace.traced) SeeTraceRow(trace.onOpen)
        }
        if (content.shared.isNotEmpty()) {
            if (content.trace != null) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Line))
            TodayTraces(content.shared, content.sharedColors, content.member)
        }
        content.places.forEachIndexed { i, place ->
            if (i > 0 || content.trace != null || content.shared.isNotEmpty()) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Line))
            PlaceRow(place) { content.onOpenPlace(place.id) }
        }
        if (content.places.isNotEmpty() || content.trace != null || content.shared.isNotEmpty()) Spacer(Modifier.size(4.dp))
    }
}

/**
 * Écran A (off): the whole line is the switch, 56 dp. Écran D (« Trace en cours », the point
 * pulsing): the line opens « Mon tracé » of the moment, the switch at its end stops the trace.
 */
@Composable
internal fun TraceRow(trace: TraceSwitch) {
    val on = trace.live != null
    val label = stringResource(R.string.trace_switch_label)
    val state = stringResource(if (on) R.string.trace_switch_on else R.string.trace_switch_off)
    val see = stringResource(R.string.trace_notification_see)
    val running = stringResource(R.string.trace_running_title)
    // Starting and stopping the trace vibrate, as the other gestures that count (audit design du 11/12).
    val tick = rememberTick()
    val toggle: (Boolean) -> Unit = { value ->
        tick()
        trace.onToggle(value)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (on) RunningBand else Color.Transparent)
            .heightIn(min = 64.dp)
            .then(
                if (on) {
                    Modifier.clickable(role = Role.Button, onClickLabel = see, onClick = trace.onOpen)
                } else {
                    Modifier
                        .toggleable(value = false, role = Role.Switch, onValueChange = toggle)
                        .semantics(mergeDescendants = true) {
                            contentDescription = label
                            stateDescription = state
                        }
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (on) PulsingDot() else {
            Box(Modifier.size(36.dp).clip(CircleShape).background(PinBack), contentAlignment = Alignment.Center) {
                Text("📍", fontSize = FamSize.Body, modifier = Modifier.clearAndSetSemantics {})
            }
        }
        Column(Modifier.weight(1f).then(if (on) Modifier.semantics(mergeDescendants = true) { contentDescription = running } else Modifier.clearAndSetSemantics {})) {
            Text(
                if (on) running else label,
                fontSize = FamSize.Text,
                fontWeight = FontWeight.ExtraBold,
                color = if (on) RunningInk else Ink,
            )
            val live = trace.live
            Text(
                if (live != null) {
                    stringResource(R.string.trace_running_subtitle, DayTrace.timeLabel(live.startMinute), DayTrace.kmLabel(live.km))
                } else {
                    stringResource(R.string.trace_switch_subtitle)
                },
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = if (on) RunningInk else InkSoft,
            )
        }
        // Off, 48 dp inside a line that answers the touch; on, the switch alone stops the trace (56 dp).
        Box(
            Modifier
                .size(if (on) 56.dp else 48.dp)
                .then(
                    if (on) {
                        Modifier
                            .toggleable(value = true, role = Role.Switch, onValueChange = toggle)
                            .semantics {
                                contentDescription = label
                                stateDescription = state
                            }
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Switch(
                checked = on,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Running,
                    checkedThumbColor = Color.White,
                    uncheckedTrackColor = Line,
                    uncheckedBorderColor = Line,
                    uncheckedThumbColor = Color.White,
                ),
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/** « 🗺 Mon tracé du jour », under the switch once the trace of today has stopped. */
@Composable
private fun SeeTraceRow(onOpen: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Line))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.trace_see_today), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Fam.TripBlue, modifier = Modifier.weight(1f))
        Text("›", fontSize = FamSize.Figure, fontWeight = FontWeight.Bold, color = InkSoft, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** The green point of écran D, that pulses (still when the animations are off). */
@Composable
private fun PulsingDot() {
    val still = animationsOff(LocalContext.current)
    val pulse = if (still) 1f else {
        val transition = rememberInfiniteTransition(label = "trace")
        val value by transition.animateFloat(1f, 1.35f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
        value
    }
    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(28.dp).scale(pulse).clip(CircleShape).background(RunningBand).border(2.dp, Running.copy(alpha = 0.35f), CircleShape))
        Box(Modifier.size(14.dp).clip(CircleShape).background(Running))
    }
}

/** A place of the day: its round, its name, its hour, or « ✓ Bien arrivé » for the accommodation reached. */
@Composable
private fun PlaceRow(place: TodayPlace, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KindRound(place.kind)
        Text(place.name, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        when {
            place.arrived -> Text(
                stringResource(R.string.trace_today_arrived),
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = ArrivedInk,
                modifier = Modifier.clip(FamRadius.Circle).background(ArrivedBack).padding(horizontal = 10.dp, vertical = 4.dp),
            )
            place.time != null -> Text(DayTrace.timeLabel(place.time.hour * 60 + place.time.minute), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = InkSoft)
        }
    }
}

/**
 * Écran B, « Tracer ta journée », shown once before the window of Android; [exact]: « Approximative »
 * was chosen, the sheet says once why the exact position is needed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraceExplainSheet(exact: Boolean, onAllow: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("📍", fontSize = FamEmoji.Row, modifier = Modifier.clearAndSetSemantics {})
            Text(
                stringResource(if (exact) R.string.trace_exact_title else R.string.trace_explain_title),
                fontFamily = titleFontFamily,
                fontSize = FamSize.Large,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.semantics { heading() },
            )
            val lines = if (exact) {
                listOf(R.string.trace_exact_line1, R.string.trace_exact_line2)
            } else {
                listOf(R.string.trace_explain_line1, R.string.trace_explain_line2, R.string.trace_explain_line3)
            }
            lines.forEach { Text(stringResource(it), fontSize = FamSize.Body, fontWeight = FontWeight.SemiBold, color = Ink, lineHeight = 23.sp) }
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(FamRadius.Circle)
                    .background(ButtonDark)
                    .clickable(role = Role.Button, onClick = onAllow),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.trace_explain_allow), fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(FamRadius.Circle).clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.trace_explain_later), fontSize = FamSize.Text, fontWeight = FontWeight.Bold, color = Ink)
            }
            Spacer(Modifier.width(1.dp))
        }
    }
}
