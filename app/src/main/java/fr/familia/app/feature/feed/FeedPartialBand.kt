package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamSize

/**
 * Some sources of the gazette failed (GAZ-04): the cards that came stay, and this band of 56 dp at
 * the top says that a part is missing, with « Réessayer ». Announced once by TalkBack.
 */
@Composable
internal fun FeedPartialBand(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(color = Fam.Glass, shape = FamGazetteShapes.Tile, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.feed_partial_error),
                color = Fam.Ink,
                fontSize = FamSize.Body,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_retry), color = Fam.Accent, fontSize = FamSize.Body, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
