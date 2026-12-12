package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.feature.feed.publish.PendingGazetteSend
import java.io.File

/**
 * The publications of this phone on their way, at the top of the gazette (l'admin, 12/12: the
 * window « Publier » closes at once, the photos go in the background). One line each: its first
 * photo, where it stands, and « Réessayer » or « Retirer » when it could not go.
 */
@Composable
internal fun FeedSends(sends: List<PendingGazetteSend>, onRetry: (String) -> Unit, onAbandon: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sends.forEach { send -> FeedSendRow(send, { onRetry(send.postId) }, { onAbandon(send.postId) }) }
    }
}

@Composable
private fun FeedSendRow(send: PendingGazetteSend, onRetry: () -> Unit, onAbandon: () -> Unit) {
    val failed = send.state as? BackgroundSendState.Failed
    val progress = (send.state as? BackgroundSendState.Sending)?.progress
    Surface(color = Fam.Glass, shape = FamGazetteShapes.Tile, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).clip(FamRadius.SmallShape), contentAlignment = Alignment.Center) {
                    if (send.thumbnail != null) {
                        AsyncImage(model = File(send.thumbnail), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp))
                    } else if (failed == null) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Fam.Ink, strokeWidth = 2.5.dp)
                    } else {
                        Text("📷", fontSize = FamSize.Title)
                    }
                }
                Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(
                        stringResource(if (failed == null) R.string.feed_send_going else R.string.feed_send_failed),
                        color = if (failed == null) Fam.Ink else Fam.Danger,
                        fontSize = FamSize.Body,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when {
                            failed?.reason == BackgroundSendFailure.Refused -> stringResource(R.string.feed_send_refused)
                            failed != null -> stringResource(R.string.feed_send_failed_hint)
                            progress != null -> stringResource(R.string.feed_send_progress, (progress * 100).toInt())
                            else -> stringResource(R.string.feed_send_waiting)
                        },
                        color = Fam.InkSoft,
                        fontSize = FamSize.Note,
                    )
                }
            }
            if (failed == null) {
                LinearProgressIndicator(
                    progress = { progress ?: 0f },
                    color = Fam.Accent,
                    trackColor = Fam.Sand,
                    modifier = Modifier.fillMaxWidth().padding(end = 6.dp, bottom = 6.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onAbandon, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.feed_send_remove), color = Fam.InkSoft, fontSize = FamSize.Body)
                    }
                    if (failed.reason != BackgroundSendFailure.Refused) {
                        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.action_retry), color = Fam.Accent, fontSize = FamSize.Body, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
