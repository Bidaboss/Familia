package fr.familia.app.feature.trips.trace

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.SharedStop
import fr.familia.app.core.data.SharedTrace
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.place.AndroidPlaceLocator
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.UndoQueue
import fr.familia.app.core.ui.VERY_LARGE_TEXT_SCALE
import fr.familia.app.core.ui.frenchDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Ink = Fam.TripNavy
private val InkSoft = Fam.InkSoft

/** A named point of the evening: the start, a step or the end, and whether it is a place of the trip (✓). */
data class TraceName(val name: String, val known: Boolean)

/**
 * « Mon tracé · jour 3 » (récit 151, écran E), and « Partager mon tracé » (écran F). The points come
 * from the phone for a trace of this phone, from the server otherwise (another phone, a reinstall).
 */
@Composable
fun TraceRoute(container: AppContainer?, currentMember: Member, tripId: String, day: LocalDate, onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = container?.dayTraceRepository
    val familyId = container?.openFamilyId ?: FamilyRoot.ROOT_FAMILY
    val trip by remember(container, tripId) { container?.tripRepository?.observeTrip(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(null) } ?: flowOf(null) }
        .collectAsStateWithLifecycle(null)
    val places by remember(container, tripId) {
        container?.tripPlaceRepository?.observePlaces(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val sharedAll by remember(repository, tripId) {
        repository?.observeShared(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val running by TraceRunning.state.collectAsStateWithLifecycle()
    val live = running?.takeIf { it.tripId == tripId && it.day == day }
    // The points: those of this phone (they move while it runs), else those sent from another phone.
    var deleted by remember { mutableStateOf(false) }
    var points by remember { mutableStateOf<List<TracePoint>?>(null) }
    LaunchedEffect(live?.km, deleted) {
        if (deleted) {
            points = emptyList()
            return@LaunchedEffect
        }
        val store = TraceStore(context)
        val local = withContext(Dispatchers.IO) { store.points(familyId, tripId, day, currentMember.id) }
        points = local.ifEmpty {
            try {
                repository?.load(tripId, currentMember.id, day).orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
    val summary = remember(points) { points?.let { TraceSteps.summary(it) } }
    val line = remember(points) { TraceSteps.sharedLine(points.orEmpty()) }
    val names = rememberTraceNames(summary, places)
    val shared = sharedAll.firstOrNull { it.memberId == currentMember.id && it.day == day }
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    // VOB-33: taken back on the screen at once, from the family once « Annuler » is no longer offered.
    var unshared by remember { mutableStateOf(false) }
    val takenBack = remember(tripId, day) { UndoQueue<LocalDate>(scope, onFailure = { unshared = false; failed = true }) }
    DisposableEffect(takenBack) { onDispose { takenBack.flush() } }
    val t = trip
    val dayNumber = if (t != null) ChronoUnit.DAYS.between(t.startDate, day).toInt() + 1 else null
    val stay = places.firstOrNull { it.kind == TripPlaceKind.Lodging && it.checkIn != null && it.checkOut != null && !day.isBefore(it.checkIn) && day.isBefore(it.checkOut) }

    fun doShare() {
        val s = summary ?: return
        val all = points ?: return
        busy = true
        failed = false
        // Shared again while « Annuler » is still offered: the copy sent must not go after.
        takenBack.undo(day)
        unshared = false
        scope.launch {
            val ok = runCatching {
                repository?.share(
                    tripId,
                    SharedTrace(
                        memberId = currentMember.id,
                        name = currentMember.firstName,
                        day = day,
                        line = TraceSteps.sharedLine(all),
                        km = s.km,
                        fromMinute = s.start.minute,
                        toMinute = s.end.minute,
                        stops = s.steps.mapIndexed { i, step -> SharedStop(names.steps.getOrNull(i)?.name.orEmpty(), step.lat, step.lng) },
                    ),
                )
            }.isSuccess
            busy = false
            failed = !ok
            if (ok) sharing = false
        }
    }

    TraceScreen(
        content = TraceContent(
            dayNumber = dayNumber,
            date = day,
            place = stay?.name,
            summary = summary,
            line = line,
            loading = points == null,
            names = names,
            shared = shared != null && !unshared,
            running = live != null,
            token = fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN,
            failed = failed,
        ),
        onBack = onBack,
        onShare = { sharing = true },
        onUnshare = {
            failed = false
            unshared = true
            takenBack.start(day) { repository?.unshare(tripId, currentMember.id, day) }
            AppMessages.say(context.getString(R.string.trace_unshared), context.getString(R.string.action_cancel)) {
                if (takenBack.undo(day)) unshared = false
            }
        },
        onDelete = {
            scope.launch {
                if (live != null) DayTraceService.stop(context)
                val ok = runCatching { repository?.delete(tripId, currentMember.id, day) }.isSuccess
                if (ok) {
                    withContext(Dispatchers.IO) { TraceStore(context).forget(familyId, tripId, day, currentMember.id) }
                    deleted = true
                    onBack()
                } else {
                    failed = true
                }
            }
        },
    )
    if (sharing && summary != null) {
        TraceShareSheet(
            dayNumber = dayNumber,
            date = day,
            place = stay?.name,
            summary = summary,
            line = line,
            followers = t?.readerIds?.size ?: 0,
            busy = busy,
            onShare = ::doShare,
            onDismiss = { sharing = false },
        )
    }
}

/** The names of the start, the steps and the end: a place of the trip nearby (✓), else what the phone finds there. */
class TraceNames(val start: TraceName?, val steps: List<TraceName?>, val end: TraceName?)

@Composable
private fun rememberTraceNames(summary: TraceSummary?, places: List<TripPlace>): TraceNames {
    val context = LocalContext.current
    val located = remember(places) { places.filter { it.lat != null && it.lng != null } }
    var names by remember { mutableStateOf(TraceNames(null, emptyList(), null)) }
    LaunchedEffect(summary, located) {
        val s = summary ?: return@LaunchedEffect
        val locator = AndroidPlaceLocator(context)
        suspend fun nameOf(lat: Double, lng: Double): TraceName? {
            val k = TraceSteps.nearest(lat, lng, located.map { it.lat!! to it.lng!! })
            if (k >= 0) return TraceName(located[k].name, known = true)
            val found = runCatching { withContext(Dispatchers.IO) { locator.addressOf(lat, lng) } }.getOrNull()
            return found?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }?.let { TraceName(it, known = false) }
        }
        val start = nameOf(s.start.lat, s.start.lng)
        val end = nameOf(s.end.lat, s.end.lng)
        names = TraceNames(start, s.steps.map { null }, end)
        val steps = s.steps.map { nameOf(it.lat, it.lng) }
        names = TraceNames(start, steps, end)
    }
    return names
}

class TraceContent(
    val dayNumber: Int?,
    val date: LocalDate,
    val place: String?,
    val summary: TraceSummary?,
    /** The line drawn: the points of the day, without their hours. */
    val line: List<Pair<Double, Double>>,
    val loading: Boolean,
    val names: TraceNames,
    val shared: Boolean,
    val running: Boolean,
    val token: String,
    val failed: Boolean,
)

/** Écran E: the map, three figures, the steps, « Partager mon tracé »; ⋯ « Retirer le partage » and « Supprimer mon tracé ». */
@Composable
fun TraceScreen(content: TraceContent, onBack: () -> Unit, onShare: () -> Unit, onUnshare: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Surface(color = Fam.TripSky, contentColor = Ink, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.trace_back), tint = Ink) }
                Text(
                    content.dayNumber?.let { stringResource(R.string.trace_screen_title_day, it) } ?: stringResource(R.string.trace_screen_title),
                    fontFamily = titleFontFamily,
                    fontSize = FamSize.Large,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                )
                Box {
                    RoundButton({ menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.trace_menu), tint = Ink) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (content.shared) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.trace_unshare), fontSize = FamSize.Body) },
                                onClick = { menu = false; onUnshare() },
                                modifier = Modifier.heightIn(min = 56.dp),
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.trace_delete), fontSize = FamSize.Body, color = Fam.Danger) },
                            onClick = { menu = false; confirm = true },
                            modifier = Modifier.heightIn(min = 56.dp),
                        )
                    }
                }
            }
            val date = frenchDate(content.date, "EEE d MMMM").replaceFirstChar { it.uppercase() }
            val privacy = stringResource(if (content.shared) R.string.trace_state_shared else R.string.trace_state_private)
            Text(
                listOfNotNull(date, content.place, privacy).joinToString(" · "),
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = if (content.shared) Fam.Eco else InkSoft,
                modifier = Modifier.padding(horizontal = 18.dp),
            )
            val summary = content.summary
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    content.loading -> Box(Modifier.fillMaxWidth().height(200.dp).clip(FamRadius.LargeShape).background(Fam.Skeleton))
                    summary == null -> Text(
                        stringResource(R.string.trace_empty),
                        fontSize = FamSize.Body,
                        fontWeight = FontWeight.SemiBold,
                        color = InkSoft,
                        modifier = Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(18.dp),
                    )
                    else -> {
                        Box(Modifier.clip(FamRadius.LargeShape).background(Color.White).padding(4.dp)) {
                            TraceMap(
                                lines = listOf(TraceLine(content.line, Fam.TripBlue)),
                                steps = summary.steps.map { it.lat to it.lng },
                                token = content.token,
                                modifier = Modifier.clip(FamRadius.CardShape),
                            )
                        }
                        Figures(summary)
                        StepsList(summary, content.names)
                    }
                }
                if (content.failed) Text(stringResource(R.string.trace_failed), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Fam.Danger)
            }
            if (summary != null) {
                if (content.shared) {
                    Text(
                        stringResource(R.string.trace_shared_done),
                        fontSize = FamSize.Text,
                        fontWeight = FontWeight.Bold,
                        color = Fam.Eco,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
                } else if (content.running) {
                    // The line still grows: it is shared once the trace has stopped (a copy, not kept up to date).
                    Text(
                        stringResource(R.string.trace_share_later),
                        fontSize = FamSize.Note,
                        fontWeight = FontWeight.Bold,
                        color = InkSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
                } else {
                    DarkButton(stringResource(R.string.trace_share_button), onShare, Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                }
            }
        }
    }
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.trace_delete_title),
            body = stringResource(R.string.trace_delete_text),
            confirm = stringResource(R.string.dialog_delete_trace),
            dismiss = stringResource(R.string.trace_delete_cancel),
            danger = true,
            onConfirm = { confirm = false; onDelete() },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(shape = CircleShape, color = Color.White, shadowElevation = 2.dp) {
        IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) { content() }
    }
}

@Composable
private fun DarkButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.Circle)
            .background(if (enabled) Fam.TripNavy else Fam.Edge)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold, color = Color.White)
    }
}

/** « 14,2 km parcourus », « 9 h 12 → 18 h 40 de trace », « 4 étapes ». */
@Composable
private fun Figures(summary: TraceSummary) {
    val km = "${DayTrace.kmLabel(summary.km)} km".unbroken()
    // The line may break after the arrow, never inside an hour (« 18 h » / « 40 »).
    val hours = "${DayTrace.timeLabel(summary.start.minute).unbroken()}\u00A0→ ${DayTrace.timeLabel(summary.end.minute).unbroken()}"
    val steps = pluralStringResource(R.plurals.trace_figure_steps, summary.steps.size)
    if (LocalDensity.current.fontScale >= VERY_LARGE_TEXT_SCALE) {
        // Very large text: one figure a line, or « parcourus » breaks in two (VOY-3).
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Figure(km, stringResource(R.string.trace_figure_km), Modifier.fillMaxWidth())
            Figure(hours, stringResource(R.string.trace_figure_hours), Modifier.fillMaxWidth())
            Figure("${summary.steps.size}", steps, Modifier.fillMaxWidth())
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Figure(km, stringResource(R.string.trace_figure_km), Modifier.weight(1f))
        Figure(hours, stringResource(R.string.trace_figure_hours), Modifier.weight(1.2f))
        Figure("${summary.steps.size}", steps, Modifier.weight(1f))
    }
}

private fun String.unbroken(): String = replace(' ', '\u00A0')

@Composable
private fun Figure(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(FamRadius.CardShape).background(Color.White).padding(vertical = 10.dp, horizontal = 6.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center)
        Text(label, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold, color = InkSoft, textAlign = TextAlign.Center)
    }
}

/** Départ, the numbered steps with their hours and the km since the one before, Arrivée. */
@Composable
private fun StepsList(summary: TraceSummary, names: TraceNames) {
    Column(Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White)) {
        StepLine(
            mark = { Box(Modifier.size(32.dp).clip(CircleShape).background(Fam.Eco), contentAlignment = Alignment.Center) { Text("▶", fontSize = FamSize.Note, color = Color.White) } },
            title = stringResource(R.string.trace_start, names.start?.name ?: "…"),
            known = names.start?.known == true,
            detail = DayTrace.timeLabel(summary.start.minute),
        )
        summary.steps.forEachIndexed { i, step ->
            val name = names.steps.getOrNull(i)
            StepLine(
                mark = {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Fam.TripSky), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Fam.TripBlue)
                    }
                },
                title = name?.name ?: stringResource(R.string.trace_step_unnamed, i + 1),
                known = name?.known == true,
                detail = stringResource(R.string.trace_step_detail, DayTrace.timeLabel(step.from), DayTrace.timeLabel(step.to), DayTrace.kmLabel(step.kmBefore)),
            )
        }
        StepLine(
            mark = { Box(Modifier.size(32.dp).clip(CircleShape).background(Fam.TripNavy), contentAlignment = Alignment.Center) { Box(Modifier.size(10.dp).background(Color.White)) } },
            title = stringResource(R.string.trace_end, names.end?.name ?: "…"),
            known = names.end?.known == true,
            detail = stringResource(R.string.trace_end_detail, DayTrace.timeLabel(summary.end.minute), DayTrace.kmLabel(summary.kmToEnd)),
        )
    }
}

@Composable
private fun StepLine(mark: @Composable () -> Unit, title: String, known: Boolean, detail: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.clearAndSetSemantics {}) { mark() }
        Column(Modifier.weight(1f)) {
            Text(if (known) "$title ✓" else title, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold, color = InkSoft)
        }
    }
}

/**
 * Écran F, « Partager ton tracé du jour 3 ? »: the preview, who sees it (no picker, as the story),
 * where it goes, and that the hour of each point is not shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraceShareSheet(
    dayNumber: Int?,
    date: LocalDate,
    place: String?,
    summary: TraceSummary,
    line: List<Pair<Double, Double>>,
    followers: Int,
    busy: Boolean,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                dayNumber?.let { stringResource(R.string.trace_share_title_day, it) } ?: stringResource(R.string.trace_share_title),
                fontFamily = titleFontFamily,
                fontSize = FamSize.Heading,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                Modifier.fillMaxWidth().clip(FamRadius.CardShape).background(Fam.TripSky).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.width(110.dp).clip(FamRadius.SmallShape)) {
                    TraceMap(listOf(TraceLine(line, Fam.TripBlue)), summary.steps.map { it.lat to it.lng }, token = "", showEnds = false)
                }
                Column {
                    Text(
                        "${DayTrace.kmLabel(summary.km)} km · " + pluralStringResource(R.plurals.trace_steps_count, summary.steps.size, summary.steps.size),
                        fontSize = FamSize.Text,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink,
                    )
                    Text(
                        listOfNotNull(frenchDate(date, "EEE d MMMM").replaceFirstChar { it.uppercase() }, place).joinToString(" · "),
                        fontSize = FamSize.Note,
                        fontWeight = FontWeight.SemiBold,
                        color = InkSoft,
                    )
                }
            }
            Text(pluralStringResource(R.plurals.trace_share_audience, followers, followers), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = InkSoft)
            Text(stringResource(R.string.trace_share_where), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = InkSoft)
            Text(stringResource(R.string.trace_share_hours), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = InkSoft)
            DarkButton(stringResource(if (busy) R.string.trace_share_busy else R.string.trace_share_button_plain), onShare, Modifier.padding(top = 4.dp), enabled = !busy)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(FamRadius.Circle).clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.trace_explain_later), fontSize = FamSize.Text, fontWeight = FontWeight.Bold, color = Ink)
            }
        }
    }
}
