package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * [count] rounds of [item] dp, as many on a line as the width holds, spread so that no round stays
 * alone on the last line: the 13 colors go 5 + 4 + 4, or 4 + 3 + 3 + 3 on a narrow phone, never
 * 4 + 4 + 4 + 1 (audit design 21/12). Centered, one radio group.
 */
@Composable
fun BalancedRows(count: Int, item: Dp, modifier: Modifier = Modifier, gap: Dp = 8.dp, content: @Composable (index: Int) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val perLine = ((maxWidth + gap) / (item + gap)).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(gap)) {
            var first = 0
            balancedLines(count, perLine).forEach { size ->
                val start = first
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                    (start until start + size).forEach { content(it) }
                }
                first += size
            }
        }
    }
}

/** How many on each line: as few lines as [perLine] allows, the longer lines first, at most one apart. */
fun balancedLines(count: Int, perLine: Int): List<Int> {
    if (count <= 0) return emptyList()
    val lines = (count + perLine - 1) / perLine
    val base = count / lines
    val longer = count % lines
    return List(lines) { if (it < longer) base + 1 else base }
}
