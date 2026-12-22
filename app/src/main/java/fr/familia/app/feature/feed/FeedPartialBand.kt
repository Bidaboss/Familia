package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.isLargeText

/**
 * Some sources of the gazette failed (GAZ-04): the cards that came stay, and this band of 56 dp at
 * the top says that a part is missing, with « Réessayer ». Announced once by TalkBack.
 */
@Composable
internal fun FeedPartialBand(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(color = Fam.Glass, shape = FamGazetteShapes.Tile, modifier = modifier.fillMaxWidth()) {
        val words: @Composable (Modifier) -> Unit = { place ->
            Text(
                stringResource(R.string.feed_partial_error),
                color = Fam.Ink,
                fontSize = FamSize.Body,
                modifier = place.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (isLargeText()) {
            // The words across, « Réessayer » under them: beside it, one word a line (GAZ-107).
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                words(Modifier.fillMaxWidth())
                FamTextButton(stringResource(R.string.action_retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
        } else {
            Row(
                Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                words(Modifier.weight(1f).padding(vertical = 8.dp))
                FamTextButton(stringResource(R.string.action_retry), onClick = onRetry)
            }
        }
    }
}
