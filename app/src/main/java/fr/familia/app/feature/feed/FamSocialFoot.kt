package fr.familia.app.feature.feed

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalSpecialLook
import fr.familia.app.core.theme.inLabelFont
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.feature.goodnews.AboveAnchorPopup
import fr.familia.app.feature.goodnews.HINT_MILLIS
import fr.familia.app.feature.goodnews.ReactionHint
import fr.familia.app.feature.goodnews.ReactionHintBubble
import kotlinx.coroutines.delay

/*
 * Le pied commun J'aime / Commenter (récit 157, maquette boutons-jaime-commenter-FIGE-v2, 19/12):
 * the same foot under every tile of the gazette that takes J'aime. The line of who reacted and how
 * many comments, then two buttons sharing the width, J'aime on the left, Commenter on the right.
 * Their word never changes: « déjà fait » is a fill, an edge, the emoji of my reaction or a ✓.
 */

/** Where the comments of a tile stand for me. */
enum class FootComments {
    /** Commenter opens the field or the comments. */
    Open,

    /** « Qui est-ce ? » before my answer: Commenter grey with 🔒, really off, « Réponds d'abord ». */
    Closed,

    /** A tile without comments (Notre année): J'aime keeps its half, the other stays empty. */
    None,
}

/** What the foot shows. [reactors] is « Toi, Noé et 3 autres », the first names of this family only. */
data class FootState(
    val mine: String?,
    val commented: Boolean,
    val reactions: List<String>,
    val reactors: String,
    val reactionCount: Int,
    val commentCount: Int,
    val comments: FootComments,
    val readOnly: Boolean,
    /** What a long press on J'aime offers. */
    val choices: List<String> = GazetteReactions,
)

/** 56 dp high, radius 28 (rule 2). */
private val FootButtonHeight = 56.dp
private val FootShape = FamRadius.ButtonShape
private val FootSide = 6.dp
private val FootGap = 8.dp
private val FootEdge = 1.5.dp
private val FootTick = 15.dp
private val FootPadding = 6.dp
private val FootIconGap = 6.dp

/** 15 sp extra-bold (rule 3). */
private val FootWord: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold).inLabelFont()

/**
 * Words or icons alone, for the whole phone (rule « mots ou icônes »): « 💬 Commenter » measured at
 * the font of the phone against one half of a foot on its screen. Never the content of a tile, so
 * every tile switches together.
 */
@Composable
internal fun footIconsOnly(): Boolean {
    val screen = LocalConfiguration.current.screenWidthDp.dp
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val word = stringResource(R.string.feed_comment)
    // Measured in the very style it is drawn in (FootWord), at the font size of the phone.
    val wordWidth = with(density) { measurer.measure(word, FootWord, softWrap = false).size.width.toDp() }
    val picto = with(density) { FamSize.Title.toDp() }
    val half = (screen - ClaySpacing.screen * 2 - FootSide * 2 - FootGap) / 2
    return picto + FootIconGap + wordWidth + FootPadding * 2 > half
}

/**
 * The foot: the line of the summary (only when someone reacted or commented, or the comments are
 * closed), then « ♡ J'aime » and « 💬 Commenter ». A short touch on J'aime gives ❤️ or takes my
 * reaction back ([onReact] with null); a long one opens the six. [onComment] opens the field or the
 * comments; [onWho] « Qui a réagi »; [onComments] the comments already written, without the keyboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamSocialFoot(
    state: FootState,
    onReact: (String?) -> Unit,
    onComment: () -> Unit,
    onWho: (() -> Unit)?,
    onComments: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** The detail on black: the same drawing, its normal ink cream. */
    ink: Color = LocalGazettePalette.current.text,
    /** The detail (état O): the buttons first, the summary under them, over the comments in full. */
    summaryBelow: Boolean = false,
) {
    val iconsOnly = footIconsOnly()
    Column(modifier.fillMaxWidth().padding(horizontal = FootSide).padding(bottom = 8.dp)) {
        if (!summaryBelow) FootSummary(state, iconsOnly, ink, onWho, onComments)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(FootGap)) {
            LikeButton(state, iconsOnly, ink, onReact)
            if (state.comments == FootComments.None) {
                Spacer(Modifier.weight(1f))
            } else {
                CommentButton(state, iconsOnly, ink, onComment)
            }
        }
        if (summaryBelow) FootSummary(state, iconsOnly, ink, onWho, onComments)
    }
}

/** « ❤️😮 Toi, Noé et 3 autres » on the left, « 2 commentaires » on the right; on two lines rather than cut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FootSummary(state: FootState, iconsOnly: Boolean, ink: Color, onWho: (() -> Unit)?, onComments: (() -> Unit)?) {
    val closed = state.comments == FootComments.Closed
    val comments = state.comments == FootComments.Open && state.commentCount > 0
    if (state.reactionCount == 0 && !comments && !closed) return
    val style = TextStyle(fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = ink).inRunningFont()
    val whoTitle = stringResource(R.string.feed_who_reacted_title)
    val reactionsSpoken = pluralStringResource(R.plurals.feed_reactors_count, state.reactionCount, state.reactionCount)
    val commentsWord = pluralStringResource(R.plurals.feed_social_comments, state.commentCount, state.commentCount)
    val openComments = stringResource(R.string.feed_comments_open)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.reactionCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .slimLine(REACTORS_LINE, 56.dp)
                    .clip(FootShape)
                    .then(if (onWho != null) Modifier.clickable(onClickLabel = whoTitle, role = Role.Button, onClick = onWho) else Modifier)
                    .padding(horizontal = 8.dp)
                    .clearAndSetSemantics {
                        contentDescription = "$reactionsSpoken, $whoTitle"
                        if (onWho != null) role = Role.Button
                    },
            ) {
                state.reactions.take(2).forEach { ModuleEmoji(it, FamSize.Lead) }
                Spacer(Modifier.width(6.dp))
                Text(state.reactors, style = style)
            }
        } else {
            Spacer(Modifier.width(1.dp))
        }
        // The rest of the line, its words on the right, on a second line too (GAZ-108).
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            when {
                closed -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.slimLine(REACTORS_LINE, 56.dp).padding(horizontal = 8.dp),
                ) {
                    ModuleEmoji("🔒", FamSize.Note)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.feed_comments_answer_first), style = style)
                }
                comments -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .slimLine(REACTORS_LINE, 56.dp)
                        .clip(FootShape)
                        .then(if (onComments != null) Modifier.clickable(onClickLabel = openComments, role = Role.Button, onClick = onComments) else Modifier)
                        .padding(horizontal = 8.dp)
                        .clearAndSetSemantics {
                            contentDescription = "$commentsWord, $openComments"
                            if (onComments != null) role = Role.Button
                        },
                ) {
                    if (iconsOnly) {
                        ModuleEmoji("💬", FamSize.Note)
                        Spacer(Modifier.width(4.dp))
                        Text("${state.commentCount}", style = style)
                    } else {
                        Text(commentsWord, style = style)
                    }
                }
            }
        }
    }
}

/** The fill, edge and text of a button, faded in 150 ms (at once when animations are off). */
private data class FootColors(val fill: Color, val edge: Color, val text: Color)

@Composable
private fun footColors(done: Boolean, pressed: Boolean, ink: Color): FootColors {
    val context = LocalContext.current
    val off = remember(context) { animationsOff(context) }
    val spec: AnimationSpec<Color> = if (off) snap() else tween(150)
    // Thèmes spéciaux: « déjà fait » in the tint, edge and ink of the theme; the same button.
    val themed = LocalSpecialLook.current?.done
    val fill by animateColorAsState(
        when {
            pressed -> themed?.pressed ?: Fam.FaitAppui
            done -> themed?.fill ?: Fam.Fait
            else -> Color.Transparent
        },
        spec,
        label = "foot-fill",
    )
    // The edge is there in every state, transparent at rest: the button never moves by a pixel.
    val edge by animateColorAsState(if (done) themed?.edge ?: Fam.FaitTrait else Color.Transparent, spec, label = "foot-edge")
    val text by animateColorAsState(if (done) themed?.ink ?: Fam.FaitEncre else ink, spec, label = "foot-text")
    return FootColors(fill, edge, text)
}

/** A half of the foot: [content] centered in 56 dp, radius 28, a Material ripple, the size fixed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.FootButton(
    done: Boolean,
    enabled: Boolean,
    ink: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    describe: androidx.compose.ui.semantics.SemanticsPropertyReceiver.() -> Unit,
    content: @Composable RowScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // The long press of J'aime, the only one of the foot.
    val chooseLabel = stringResource(R.string.feed_social_choose)
    val colors = footColors(done, pressed && enabled, if (enabled) ink else ink.copy(alpha = DISABLED_INK))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = FootButtonHeight)
            .clip(FootShape)
            .background(colors.fill)
            .border(FootEdge, colors.edge, FootShape)
            .then(
                if (enabled) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(),
                        role = Role.Button,
                        onLongClickLabel = if (onLongClick != null) chooseLabel else null,
                        onLongClick = onLongClick,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = FootPadding)
            .clearAndSetSemantics {
                role = Role.Button
                if (!enabled) disabled()
                describe()
            },
    ) { content(colors.text) }
}

/** « Voir comme » and the closed comments: a lighter ink, still read (GAZ-124: 45 % gave 2,6:1). */
private const val DISABLED_INK = 0.75f

@Composable
private fun RowScope.LikeButton(state: FootState, iconsOnly: Boolean, ink: Color, onReact: (String?) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val like = stringResource(R.string.feed_social_like)
    val chooseLabel = stringResource(R.string.feed_social_choose)
    val mineState = state.mine?.let { stringResource(R.string.feed_social_reacted_spoken, stringResource(reactionLabel(it))) }
    val enabled = !state.readOnly
    Box(Modifier.weight(1f)) {
        Row(Modifier.fillMaxWidth()) {
            FootButton(
                done = state.mine != null,
                enabled = enabled,
                ink = ink,
                onClick = {
                    // The six reactions have to be found: said once per phone, after the first heart (GAZ-13).
                    if (state.mine == null && !ReactionHint.seen(context)) {
                        ReactionHint.markSeen(context)
                        hint = true
                    }
                    onReact(if (state.mine == null) GazetteReactions.first() else null)
                },
                onLongClick = {
                    ReactionHint.markSeen(context)
                    choosing = true
                },
                describe = {
                    contentDescription = like
                    if (mineState != null) stateDescription = mineState
                    if (enabled) customActions = listOf(CustomAccessibilityAction(chooseLabel) { choosing = true; true })
                },
            ) { text ->
                val mine = state.mine
                if (mine != null) {
                    ModuleEmoji(mine, FamSize.Title)
                } else {
                    val size = with(LocalDensity.current) { FamSize.Title.toDp() }
                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = text, modifier = Modifier.size(size))
                }
                if (!iconsOnly) {
                    Spacer(Modifier.width(FootIconGap))
                    Text(like, style = FootWord, color = text, maxLines = 1)
                }
            }
        }
        if (hint) {
            LaunchedEffect(Unit) {
                delay(HINT_MILLIS)
                hint = false
            }
            AboveAnchorPopup(onDismiss = { hint = false }, focusable = false) { ReactionHintBubble(onTap = { hint = false }) }
        }
        if (choosing) {
            ReactionPicker(
                mine = state.mine,
                choices = state.choices,
                onPick = { reaction ->
                    choosing = false
                    onReact(if (reaction == state.mine) null else reaction)
                },
                onDismiss = { choosing = false },
            )
        }
    }
}

@Composable
private fun RowScope.CommentButton(state: FootState, iconsOnly: Boolean, ink: Color, onComment: () -> Unit) {
    val closed = state.comments == FootComments.Closed
    val enabled = !state.readOnly && !closed
    val word = stringResource(R.string.feed_comment)
    val doneState = stringResource(R.string.feed_comment_done)
    val closedState = stringResource(R.string.feed_comment_closed)
    FootButton(
        done = state.commented && !closed,
        enabled = enabled,
        ink = ink,
        onClick = onComment,
        onLongClick = null,
        describe = {
            contentDescription = word
            when {
                closed -> stateDescription = closedState
                state.commented -> stateDescription = doneState
            }
        },
    ) { text ->
        Box {
            ModuleEmoji(if (closed) "🔒" else "💬", FamSize.Title)
            if (state.commented && !closed) FootTickMark(Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-5).dp))
        }
        if (!iconsOnly) {
            Spacer(Modifier.width(if (state.commented && !closed) FootIconGap + 4.dp else FootIconGap))
            Text(word, style = FootWord, color = text, maxLines = 1)
        }
    }
}

/** The round ✓ of 15 dp on 💬: « déjà commenté » never rests on the color alone (rule 4). */
@Composable
private fun FootTickMark(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(FootTick)
            .background(Fam.FaitTrait, CircleShape)
            .border(1.5.dp, Fam.Cream, CircleShape),
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = Fam.Cream, modifier = Modifier.size(FootTick - 5.dp))
    }
}
