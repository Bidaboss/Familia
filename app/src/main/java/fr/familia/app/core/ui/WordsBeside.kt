package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A text of a line that must never break in the middle of a word: [text] drawn in [style], the very
 * style of its Text. With [whole], the text keeps its single line (a short title like « Mes envies »).
 */
@Immutable
data class KeptWords(val text: String, val style: TextStyle, val whole: Boolean = false)

/**
 * A text and what ends its line (buttons, a pill), side by side while the text keeps the room of its
 * longest word, measured in the style it is drawn in; otherwise [end] goes under the text, shifted by
 * [stackedIndent]. In large text ([isLargeText]) [end] always goes under. « Fami / lle » beside
 * « Renommer » and « Supprimer », « commenc / e » beside « 7/14 nuits » (audit design 19/12, AUDIT-1).
 *
 * [words] are the texts of [start] that must stay whole; [lead] is the room [start] takes before them
 * on its line (a dot, an avatar and their gap). [end] is laid as a row, its items wrap under each other
 * when even the whole width is too narrow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordsBeside(
    words: List<KeptWords>,
    modifier: Modifier = Modifier,
    lead: Dp = 0.dp,
    gap: Dp = 8.dp,
    stackedIndent: Dp = 0.dp,
    stackedGap: Dp = 0.dp,
    start: @Composable () -> Unit,
    end: @Composable FlowRowScope.() -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val longest = words.maxOfOrNull { longestUnbreakable(measurer, it) } ?: 0
    val stackAlways = isLargeText()
    Layout(
        content = {
            Box { start() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), content = end)
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val startPart = measurables[0]
        val endPart = measurables[1]
        val gapPx = gap.roundToPx()
        val endWidth = endPart.maxIntrinsicWidth(Constraints.Infinity)
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            startPart.maxIntrinsicWidth(Constraints.Infinity) + gapPx + endWidth
        }
        val room = width - lead.roundToPx() - (if (endWidth > 0) endWidth + gapPx else 0)
        val beside = endWidth == 0 || (!stackAlways && room >= longest)
        if (beside) {
            val endPlaced = endPart.measure(Constraints(maxWidth = endWidth.coerceAtMost(width)))
            val startWidth = (width - (if (endPlaced.width > 0) endPlaced.width + gapPx else 0)).coerceAtLeast(0)
            val startPlaced = startPart.measure(Constraints(minWidth = startWidth, maxWidth = startWidth))
            val height = maxOf(startPlaced.height, endPlaced.height, constraints.minHeight)
            layout(width, height) {
                startPlaced.place(0, (height - startPlaced.height) / 2)
                endPlaced.place(width - endPlaced.width, (height - endPlaced.height) / 2)
            }
        } else {
            val startPlaced = startPart.measure(Constraints(minWidth = width, maxWidth = width))
            val indent = stackedIndent.roundToPx().coerceIn(0, width)
            val endPlaced = endPart.measure(Constraints(maxWidth = width - indent))
            val between = stackedGap.roundToPx()
            val height = maxOf(startPlaced.height + between + endPlaced.height, constraints.minHeight)
            layout(width, height) {
                startPlaced.place(0, 0)
                endPlaced.place(indent, startPlaced.height + between)
            }
        }
    }
}

/** The width of the longest piece of [kept] that a line cannot break: a word (its no-break spaces kept), or the whole text. */
private fun longestUnbreakable(measurer: TextMeasurer, kept: KeptWords): Int {
    val pieces = if (kept.whole) listOf(kept.text) else kept.text.split(' ', '\n').filter { it.isNotEmpty() }
    return pieces.maxOfOrNull { measurer.measure(it, kept.style, softWrap = false, maxLines = 1).size.width } ?: 0
}
