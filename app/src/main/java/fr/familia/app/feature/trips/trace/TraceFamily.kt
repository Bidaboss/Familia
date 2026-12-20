package fr.familia.app.feature.trips.trace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.SharedTrace
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.MemberColors
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.memberColorIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/** The spare colours of a map of traces, after the member ones (SharedTraces.colorsOf): white borders keep each readable. */
private val PersonColors = listOf(Fam.TripBlue, Fam.Accent, Fam.Eco, Fam.Mention, Fam.Highlight, Fam.TripNavy)

/** The colour of a line of traces: a member colour (that of the fiche, 20/12), or else a spare one. */
fun traceColor(index: Int?): Color {
    val i = index ?: return PersonColors[0]
    return if (i < MemberColors.size) MemberColors[i.coerceAtLeast(0)] else PersonColors[(i - MemberColors.size) % PersonColors.size]
}

/** [SharedTraces.colorsOf] with the member colours of [members], read again when a colour changes. */
@Composable
fun rememberTraceColors(participantIds: List<String>, members: List<Member>): Map<String, Int> =
    remember(participantIds, members) {
        SharedTraces.colorsOf(participantIds, MemberColors.size) { id -> members.firstOrNull { it.id == id }?.let(::memberColorIndex) }
    }

/**
 * The traces shared of [tripId] for its followers (empty while none or without access): those of
 * [day] only, or every day when [day] is null (the whole route). One listener per trip and day,
 * shared by the screens (audit technique 11/12).
 */
@Composable
fun rememberSharedTraces(container: AppContainer?, tripId: String, day: LocalDate?): List<SharedTrace> {
    val repository = container?.dayTraceRepository
    val traces by remember(repository, tripId, day) {
        val source = if (day == null) repository?.observeShared(tripId) else repository?.observeSharedDay(tripId, day)
        source?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    return traces
}

/** The map of [traces], one line per person and day at their colour; the steps when only one is shown. */
@Composable
fun SharedTracesMap(traces: List<SharedTrace>, colors: Map<String, Int>, modifier: Modifier = Modifier, showSteps: Boolean = true) {
    val lines = remember(traces, colors) { traces.map { TraceLine(it.line, traceColor(colors[it.memberId])) } }
    val steps = remember(traces, showSteps) { if (showSteps && traces.size == 1) traces.single().stops.map { it.lat to it.lng } else emptyList() }
    TraceMap(lines, steps, token = BuildConfig.MAPBOX_PUBLIC_TOKEN, modifier = modifier, showEnds = traces.size == 1)
}

/** « ● (visage) Lou · 14,2 km »: who walked which line. */
@Composable
fun TraceLegend(
    rows: List<Pair<SharedTrace, Double>>,
    colors: Map<String, Int>,
    member: (String) -> Member?,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (trace, km) ->
            val who = member(trace.memberId)
            val name = who?.firstName ?: trace.name
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(traceColor(colors[trace.memberId])).clearAndSetSemantics {})
                if (who != null) Box(Modifier.clearAndSetSemantics {}) { MemberAvatar(who, size = 28.dp) }
                Text14(stringResource(R.string.trace_legend_row, name, DayTrace.kmLabel(km)), ink)
            }
        }
    }
}

@Composable
private fun Text14(text: String, color: Color, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(text, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/**
 * Écran G, the last image of the story of the day: the map, the km and hours, the steps as chips,
 * the faces; several travellers who shared = a line each at their colour, the legend of the names.
 */
@Composable
fun TraceStoryStage(traces: List<SharedTrace>, colors: Map<String, Int>, member: (String) -> Member?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 96.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        androidx.compose.material3.Text(
            stringResource(R.string.trace_story_title),
            fontFamily = titleFontFamily,
            fontSize = FamSize.Large,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.semantics { heading() },
        )
        Box(Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(4.dp)) {
            SharedTracesMap(traces, colors, Modifier.clip(FamRadius.CardShape))
        }
        val one = traces.singleOrNull()
        if (one != null) {
            Text14(
                "${DayTrace.kmLabel(one.km)} km · ${DayTrace.timeLabel(one.fromMinute)} → ${DayTrace.timeLabel(one.toMinute)}",
                Color.White,
            )
            if (one.stops.isNotEmpty()) StopChips(one)
        }
        TraceLegend(traces.map { it to it.km }, colors, member, Color.White)
    }
}

/** The steps of one trace as chips: « 1 · Le Phare ». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StopChips(trace: SharedTrace) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        trace.stops.forEachIndexed { i, stop ->
            val label = stop.name.ifBlank { stringResource(R.string.trace_step_unnamed, i + 1) }
            androidx.compose.material3.Text(
                "${i + 1} · $label",
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = Fam.TripNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(FamRadius.Circle).background(Color.White).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

/** The map of the shared traces of today in the card « Aujourd'hui » (DESIGN-1), its legend under it. */
@Composable
fun TodayTraces(traces: List<SharedTrace>, colors: Map<String, Int>, member: (String) -> Member?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.Text(
            pluralStringResource(R.plurals.trace_today_shared, traces.size, traces.size),
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            color = Fam.InkSoft,
        )
        Box(Modifier.fillMaxWidth().clip(FamRadius.CardShape)) { SharedTracesMap(traces, colors) }
        TraceLegend(traces.map { it to it.km }, colors, member, Fam.TripNavy)
    }
}

/**
 * DESIGN-2, the day after the return: the whole route made of the traces shared, a line per person
 * and day, above the film of the end. Nothing when nobody shared.
 */
@Composable
fun TripRouteCard(traces: List<SharedTrace>, participantIds: List<String>, member: (String) -> Member?, modifier: Modifier = Modifier) {
    val route = remember(traces) { SharedTraces.route(traces) }
    if (route.isEmpty()) return
    val colors = rememberTraceColors(participantIds, participantIds.mapNotNull(member))
    val total = remember(route) { SharedTraces.kmByPerson(route) }
    Column(
        modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.material3.Text(
            stringResource(R.string.trace_route_title),
            fontFamily = titleFontFamily,
            fontSize = FamSize.Figure,
            fontWeight = FontWeight.Bold,
            color = Fam.TripNavy,
            textAlign = TextAlign.Start,
            modifier = Modifier.semantics { heading() },
        )
        Box(Modifier.fillMaxWidth().clip(FamRadius.CardShape)) { SharedTracesMap(route, colors, showSteps = false) }
        TraceLegend(total, colors, member, Fam.TripNavy)
    }
}
