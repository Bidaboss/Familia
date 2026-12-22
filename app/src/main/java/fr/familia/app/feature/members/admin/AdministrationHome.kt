package fr.familia.app.feature.members.admin

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.core.ui.usefulTextMaxLines
import java.text.Normalizer
import java.util.Locale

/**
 * The screens of the Administration v2 (spec design/administration/spec-administration-v2.md):
 * the home with its tiles, and one screen per tile. Only the navigation is new; every block inside
 * is the section it was before.
 */
internal enum class AdminPage(@StringRes val title: Int, @StringRes val help: Int, val emoji: String, val round: Color) {
    Home(R.string.administration_title, R.string.administration_title, "", Color.Transparent),
    Family(R.string.administration_tile_family, R.string.administration_tile_family_help, "👨‍👩‍👧", FamPastels[0]),
    Families(R.string.administration_tile_families, R.string.administration_tile_families_help, "🏡", FamPastels[2]),
    Challenges(R.string.administration_tile_challenges, R.string.administration_tile_challenges_help, "🏆", FamPastels[4]),
    Announcements(R.string.administration_tile_announcements, R.string.administration_tile_announcements_help, "📣", Fam.AccentPale),
    Surprises(R.string.administration_tile_surprises, R.string.administration_tile_surprises_help, "🎁", FamPastels[3]),
    Feedback(R.string.administration_tile_feedback, R.string.administration_tile_feedback_help, "💬", Fam.SuccessPale),
    Follow(R.string.administration_tile_follow, R.string.administration_tile_follow_help, "📊", FamPastels[3]),
    Data(R.string.administration_tile_data, R.string.administration_tile_data_help, "💾", Fam.Sand),
    ViewAs(R.string.administration_tile_view_as, R.string.administration_tile_view_as_help, "🎭", FamPastels[0]),

    /** « Surprises cachées » (récit 159 ter): the secrets of the app, for the admin principal only. */
    Secrets(R.string.administration_tile_secrets, R.string.administration_tile_secrets_help, "🥚", FamPastels[1]),
}

/** What a line shows at its end: › opens a screen, ↗ opens a site. */
internal enum class LineEnd { Screen, Site, None }

/**
 * One line of the search (spec § 3): its name, the tile it lives in, the words it is found by
 * besides its name, and what touching it does.
 */
internal data class AdminSearchEntry(
    val emoji: String,
    val title: String,
    val page: AdminPage,
    val keywords: List<String>,
    val end: LineEnd,
    val onOpen: () -> Unit,
)

/** Lower case, without accents nor apostrophes: « Défi » is found by « defi ». */
internal fun searchKey(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('’', '\'')
        .trim()

/** Every word of [query] is in the name, the tile or a keyword of the entry. */
internal fun matchesAdminQuery(query: String, title: String, page: String, keywords: List<String>): Boolean {
    val words = searchKey(query).split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return false
    val haystack = searchKey((listOf(title, page) + keywords).joinToString(" "))
    return words.all { it in haystack }
}

/** « 🔍 Chercher un réglage… », 56 dp, and ✕ to empty it. */
@Composable
internal fun AdminSearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    val hint = stringResource(R.string.administration_search_hint)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .shadow(4.dp, FamRadius.Circle, clip = false)
            .clip(FamRadius.Circle)
            .background(GlassColors.Cream)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = GlassColors.Soft, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    hint,
                    color = GlassColors.Soft,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    // 2 lines in large text: « Chercher un r… » at 200 % (AUDIT-25, REG-13).
                    maxLines = usefulTextMaxLines(),
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = GlassColors.Brown, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(GlassColors.Brown),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery(""); focus.clearFocus() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.administration_search_clear), tint = GlassColors.Brown)
            }
        } else {
            Box(Modifier.size(56.dp))
        }
    }
}

/**
 * « À TRAITER » (spec § 1): the yellow card of what waits for the admin, the new retours and the
 * plantages to look at. Nothing waits: no card.
 */
@Composable
internal fun AdminTodoCard(feedbackUnseen: Int, onOpenFeedback: (() -> Unit)?, crashCount: Int, onOpenCrashes: (() -> Unit)?) {
    val feedback = feedbackUnseen > 0 && onOpenFeedback != null
    val crashes = crashCount > 0 && onOpenCrashes != null
    if (!feedback && !crashes) return
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape, clip = false)
            .clip(shape)
            .background(GlassColors.PostIt)
            .padding(vertical = 8.dp),
    ) {
        GlassInk {
            BlockTitle(stringResource(R.string.administration_todo_title))
            if (feedback && onOpenFeedback != null) {
                AdminLine(
                    emoji = "💬",
                    title = pluralStringResource(R.plurals.administration_todo_feedback, feedbackUnseen, feedbackUnseen),
                    end = LineEnd.Screen,
                    onClick = onOpenFeedback,
                    round = Color.White,
                )
            }
            if (crashes && onOpenCrashes != null) {
                AdminLine(
                    emoji = "⚠️",
                    title = pluralStringResource(R.plurals.administration_todo_crashes, crashCount, crashCount),
                    end = LineEnd.Screen,
                    onClick = onOpenCrashes,
                    round = Color.White,
                )
            }
        }
    }
}

/** The tiles, two by two, each as high as its neighbour (≥ 128 dp); one a line from 150 % of text (REG-13). */
@Composable
internal fun AdminTileGrid(tiles: List<AdminPage>, badges: Map<AdminPage, Int>, onOpen: (AdminPage) -> Unit) {
    val perLine = if (isVeryLargeText()) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(perLine).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { page ->
                    AdminTile(page, badges[page] ?: 0, { onOpen(page) }, Modifier.weight(1f).fillMaxHeight())
                }
                if (pair.size < perLine) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A big tile: a colored round with its emoji, the title, a few words, and a red count. */
@Composable
private fun AdminTile(page: AdminPage, badge: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(page.title)
    val help = stringResource(page.help)
    val count = if (badge > 0) pluralStringResource(R.plurals.administration_badge, badge, badge) else null
    GlassInk {
        Box(
            modifier
                .heightIn(min = 128.dp)
                .creamGlass()
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = listOfNotNull(title, help, count).joinToString(", ")
                },
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EmojiRound(page.emoji, page.round, 48)
                Spacer(Modifier.height(4.dp))
                Text(title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = GlassColors.Brown)
                Text(help, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = GlassColors.Soft)
            }
            if (badge > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .widthIn(min = 26.dp)
                        .heightIn(min = 26.dp)
                        .clip(CircleShape)
                        .background(GlassColors.Danger)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(badge.toString(), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun EmojiRound(emoji: String, round: Color, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(round), contentAlignment = Alignment.Center) {
        ModuleEmoji(emoji, (size * 0.5f).sp)
    }
}

/** A block of a tile's screen: the cream glass, its title in capitals, then lines or a section. */
@Composable
internal fun AdminBlock(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().creamGlass().padding(vertical = 8.dp)) {
        GlassInk {
            if (title != null) BlockTitle(title)
            content()
        }
    }
}

@Composable
private fun BlockTitle(title: String) {
    val large = isLargeText()
    Text(
        if (large) title else title.uppercase(Locale.FRANCE),
        color = GlassColors.Soft,
        fontWeight = FontWeight.ExtraBold,
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = if (large) 0.sp else 0.6.sp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).semantics { heading() },
    )
}

/** A thin line between two lines of a block. */
@Composable
internal fun AdminDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = GlassColors.Line)
}

/**
 * A line of a block (spec § 2): its emoji in a pale round, the name and a few words, then › for a
 * screen or ↗ for a site. 60 dp high.
 */
@Composable
internal fun AdminLine(
    emoji: String,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    end: LineEnd = LineEnd.Screen,
    round: Color = GlassColors.LilacPale,
    badge: Int = 0,
    subtitleColor: Color = GlassColors.Soft,
) {
    val site = stringResource(R.string.administration_opens_site)
    val count = if (badge > 0) pluralStringResource(R.plurals.administration_badge, badge, badge) else null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(title, subtitle, count, site.takeIf { end == LineEnd.Site }).joinToString(", ")
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiRound(emoji, round, 40)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, color = GlassColors.Brown)
            if (subtitle != null) {
                Text(subtitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = subtitleColor)
            }
        }
        if (badge > 0) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.widthIn(min = 26.dp).heightIn(min = 26.dp).clip(CircleShape).background(GlassColors.Danger).padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge.toString(), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
            }
        }
        when (end) {
            LineEnd.Screen -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GlassColors.Soft, modifier = Modifier.padding(start = 8.dp).size(24.dp))
            LineEnd.Site -> Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = GlassColors.Soft, modifier = Modifier.padding(start = 8.dp).size(20.dp))
            LineEnd.None -> Unit
        }
    }
}

/** A short note under the blocks (« Alerte à 1 € : … »), on the glass. */
@Composable
internal fun AdminNote(text: String) {
    Box(Modifier.fillMaxWidth().creamGlass(radius = 18.dp).padding(horizontal = ClaySpacing.screen, vertical = 10.dp)) {
        GlassInk { Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = GlassColors.Soft) }
    }
}

/** The lines found by the search, each with the tile it lives in; or a sentence when none matches. */
@Composable
internal fun AdminSearchResults(query: String, entries: List<AdminSearchEntry>) {
    val pages = AdminPage.entries.associateWith { stringResource(it.title) }
    val found = entries.filter { matchesAdminQuery(query, it.title, pages.getValue(it.page), it.keywords) }
    if (found.isEmpty()) {
        AdminNote(stringResource(R.string.administration_search_empty))
        return
    }
    AdminBlock(null) {
        found.forEachIndexed { i, entry ->
            if (i > 0) AdminDivider()
            AdminLine(entry.emoji, entry.title, entry.onOpen, subtitle = pages.getValue(entry.page), end = entry.end)
        }
    }
    AdminNote(stringResource(R.string.administration_search_note))
}
