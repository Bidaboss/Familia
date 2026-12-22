package fr.familia.app.feature.trips.trace

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.feature.trips.map.projectStreets
import fr.familia.app.feature.trips.map.streetsFrame
import fr.familia.app.feature.trips.map.streetsUrl

/** The size of the image of the streets under a trace (4:3), in points of the map. */
private const val MAP_W = 640
private const val MAP_H = 480

/** A day keeps a street or two in view: at least about 500 m around the line. */
private const val TRACE_MIN_SPAN = 0.005

/** One line of a map of traces: its points and its colour (one per person in the story, écran G). */
class TraceLine(val points: List<Pair<Double, Double>>, val color: Color)

/**
 * The map of a trace (écrans E, F, G): the streets of Mapbox under the line when the APK has its
 * token (only « APK de publication »), a plain sky-blue ground otherwise; the line bordered with
 * white, the start in green, the end in a dark square, the steps numbered. The map is read by
 * TalkBack from the figures and the list beside it, so it says nothing itself. When the streets do
 * not load, the line stays on the plain ground and the common error says it under the map, with
 * « Réessayer » (audit design du 11/12).
 */
@Composable
fun TraceMap(
    lines: List<TraceLine>,
    steps: List<Pair<Double, Double>>,
    token: String,
    modifier: Modifier = Modifier,
    showEnds: Boolean = true,
) {
    val all = remember(lines, steps) { (lines.flatMap { it.points } + steps).map { GeoPoint(it.first, it.second) } }
    val frame = remember(all) { streetsFrame(all, MAP_W, MAP_H, minSpanDegrees = TRACE_MIN_SPAN) }
    var attempt by remember(frame) { mutableIntStateOf(0) }
    var failed by remember(frame) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(MAP_W.toFloat() / MAP_H).background(Fam.TripSky).clearAndSetSemantics {}) {
            if (frame != null && token.isNotBlank()) {
                key(attempt) {
                    AsyncImage(
                        model = streetsUrl(frame, token, MAP_W, MAP_H),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                        onSuccess = { failed = false },
                        onError = { failed = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            if (frame == null) return@Box
            val projected = remember(lines, frame) { lines.map { line -> projectStreets(line.points.map { GeoPoint(it.first, it.second) }, frame, MAP_W, MAP_H) } }
            val stepsAt = remember(steps, frame) { projectStreets(steps.map { GeoPoint(it.first, it.second) }, frame, MAP_W, MAP_H) }
            Canvas(Modifier.fillMaxSize()) {
                projected.forEachIndexed { k, points ->
                    if (points.size < 2) return@forEachIndexed
                    val path = Path()
                    points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x * size.width, p.y * size.height) else path.lineTo(p.x * size.width, p.y * size.height) }
                    drawPath(path, Color.White, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, lines[k].color, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (showEnds) projected.forEach { points ->
                    val first = points.firstOrNull() ?: return@forEach
                    val last = points.last()
                    drawCircle(Color.White, 8.dp.toPx(), Offset(first.x * size.width, first.y * size.height))
                    drawCircle(Fam.Eco, 6.dp.toPx(), Offset(first.x * size.width, first.y * size.height))
                    val s = 7.dp.toPx()
                    drawRect(Color.White, Offset(last.x * size.width - s - 2.dp.toPx(), last.y * size.height - s - 2.dp.toPx()), androidx.compose.ui.geometry.Size((s + 2.dp.toPx()) * 2, (s + 2.dp.toPx()) * 2))
                    drawRect(Fam.TripNavy, Offset(last.x * size.width - s, last.y * size.height - s), androidx.compose.ui.geometry.Size(s * 2, s * 2))
                }
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                stepsAt.forEachIndexed { i, p ->
                    Box(
                        Modifier
                            .offset(x = maxWidth * p.x - 13.dp, y = maxHeight * p.y - 13.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.5.dp, Fam.TripBlue, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        // A drawn mark of the map (the list says the steps): its number keeps the size of its round.
                        // Its line too: the line height of the theme grows with the text and pushed the number out.
                        val size = with(LocalDensity.current) { 14.dp.toSp() }
                        Text("${i + 1}", fontSize = size, lineHeight = size * 1.2f, fontWeight = FontWeight.ExtraBold, color = Fam.TripNavy)
                    }
                }
            }
        }
        if (failed) {
            ErrorState(
                onRetry = { failed = false; attempt++ },
                inCard = true,
                title = stringResource(R.string.trace_map_not_loaded_title),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
