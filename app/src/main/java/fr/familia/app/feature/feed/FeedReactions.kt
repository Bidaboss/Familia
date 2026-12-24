package fr.familia.app.feature.feed

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import fr.familia.app.R
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.MemberAvatar

/*
 * Les six réactions de la gazette (maquette design/accueil/fil/tuiles/tuiles-reactions-v1, validée
 * par l'admin principal le 04/12): a long press on « J'aime » opens a floating cream pill of six reactions; once
 * chosen, the button shows it (« ❤️ Tu as réagi ») and a touch takes it back; under the buttons, the
 * three most given in a pile and « Noé, Inès et 4 autres », which open « Qui a réagi ».
 */

/** The cream of the pill and of the sheet (maquette: #FFF8EE), its thin edge (#E4D3B8). */
val ReactionCream = Fam.Cream
internal val ReactionEdge = Fam.Filet

/** The name a reader of the screen says for [reaction]. */
@StringRes
internal fun reactionLabel(reaction: String): Int = when (reaction) {
    "😂" -> R.string.feed_reaction_laugh
    "👏" -> R.string.feed_reaction_clap
    "😮" -> R.string.feed_reaction_wow
    "😢" -> R.string.feed_reaction_sad
    "🎉" -> R.string.feed_reaction_party
    else -> R.string.feed_reaction_heart
}

/** Who reacted, as the line under the buttons says it: up to 3 first names, then how many others. */
data class ReactorsLine(val names: List<String>, val others: Int)

/**
 * « Toi, Noé et 4 autres »: me first ([you]), then the others by first name. Three names when there
 * are three, else two and the rest counted; a member no longer in the family is only counted.
 */
fun reactorsLine(thread: GazetteThread, meId: String, you: String, memberOf: (String) -> Member?): ReactorsLine {
    val total = thread.reactions.size
    val mine = if (meId in thread.reactions) listOf(you) else emptyList()
    val known = mine + thread.reactions.keys.filter { it != meId }.mapNotNull { memberOf(it)?.firstName }.sorted()
    val names = if (known.size == total && total <= 3) known else known.take(2)
    return ReactorsLine(names, total - names.size)
}

/** The words of [line]: « Noé », « Noé et Inès », « Noé, Inès et Lou », « Noé, Inès et 4 autres », « 3 réactions ». */
@Composable
internal fun reactorsText(line: ReactorsLine): String {
    val names = line.names
    return when {
        names.isEmpty() -> pluralStringResource(R.plurals.feed_reactors_count, line.others, line.others)
        line.others > 0 -> pluralStringResource(R.plurals.feed_reactors_others, line.others, names.joinToString(", "), line.others)
        names.size == 1 -> names.first()
        else -> stringResource(R.string.feed_reactors_and, names.dropLast(1).joinToString(", "), names.last())
    }
}

/**
 * The six reactions floating over the button that opened them (above it, or under it at the top of
 * the screen), never past the edges. A touch on one chooses it; on mine, takes it back.
 */
@Composable
internal fun ReactionPicker(mine: String?, onPick: (String) -> Unit, onDismiss: () -> Unit, choices: List<String> = GazetteReactions) {
    val margin = with(LocalDensity.current) { 4.dp.roundToPx() }
    val position = remember(margin) { AboveAnchor(margin) }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        ReactionPickerPill(mine, onPick, choices)
    }
}

/** Over the anchor, its left edge on the anchor's, kept inside the window. */
private class AboveAnchor(private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(0)
        val x = anchorBounds.left.coerceIn(minOf(margin, maxX), maxX)
        val above = anchorBounds.top - popupContentSize.height
        val y = if (above >= margin) above else anchorBounds.bottom
        return IntOffset(x, y)
    }
}

/** The cream pill, rounded, thin edge and shadow, six targets of 56 × 56 dp (maquette, écran 1; 56 dp, rule of the project). */
@Composable
fun ReactionPickerPill(mine: String?, onPick: (String) -> Unit, choices: List<String> = GazetteReactions) {
    val shape = FamRadius.Circle
    Row(
        Modifier
            // Room for the shadow inside the popup. 6 × 56 + 16 = 352 dp; on a narrower screen the six
            // share the width (GAZ-104: the last one was cut), as high as ever.
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .widthIn(max = 344.dp)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(ReactionCream)
            .border(1.dp, ReactionEdge, shape)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        choices.forEach { reaction ->
            val label = stringResource(reactionLabel(reaction))
            val chosen = reaction == mine
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(FamRadius.Circle)
                    .background(if (chosen) Fam.Sand else Color.Transparent)
                    .clickable(onClick = { onPick(reaction) })
                    .clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Button
                        selected = chosen
                    },
            ) {
                // The same picto on every phone (récit 128, rule 19 of the récit 157).
                fr.familia.app.core.ui.ModuleEmoji(reaction, FamSize.Display)
            }
        }
    }
}

/** Up to three emojis in white rounds of 28 dp, each over the next by 8 dp (maquette, écran 2). */
@Composable
private fun EmojiPile(emojis: List<String>) {
    Box(Modifier.width((28 + (emojis.size - 1).coerceAtLeast(0) * 20).dp)) {
        emojis.forEachIndexed { index, emoji ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(start = (index * 20).dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Fam.Surface)
                    .border(1.5.dp, ReactionEdge, CircleShape),
            ) {
                fr.familia.app.core.ui.ModuleEmoji(emoji, FamSize.Text)
            }
        }
    }
}

/**
 * « ❤️😂👏 Noé, Inès et 4 autres » under the buttons, one line of 32 dp in the tile (maquette
 * tuiles-compact-v1, « Go A » of 04/12); its touch keeps 56 dp, over the room around it. A touch
 * opens « Qui a réagi ».
 */
@Composable
internal fun ReactorsSummary(thread: GazetteThread, meId: String, ink: Color, slim: Boolean = true, onClick: () -> Unit) {
    val memberOf = LocalFeedMember.current
    val line = reactorsLine(thread, meId, stringResource(R.string.feed_reactors_you), memberOf)
    val text = reactorsText(line)
    val title = stringResource(R.string.feed_who_reacted_title)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .then(if (slim) Modifier.slimLine(REACTORS_LINE, 56.dp) else Modifier.heightIn(min = 56.dp))
            .clip(FamRadius.CardShape)
            .clickable(onClickLabel = title, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp)
            .clearAndSetSemantics {
                contentDescription = "$text. $title"
                role = Role.Button
            },
    ) {
        EmojiPile(reactionSummary(thread).take(3))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The height the line of who reacted takes in a tile. */
internal val REACTORS_LINE = 32.dp

/**
 * Takes [height] in the layout but is measured and touched [touch] high, centered on its place: the
 * line stays short in the tile, its touch target keeps the size of the project.
 */
internal fun Modifier.slimLine(height: Dp, touch: Dp): Modifier = layout { measurable, constraints ->
    val tall = touch.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = tall, maxHeight = maxOf(tall, constraints.maxHeight)))
    // Words on 2 lines (200 %) keep their whole height: at [height] they would run over the line above.
    val words = measurable.maxIntrinsicHeight(placeable.width)
    val shown = maxOf(height.roundToPx(), words).coerceAtMost(placeable.height)
    layout(placeable.width, shown) { placeable.place(0, (shown - placeable.height) / 2) }
}

/** « Qui a réagi » in its cream sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhoReactedSheet(thread: GazetteThread, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = ReactionCream, contentColor = Fam.Ink) {
        WhoReacted(thread, LocalFeedMember.current, Modifier.navigationBarsPadding())
    }
}

/**
 * « Qui a réagi » (maquette, écran 3): tabs « Tous 7 », « ❤️ 4 », « 😂 2 »… the most given first,
 * then one row of 56 dp per member, their photo, first name and reaction. Only members of the
 * family: one who left shows no more.
 */
@Composable
fun WhoReacted(thread: GazetteThread, memberOf: (String) -> Member?, modifier: Modifier = Modifier) {
    val order = reactionSummary(thread)
    val rows = thread.reactions.entries
        .mapNotNull { (id, emoji) -> memberOf(id)?.let { emoji to it } }
        .sortedWith(compareBy<Pair<String, Member>> { order.indexOf(it.first) }.thenBy { it.second.firstName })
    var tab by rememberSaveable { mutableStateOf<String?>(null) }
    val kinds = order.filter { kind -> rows.any { it.first == kind } }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Text(
            stringResource(R.string.feed_who_reacted_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ReactionTab(stringResource(R.string.feed_who_reacted_all, rows.size), stringResource(R.string.feed_who_reacted_all, rows.size), tab == null) { tab = null }
            kinds.forEach { kind ->
                val count = rows.count { it.first == kind }
                ReactionTab("$kind $count", stringResource(R.string.feed_who_reacted_tab, stringResource(reactionLabel(kind)), count), tab == kind) { tab = kind }
            }
        }
        rows.filter { tab == null || it.first == tab }.forEach { (emoji, member) ->
            HorizontalDivider(color = Fam.Line)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {},
            ) {
                MemberAvatar(member, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(member.firstName, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                val label = stringResource(reactionLabel(emoji))
                Text(emoji, fontSize = FamSize.Heading, modifier = Modifier.clearAndSetSemantics { contentDescription = label })
            }
        }
    }
}

/** A tab of « Qui a réagi »: a pill of 44 dp in its 56 dp of touch, dark brown when chosen. */
@Composable
private fun ReactionTab(text: String, spoken: String, on: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clip(FamRadius.Circle)
            .clickable(role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Tab
                selected = on
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 44.dp)
                .clip(FamRadius.Circle)
                .background(if (on) Fam.Ink else Color.Transparent)
                .border(1.5.dp, if (on) Fam.Ink else ReactionEdge, FamRadius.Circle)
                .padding(horizontal = 12.dp),
        ) {
            Text(text, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = if (on) Fam.OnDark else Fam.Ink)
        }
    }
}
