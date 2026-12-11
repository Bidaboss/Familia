package fr.familia.app.core.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassEmptyState
import fr.familia.app.core.ui.GlassPage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.core.viewas.LocalViewAs
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.Serializable

/** « Quoi de neuf ? » again, from the help screen and the avatar menu: every version, newest first. */
@Serializable
data object WhatsNewDestination

@Composable
fun WhatsNewRoute(
    container: AppContainer?,
    currentMember: Member,
    installedVersion: Long,
    // The admin principal alone reads the corrections (AUDIT-10).
    owner: Boolean,
    onOpen: (WhatsNewTarget) -> Unit,
    onBack: () -> Unit,
    onCheckUpdates: (() -> Unit)? = null,
) {
    val configs = remember(container) { container?.appConfigRepository?.observeAppConfig()?.catch { } ?: flowOf(null) }
    val config by configs.collectAsStateWithLifecycle(initialValue = null)
    val child = WhatsNew.isChild(currentMember.profile)
    val history = config?.let { c -> WhatsNew.history(c.whatsNew, installedVersion, child, owner) }
    // « Voir comme » reads only: « Essayer » would leave the screen of the member looked at.
    val readOnly = LocalViewAs.current.viewed != null
    // The latest version is opened: « NOUVEAU » leaves « Quoi de neuf ? » in the menu of the avatar.
    val context = LocalContext.current
    val latest = history?.firstOrNull()?.first?.id
    LaunchedEffect(latest, readOnly) {
        if (latest != null && !readOnly) WhatsNewPreferences(context.applicationContext).setMenuSeen(currentMember.id, latest)
    }
    WhatsNewScreen(history.orEmpty(), child, onOpen = if (readOnly) null else onOpen, onBack = onBack, onCheckUpdates = onCheckUpdates)
}

@Composable
fun WhatsNewScreen(
    history: List<Pair<WhatsNewRelease, List<WhatsNewCard>>>,
    child: Boolean,
    onOpen: ((WhatsNewTarget) -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onCheckUpdates: (() -> Unit)? = null,
) {
    // Maquette design/quoi-de-neuf/quoi-de-neuf-v1 (01/12): the photo of the theme, « ← » and « ? » in
    // cream rounds, each version in a dark pill edged in orange (like the days of the gazette), then one
    // glass card per novelty; the cards of the latest version carry « NOUVEAU ».
    GlassPage(
        title = stringResource(R.string.whats_new_title),
        onBack = onBack,
        modifier = modifier,
        actions = { HelpButton(ScreenHelp.WhatsNew) },
    ) { padding ->
        // « Vérifier les mises à jour » left the menu of the avatar for the head of this screen (menu
        // compte v1, 01/12): a button here, nothing taken away.
        val checkButton: (@Composable () -> Unit)? = onCheckUpdates?.let { check ->
            { GlassButton(stringResource(R.string.update_check_title), onClick = check, modifier = Modifier.fillMaxWidth()) }
        }
        if (history.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.whats_new_empty_title),
                body = stringResource(R.string.whats_new_empty_body),
                modifier = Modifier.padding(padding),
                action = checkButton,
            )
            return@GlassPage
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = ClaySpacing.screen, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            checkButton?.let { button -> item(key = "check-updates") { button() } }
            history.forEachIndexed { index, (release, cards) ->
                val latest = index == 0
                item(key = "v-${release.id}") {
                    VersionPill(release.versionName, latest, Modifier.padding(top = if (latest) 4.dp else 14.dp))
                }
                items(cards, key = { "c-${release.id}-${it.id}" }) { card ->
                    if (card.fixes) {
                        FixesHistoryCard(card, child)
                    } else {
                        NoveltyCard(card, child, isNew = latest, onOpen = onOpen)
                    }
                }
            }
        }
    }
}

/** « ✨ Version 0.2.801 »: brown, edged in orange, centered; the older versions a little lighter. */
@Composable
private fun VersionPill(versionName: String, latest: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .shadow(4.dp, shape, clip = false)
                .clip(shape)
                .background(if (latest) GlassColors.Brown else GlassColors.Brown.copy(alpha = 0.85f))
                .border(2.dp, if (latest) VersionEdge else VersionEdge.copy(alpha = 0.7f), shape)
                .heightIn(min = 44.dp)
                .padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(26.dp).clip(CircleShape).background(VersionEdge).clearAndSetSemantics { },
            ) {
                ModuleEmoji(WhatsNewTarget.DEFAULT_EMOJI, 14.sp)
            }
            Text(
                stringResource(R.string.whats_new_version, versionName),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Body,
            )
        }
    }
}

/** The orange of the version pill, as the coral edge of the days of the gazette. */
private val VersionEdge = Color(0xFFF2A25C)

/** A novelty: its tile, title and sentence side by side, then « Essayer »; « NOUVEAU » on the latest version. */
@Composable
private fun NoveltyCard(card: WhatsNewCard, child: Boolean, isNew: Boolean, onOpen: ((WhatsNewTarget) -> Unit)?) {
    val target = card.target
    Box {
        GlassCard(Modifier.padding(top = if (isNew) 6.dp else 0.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                WhatsNewTile(card, size = 48.dp, radius = 16.dp, emojiSize = 24.sp)
                Column(Modifier.weight(1f).padding(end = if (isNew) 40.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(card.titleFor(child), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Lead, lineHeight = 21.sp)
                    Text(card.bodyFor(child), color = WhatsNewInk.Body, fontWeight = FontWeight.SemiBold, fontSize = FamSize.Text, lineHeight = 20.sp)
                }
            }
            if (target != null && onOpen != null) {
                GlassButton(stringResource(R.string.whats_new_try), onClick = { onOpen(target) }, strong = true, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (isNew) {
            Text(
                stringResource(R.string.whats_new_new_tag).uppercase(java.util.Locale.FRANCE),
                color = GlassColors.Brown,
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Note,
                letterSpacing = 0.7.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp)
                    .rotate(4f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NewTagColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** The yellow of « NOUVEAU ». */
private val NewTagColor = Color(0xFFF5C84A)

/** The corrections of a version: « 🔧 » and the title, then the ticked lines, on a lighter glass. */
@Composable
private fun FixesHistoryCard(card: WhatsNewCard, child: Boolean) {
    GlassCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModuleEmoji(WhatsNewTarget.FIXES_EMOJI, 16.sp)
            Text(card.titleFor(child), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body, modifier = Modifier.semantics { heading() })
        }
        FixesList(fixLines(card.bodyFor(child)), Modifier.padding(top = 4.dp), framed = false)
    }
}

@FamiliaPreviews
@Composable
private fun WhatsNewScreenPreview() {
    FamiliaTheme { WhatsNewScreen(listOf(previewWhatsNew to previewWhatsNew.cards), child = false, onOpen = {}, onBack = {}, onCheckUpdates = {}) }
}

@FamiliaPreviews
@Composable
private fun WhatsNewScreenEmptyPreview() {
    FamiliaTheme { WhatsNewScreen(emptyList(), child = true, onOpen = null, onBack = {}) }
}
