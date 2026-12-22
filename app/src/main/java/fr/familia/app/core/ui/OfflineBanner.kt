package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.FamiliaTheme

/**
 * Shown above every tab while the phone is offline. TalkBack announces it when it appears. It speaks
 * of « la dernière version » only over something to read ([NothingToRead], REG-104).
 */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null) // The text says it.
            Spacer(Modifier.width(12.dp))
            val whole = stringResource(if (NothingToRead.shown) R.string.offline_banner_nothing else R.string.offline_banner)
            // In very large text the sentence took a quarter of the screen: the short one shows, the whole one is read (REG-124).
            val shown = if (isVeryLargeText()) stringResource(if (NothingToRead.shown) R.string.offline_banner_nothing_short else R.string.offline_banner_short) else whole
            Text(shown, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { contentDescription = whole })
        }
    }
}

@FamiliaPreviews
@Composable
private fun OfflineBannerPreview() {
    FamiliaTheme { OfflineBanner() }
}
