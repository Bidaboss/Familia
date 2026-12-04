package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** The widest a column of reading gets on a tablet (DESIGN-4, 04/12). */
val ReadingMaxWidth = 640.dp

/** From this width the app is on a tablet: the rail instead of the bar, and the reading column. */
const val TABLET_WIDTH_DP = 600

/**
 * The column of reading of a tablet (maquette « tablette et carte », partie 1): the content no longer
 * stretches, it holds in [ReadingMaxWidth] at most, centered in the room left, and the theme's photo
 * or background shows on the sides (whoever calls this draws the background around it). On a tablet
 * the column gets 8 dp more on each side, so the screens' own 16 dp make 24. On a phone nothing
 * changes: the screen is already narrower than 640 dp.
 *
 * Not for an album's grid, the photo viewer, nor the sky and the globe of Voyages: they keep the
 * whole width ([enabled] false).
 */
@Composable
fun ReadingColumn(modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val tablet = LocalConfiguration.current.screenWidthDp >= TABLET_WIDTH_DP
    // The same two boxes whether on or off, so what is inside keeps its state when it switches.
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            if (enabled) {
                Modifier
                    .widthIn(max = ReadingMaxWidth)
                    .fillMaxWidth()
                    .then(if (tablet) Modifier.padding(horizontal = 8.dp) else Modifier)
            } else {
                Modifier.fillMaxWidth()
            },
            content = content,
        )
    }
}
