package fr.familia.app.feature.trips.detail

import androidx.compose.ui.geometry.Rect
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inRunningFont
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.TripLandscape
import java.time.LocalDate

/** How a stop is drawn: done or today in black, the chosen one in yellow, the days to come dotted. */
private enum class StopLook { Passed, Chosen, ToCome }

/**
 * The landscape of the maquette R6, with the path through the shown days ([TripDays.window]) and a
 * label beside the chosen one. Decorative for TalkBack: the strip above says the same.
 */
@Composable
fun TripPathIllustration(
    days: List<LocalDate>,
    chosen: LocalDate,
    today: LocalDate,
    label: String?,
    modifier: Modifier = Modifier,
    landscape: TripLandscape = TripLandscape.Dunes,
) {
    val palette = landscape.palette
    val measurer = rememberTextMeasurer()
    val chosenIndex = days.indexOf(chosen).coerceAtLeast(0)
    val shown = TripDays.window(days.size, chosenIndex)
    val numberStyle = TextStyle(color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold).inRunningFont()
    val labelStyle = TextStyle(color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Bold).inRunningFont()
    Canvas(modifier.fillMaxWidth().height(300.dp).clearAndSetSemantics { }) {
        val sx = size.width / 390f
        val sy = size.height / 420f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        // The sky, the sun, the three layers and the decor of the landscape of the trip (récit 81).
        drawLandscape(landscape)

        val road = Path().apply {
            // « M60 400 C150 370 300 360 280 300 S80 270 110 220 S290 190 300 150 », the S made explicit.
            to(p(60f, 400f))
            curve(p(150f, 370f), p(300f, 360f), p(280f, 300f))
            curve(p(260f, 240f), p(80f, 270f), p(110f, 220f))
            curve(p(140f, 170f), p(290f, 190f), p(300f, 150f))
        }
        drawPath(road, palette.road, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))
        drawPath(
            road,
            palette.dash,
            style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 8.dp.toPx()))),
        )

        val measure = PathMeasure().apply { setPath(road, false) }
        val count = shown.count()
        var chosenAt: Offset? = null
        val stops = mutableListOf<Offset>()
        shown.forEachIndexed { position, dayIndex ->
            val fraction = if (count == 1) 0.5f else position.toFloat() / (count - 1)
            val at = measure.getPosition(measure.length * fraction)
            stops += at
            val day = days[dayIndex]
            val look = when {
                day == chosen -> StopLook.Chosen
                day.isAfter(today) -> StopLook.ToCome
                else -> StopLook.Passed
            }
            if (look == StopLook.Chosen) chosenAt = at
            drawStop(at, look, "${dayIndex + 1}", measurer, numberStyle)
        }
        val at = chosenAt
        if (label != null && at != null) drawLabel(at, stops, label, measurer, labelStyle)
    }
}

private fun Path.to(o: Offset) = moveTo(o.x, o.y)

private fun Path.curve(a: Offset, b: Offset, c: Offset) = cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)

private fun DrawScope.drawStop(at: Offset, look: StopLook, number: String, measurer: androidx.compose.ui.text.TextMeasurer, style: TextStyle) {
    val ink = TripPathColors.Ink
    val textColor = when (look) {
        StopLook.Passed -> Color.White
        StopLook.Chosen, StopLook.ToCome -> ink
    }
    when (look) {
        StopLook.Passed -> drawCircle(ink, 18.dp.toPx(), at)
        StopLook.Chosen -> {
            drawCircle(TripPathColors.Sun, 22.dp.toPx(), at)
            drawCircle(ink, 22.dp.toPx(), at, style = Stroke(4.dp.toPx()))
        }
        StopLook.ToCome -> {
            drawCircle(Color.White, 18.dp.toPx(), at)
            drawCircle(ink, 18.dp.toPx(), at, style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
        }
    }
    val text = measurer.measure(number, style.copy(color = textColor, textAlign = TextAlign.Center))
    drawText(text, topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f))
}

/**
 * A black pill beside the chosen stop: on its right when it fits, else on its left, else under or over
 * it, on 2 lines at most; never on a stop (VOA-103, AUDIT-36: at 200 % it hid the stop of the day).
 */
private fun DrawScope.drawLabel(at: Offset, stops: List<Offset>, label: String, measurer: androidx.compose.ui.text.TextMeasurer, style: TextStyle) {
    val pad = 12.dp.toPx()
    val gap = 30.dp.toPx()
    val edge = 8.dp.toPx()
    val round = 24.dp.toPx()
    fun measured(room: Float, lines: Int) = measurer.measure(
        label, style, overflow = TextOverflow.Ellipsis, maxLines = lines,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = (room - 2 * pad).toInt().coerceAtLeast(1)),
    )
    fun boxOf(text: androidx.compose.ui.text.TextLayoutResult) =
        Size(text.size.width + 2 * pad, 32.dp.toPx().coerceAtLeast(text.size.height + 8.dp.toPx()))
    val across = size.width
    val toRight = across - edge - (at.x + gap)
    val toLeft = at.x - gap - edge
    val places = buildList {
        for (lines in 1..2) {
            measured(toRight, lines).let { add(it to Offset(at.x + gap, at.y - boxOf(it).height / 2f)) }
            measured(toLeft, lines).let { add(it to Offset(at.x - gap - boxOf(it).width, at.y - boxOf(it).height / 2f)) }
        }
        // Under or over the stop, wide then narrower: the next stops stay free.
        for (share in listOf(1f, 0.7f, 0.55f)) {
            val text = measured((across - 2 * edge) * share, 2)
            val box = boxOf(text)
            val left = (at.x - box.width / 2f).coerceIn(edge, (across - edge - box.width).coerceAtLeast(edge))
            add(text to Offset(left, at.y + round + 4.dp.toPx()))
            add(text to Offset(left, at.y - round - 4.dp.toPx() - box.height))
        }
    }
    // The first place where the whole label shows, inside the drawing and off every stop.
    val (text, topLeft) = places.minBy { (text, corner) ->
        labelFaults(Rect(corner, boxOf(text)), stops, round, size, cut = text.hasVisualOverflow)
    }
    val box = boxOf(text)
    drawRoundRect(TripPathColors.Ink, topLeft, box, CornerRadius(minOf(box.height / 2f, 18.dp.toPx())))
    drawText(text, topLeft = Offset(topLeft.x + pad, topLeft.y + (box.height - text.size.height) / 2f))
}

/** How bad a place is for the label: out of the drawing first, then on a stop, then its words cut. 0: good. */
internal fun labelFaults(box: Rect, stops: List<Offset>, round: Float, canvas: Size, cut: Boolean): Int {
    val outside = box.left < 0f || box.top < 0f || box.right > canvas.width || box.bottom > canvas.height
    val covered = stops.count { stop ->
        val dx = stop.x - stop.x.coerceIn(box.left, box.right)
        val dy = stop.y - stop.y.coerceIn(box.top, box.bottom)
        dx * dx + dy * dy < round * round
    }
    return (if (outside) 100 else 0) + covered * 10 + (if (cut) 1 else 0)
}
