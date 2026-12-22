package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * From this font scale (Android setting « Taille de la police »), side-by-side buttons stack, titles
 * and dates take 2 lines before « … », grids lose a column: the one threshold of the app (AUDIT-25,
 * TRA-03). Read it with [isLargeText], never with a number written on a screen.
 */
const val LARGE_TEXT_SCALE = 1.3f

/**
 * The lines of a useful text kept on one line at the normal size (a title of a tile, a date, a
 * place): 2 in large text before « … », so that « Voyage program… » shows its words (AUDIT-25, TRA-26).
 * A text cut on one line only when it is a repeat of something said elsewhere.
 */
@Composable
fun usefulTextMaxLines(): Int = if (isLargeText()) 2 else 1

/** From this font scale, a grid of tiles keeps a single column (AUDIT-25, TRA-26). */
const val VERY_LARGE_TEXT_SCALE = 1.5f

/** True from [VERY_LARGE_TEXT_SCALE]: one tile a line. */
@Composable
fun isVeryLargeText(): Boolean = LocalDensity.current.fontScale >= VERY_LARGE_TEXT_SCALE

/** True when the phone shows large text, so narrow columns would cut words in the middle. */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/** Under this width in dp, a phone is a small one: 320 dp, or a larger one with « Taille d'affichage » up. */
private val SMALL_PHONE_WIDTH = 350

/**
 * True when a name and a pill or a button do not fit on one line: large text, or a small phone. What
 * is beside the name then goes under it, or the name is written letter by letter (DEV-2, 22/12).
 */
@Composable
fun isTightLine(): Boolean = isLargeText() || LocalConfiguration.current.screenWidthDp < SMALL_PHONE_WIDTH

/**
 * Buttons that share a line, each with the same width; with large text, one per line on the whole
 * width instead (retour d'essai du 18/11, « Cassé » : un mot coupé en deux dans un bouton étroit).
 * [content] receives the modifier to give each button.
 *
 * [sameHeight]: on one line, the buttons take the height of the tallest (a label on 2 lines beside one
 * on 1). Only on a line: given to the column, the first button would take all the height and the
 * others 0 dp (AUDIT-34, Documents et Stories invisibles dès 130 %). So never put
 * height(IntrinsicSize.Min) in [modifier] nor fillMaxHeight() on the item: ask [sameHeight].
 */
@Composable
fun SideBySide(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    sameHeight: Boolean = false,
    content: @Composable (item: Modifier) -> Unit,
) {
    if (isLargeText()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            content(Modifier.fillMaxWidth())
        }
    } else {
        val line = if (sameHeight) modifier.height(IntrinsicSize.Min) else modifier
        Row(line, horizontalArrangement = Arrangement.spacedBy(spacing)) {
            content(if (sameHeight) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f))
        }
    }
}
