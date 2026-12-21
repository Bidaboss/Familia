package fr.familia.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.photo.LocalOnline
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.welcome.OliveMascot

/**
 * The common error of a screen that did not load (AUDIT-4, maquette « palette et états », partie 4):
 * the same family as [EmptyState], a grey olive tree, one sentence, « Réessayer ». No error code and
 * no technical word: the detail goes to the crash log.
 *
 * [inCard]: the rest of the screen is fine (the gazette under « Aujourd'hui »), so the error stays
 * in a cream card, olive tree on the left. Otherwise it takes the whole page.
 * Offline, it says that what was already seen stays readable; the screen loads again by itself when
 * the network is back ([OnNetworkBack], TRA-105), and « Réessayer » stays for who does not want to wait.
 * [title] names what did not load (« La gazette n'a pas chargé »), on every screen (TRA-29).
 */
@Composable
fun ErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    inCard: Boolean = false,
    title: String? = null,
) {
    val online = LocalOnline.current
    OnNetworkBack(onRetry)
    if (!online) NothingToRead.Track()
    val headline = if (online) title ?: stringResource(R.string.error_state_title) else stringResource(R.string.error_state_offline_title)
    val body = stringResource(if (online) R.string.error_state_body else R.string.error_state_offline_body)
    val announce = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (inCard) {
        Column(
            modifier
                .fillMaxWidth()
                .background(Fam.Glass, FamRadius.LargeShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OliveMascot(48.dp, grey = true) // Decorative: the title says it.
                Column(announce.weight(1f)) {
                    Text(headline, style = MaterialTheme.typography.titleSmall, color = Fam.Ink, modifier = Modifier.semantics { heading() })
                    Text(body, style = MaterialTheme.typography.bodySmall, color = Fam.InkSoft)
                }
            }
            GlassButton(stringResource(R.string.action_retry), onRetry, Modifier.fillMaxWidth(), strong = true)
        }
    } else {
        Column(
            modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OliveMascot(96.dp, grey = true) // Decorative: the title says it.
            Column(announce, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    headline,
                    style = MaterialTheme.typography.titleLarge,
                    color = Fam.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Fam.InkSoft, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(8.dp)) // 20 dp before the button, with the 12 of the column.
            GlassButton(stringResource(R.string.action_retry), onRetry, Modifier.widthIn(min = 200.dp), strong = true)
        }
    }
}

@FamiliaPreviews
@Composable
private fun ErrorStatePreview() {
    FamiliaTheme {
        Column(Modifier.background(Fam.Cream).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ErrorState(onRetry = {}, inCard = true, title = stringResource(R.string.error_state_title))
            ErrorState(onRetry = {}, modifier = Modifier.height(420.dp))
        }
    }
}
