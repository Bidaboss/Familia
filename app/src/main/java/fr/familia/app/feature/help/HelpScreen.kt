package fr.familia.app.feature.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassIconButton
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSearchField
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.PhotoHeading

/** Help page, opened from the Famille tab or a « ? » (spec « tuto et aide », récit 27). Stateless. */
@Composable
fun HelpScreen(
    state: HelpUiState,
    onReplayOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initiallyOpen: HelpTopic? = null,
    versionName: String = BuildConfig.VERSION_NAME,
    /** « Une idée ? Un souci ? » (récit 6 sexies), also reachable from here. */
    onOpenFeedback: (() -> Unit)? = null,
    /** « Quoi de neuf ? » again: the news of every version (récit 6 septies). */
    onOpenWhatsNew: (() -> Unit)? = null,
) {
    var openTopic by rememberSaveable { mutableStateOf(initiallyOpen) }
    var query by rememberSaveable { mutableStateOf("") }
    val resources = LocalContext.current.resources
    val found = remember(state.topics, query) { searchHelp(state.topics, query) { resources.getString(it) } }
    // Habillage « photo + verre » (brief du 01/12, lot 4): the photo of the theme, « ← » in a cream
    // round, each question on its own glass card. No text changes.
    GlassPage(title = stringResource(R.string.help_title), onBack = onBack, modifier = modifier) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "replay") {
                GlassIconButton(
                    stringResource(R.string.help_replay_onboarding),
                    icon = Icons.Outlined.Replay,
                    onClick = onReplayOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "search") { GlassSearchField(query, { query = it }, hint = stringResource(R.string.help_search)) }
            if (found.isEmpty()) {
                item(key = "none") {
                    GlassCard {
                        Text(stringResource(R.string.help_search_none), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }
            HelpGroup.entries.forEach { group ->
                val topics = found.filter { it.group() == group }
                if (topics.isNotEmpty()) item(key = "group-${group.name}") { PhotoHeading(stringResource(group.titleRes)) }
                items(topics, key = { it.name }) { topic ->
                    TopicRow(topic, open = openTopic == topic, onToggle = { openTopic = if (openTopic == topic) null else topic })
                }
            }
            item(key = "contact") {
                GlassSection(title = stringResource(R.string.help_contact_title), modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        state.admins?.let { stringResource(R.string.help_contact_body, it) }
                            ?: stringResource(R.string.help_contact_body_unknown),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (onOpenFeedback != null) {
                        GlassIconButton(stringResource(R.string.feedback_title), Icons.Outlined.Lightbulb, onOpenFeedback, Modifier.fillMaxWidth())
                    }
                    if (onOpenWhatsNew != null) {
                        GlassIconButton(stringResource(R.string.account_whats_new), Icons.Outlined.AutoAwesome, onOpenWhatsNew, Modifier.fillMaxWidth())
                    }
                    // The version moved here from the Famille tab (DESIGN-5): it is what one gives when asking for help.
                    Text(
                        stringResource(R.string.app_version, versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassColors.Soft,
                    )
                }
            }
        }
    }
}

/** One question, on its own glass card: the card opens and closes on a tap (DESIGN refonte, lot 3). */
@Composable
private fun TopicRow(topic: HelpTopic, open: Boolean, onToggle: () -> Unit) {
    val stateText = stringResource(if (open) R.string.help_topic_open else R.string.help_topic_closed)
    GlassCard(
        onClick = onToggle,
        modifier = Modifier.semantics { stateDescription = stateText },
    ) {
        Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(topic.titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
        }
        if (open) {
            HelpBody(stringResource(topic.bodyRes), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@FamiliaPreviews
@Composable
private fun HelpScreenPreview() {
    FamiliaTheme {
        Surface {
            HelpScreen(HelpUiState(helpTopics(isChef = true, isOwner = true), "Camille ou Inès"), {}, {}, initiallyOpen = HelpTopic.AddEvent)
        }
    }
}
