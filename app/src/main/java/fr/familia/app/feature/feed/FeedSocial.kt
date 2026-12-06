package fr.familia.app.feature.feed

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.EventCommentRepository
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.data.RecipeRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.rememberTick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * La gazette, mini réseau social (récit 115, brief §4): under every card, « ♡ J'aime » and « 💬
 * Commenter » with their counters, the 2 latest comments, and the field « Écrire un commentaire… »
 * that opens in the card itself. A touch on the counter of comments, or on the card, opens it.
 * The J'aime live on the thread of the card (gazetteThreads); the comments too, except for the
 * cards that already had theirs (an event, a recipe): one conversation per thing, never two.
 */

/** A comment as the card shows it. */
data class FeedCommentLine(val authorName: String, val text: String)

/** What the card shows of its comments: how many in all, and the 2 latest, oldest first. */
data class FeedCommentsState(val count: Int, val last: List<FeedCommentLine>)

/** The comments a card already had before the gazette (an event, a recipe). */
interface FeedOwnComments {
    fun observe(): Flow<FeedCommentsState>
    suspend fun add(text: String, me: Member)
}

/** The comments of an event (récit 28): the 2 latest live, the count read once per change. */
class EventOwnComments(private val repository: EventCommentRepository, private val eventId: String) : FeedOwnComments {
    override fun observe(): Flow<FeedCommentsState> = repository.observe(eventId, FEED_COMMENTS_SHOWN).map { page ->
        val count = try {
            repository.count(eventId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        FeedCommentsState(count ?: page.comments.size, page.comments.map { FeedCommentLine(it.authorName, it.text) })
    }

    override suspend fun add(text: String, me: Member) = repository.add(eventId, text, me)
}

/** The comments of a recipe (récit 66), as the card already read them. */
class RecipeOwnComments(private val repository: RecipeRepository, private val recipeId: String) : FeedOwnComments {
    override fun observe(): Flow<FeedCommentsState> = repository.observeComments(recipeId).map { all ->
        FeedCommentsState(all.size, all.takeLast(FEED_COMMENTS_SHOWN).map { FeedCommentLine(it.authorName, it.text) })
    }

    override suspend fun add(text: String, me: Member) = repository.addComment(recipeId, text, me)
}

/**
 * How a card is liked and commented: its thread ([threadId], see gazetteThreadId), and where its
 * comments are: its [own] ones, the thread's when [commentable], or none (an event whose comments
 * are off in Administration: J'aime only).
 */
class FeedSocial(
    val threadId: String,
    val own: FeedOwnComments? = null,
    val commentable: Boolean = true,
    /** The title of its detail (brief §4, D1 à D9), opened by the counter of comments. */
    @StringRes val title: Int = R.string.feed_detail_title,
    /** Its detail lies on black (photos and films, brief §3): « un seul fond noir ». */
    val dark: Boolean = false,
    /** Whether I may read and write its comments yet; null: always (every card but « Qui est-ce ? »). */
    val commentsGate: FeedCommentsGate? = null,
)

/**
 * Comments closed until something happens: « Qui est-ce ? » shows its comments once revealed, and
 * always to its author and the admin (récit 131), so a comment never gives the answer away.
 */
interface FeedCommentsGate {
    @Composable
    fun isOpen(env: FeedSocialEnv): Boolean
}

/** Whether the comments of [social] are open to me; true without a gate. */
@Composable
internal fun commentsOpen(social: FeedSocial, env: FeedSocialEnv): Boolean = social.commentsGate?.isOpen(env) ?: true

/** « Les commentaires s'ouvrent au dévoilement », in place of the comments while they are closed. */
@Composable
internal fun FeedCommentsClosed(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.feed_comments_after_answer),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 8.dp),
    )
}

/** What the bar needs from the app, provided by the gazette around its cards. */
class FeedSocialEnv(
    val threads: GazetteThreadRepository,
    val comments: EventCommentRepository?,
    val me: Member,
    /** « Voir comme »: the counters show, nothing is written. */
    val readOnly: Boolean,
    /** For the comments of a detail (their ViewModel reads the family); null in the previews. */
    val container: AppContainer? = null,
)

/** Null outside the gazette (or without Firebase): the cards draw no bar. */
val LocalFeedSocialEnv = staticCompositionLocalOf<FeedSocialEnv?> { null }

/** The social part of the card being drawn, set by the gazette around each card. */
val LocalFeedCardSocial = staticCompositionLocalOf<FeedSocial?> { null }

/**
 * The look of the bar in a tile of its own (tuiles photos et envies, 04/12): J'aime and Commenter as
 * two pills of [pillHeight] sharing the width, drawn in their 56 dp of touch, their text [ink]; who
 * reacted and the last comments in [textInk]. No line over the bar.
 */
data class FeedBarLook(
    val pill: Color,
    val ink: Color,
    val textInk: Color,
    val pillHeight: androidx.compose.ui.unit.Dp = 48.dp,
    /** A thin line over the buttons, 10 dp from them (the event, maquette tuiles-compact-v1). */
    val divider: Boolean = false,
    /** The foot of a « ticket » v2 tile (spec-tuiles-gazette-v2 §6): one line, the pill of reactions on the right. */
    val ticket: Boolean = false,
)

/** The [FeedBarLook] of the tile being drawn; null: the bar of every card. */
val LocalFeedBarLook = staticCompositionLocalOf<FeedBarLook?> { null }

/** Opens the detail of the card being drawn, with all its comments; null: the card has no detail of its own. */
val LocalFeedCardDetail = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Two comments under a card (brief §4: « les 2 derniers commentaires »). */
const val FEED_COMMENTS_SHOWN = 2

/** A comment of the gazette: 1 to 500 characters (règles Firestore, isCommentText). */
const val FEED_COMMENT_MAX = 500

/** The reactions of [thread], the most given first, then in the order of the six: the pile under the buttons. */
fun reactionSummary(thread: GazetteThread): List<String> =
    thread.reactions.values.groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { GazetteReactions.indexOf(it.key) })
        .map { it.key }

/** The bar under a card: J'aime, Commenter, the 2 latest comments, and the field once opened. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun FeedSocialBar(
    social: FeedSocial,
    env: FeedSocialEnv,
    onOpen: (() -> Unit)?,
    /** The detail of the card (its thread's comments); the cards with comments of their own open their page. */
    onDetail: (() -> Unit)? = null,
    /** In the detail itself: the J'aime only, the comments are under it in full. */
    inDetail: Boolean = false,
) {
    // Where the counter of comments leads (brief §4): the detail with all of them, or the page that has them.
    val openComments: (() -> Unit)? = if (social.own == null && onDetail != null) {
        // The detail opened from a comment lands on the comments (l'admin, 06/12).
        { FeedDetailOpen.toComments = true; onDetail() }
    } else if (social.own == null) {
        onOpen
    } else {
        onOpen
    }
    val threadFlow = remember(social.threadId, env.threads) { env.threads.observe(social.threadId).catch { emit(GazetteThread()) } }
    val thread by threadFlow.collectAsStateWithLifecycle(initialValue = GazetteThread())
    val ownFlow: Flow<FeedCommentsState?> = remember(social) { social.own?.observe()?.catch { emit(FeedCommentsState(0, emptyList())) } ?: flowOf(null) }
    val own by ownFlow.collectAsStateWithLifecycle(initialValue = null)
    // Closed comments (« Qui est-ce ? » before my answer): no count, no last ones, no field.
    val open = commentsOpen(social, env)
    val comments = if (!open) {
        FeedCommentsState(0, emptyList())
    } else if (social.own != null) {
        own ?: FeedCommentsState(0, emptyList())
    } else {
        FeedCommentsState(thread.commentCount, thread.last.map { FeedCommentLine(it.authorName, it.text) })
    }
    val canComment = open && !env.readOnly && (social.own != null || (social.commentable && env.comments != null))
    val mine = thread.reactionOf(env.me.id)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val failed = stringResource(R.string.feed_social_failed)
    var choosing by remember { mutableStateOf(false) }
    var whoLiked by remember { mutableStateOf(false) }
    // Not saved: leaving the gazette for another menu closes an unused field (l'admin, 06/12).
    var writing by remember(social.threadId) { mutableStateOf(false) }
    val tick = rememberTick()
    fun react(reaction: String?) {
        // A J'aime given or a reaction chosen vibrates; taking one back does not.
        if (reaction != null) tick()
        scope.launch {
            try {
                env.threads.react(social.threadId, env.me.id, reaction)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    if (inDetail) {
        // In the detail (fiche D1, retour du 26/11): one large button « ♡ J'aime ».
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            DetailLikeButton(mine, env.readOnly) { reaction -> react(reaction) }
            // Who reacted (maquette du 04/12): under the button, as on the cards.
            if (thread.reactions.isNotEmpty()) {
                ReactorsSummary(thread, env.me.id, if (LocalFeedDetailDark.current) DetailCream else BarInk, slim = false) { whoLiked = true }
            }
        }
        if (whoLiked) WhoReactedSheet(thread, onClose = { whoLiked = false })
        return
    }
    val send: suspend (String) -> Boolean = { text ->
        try {
            if (social.own != null) {
                social.own.add(text, env.me)
            } else {
                env.comments?.add(social.threadId, text, env.me)
            }
            writing = false
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
            false
        }
    }
    val look = LocalFeedBarLook.current
    if (look?.ticket == true) {
        // The tiles « ticket » v2 (spec-tuiles-gazette-v2 §5 and §6): the last comment under the
        // content, a thin line over it; then the line of the foot and the foot itself.
        val palette = LocalGazettePalette.current
        Column(Modifier.fillMaxWidth()) {
            comments.last.lastOrNull()?.let { line ->
                Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(palette.thinRule))
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .then(if (openComments != null) Modifier.combinedClickable(onClick = openComments) else Modifier)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides palette.commentText) {
                        FeedCommentText(line)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
            Box {
                GazetteMemberFoot(
                    mine = mine,
                    likeLabel = likeLabel(mine),
                    spoken = likeSpoken(mine),
                    readOnly = env.readOnly,
                    comment = if (social.own != null || social.commentable) (if (canComment) ({ writing = true }) else openComments ?: {}) else null,
                    reactions = reactionSummary(thread),
                    reactionCount = thread.reactions.size,
                    commentCount = comments.count,
                    onLike = { react(if (mine == null) GazetteReactions.first() else null) },
                    onChoose = { choosing = true },
                    onWho = if (thread.reactions.isNotEmpty()) ({ whoLiked = true }) else openComments,
                )
                if (choosing) {
                    ReactionPicker(
                        mine = mine,
                        onPick = { reaction ->
                            choosing = false
                            react(if (reaction == mine) null else reaction)
                        },
                        onDismiss = { choosing = false },
                    )
                }
            }
            if (writing && canComment) {
                Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) { FeedCommentField(onSend = send, onClose = { writing = false }) }
            }
        }
        if (whoLiked) WhoReactedSheet(thread, onClose = { whoLiked = false })
        return
    }
    val ink = look?.ink ?: BarInk
    val textInk = look?.textInk ?: BarInk
    val style = if (look != null) BarStyle.copy(fontSize = 16.sp) else BarStyle
    val pillHeight = look?.pillHeight ?: BAR_PILL
    // In a tile of its own, J'aime and Commenter share the width and the text under them takes its ink.
    fun Modifier.wide(scope: androidx.compose.foundation.layout.RowScope): Modifier = if (look != null) with(scope) { this@wide.weight(1f) } else this
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides (if (look != null) textInk else androidx.compose.material3.LocalContentColor.current),
    ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (look == null || look.divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (look?.divider == true) Spacer(Modifier.height(4.dp))
        // J'aime and Commenter on one line; who reacted under them (maquette du 04/12).
        // In a cream card (« Question de la semaine »), J'aime and Commenter are pills of 44 dp drawn in their 56 dp.
        val pill = look?.pill ?: LocalFeedBarPill.current
        FlowRow(
            verticalArrangement = Arrangement.Center,
            horizontalArrangement = Arrangement.spacedBy(if (pill != null) 8.dp else 0.dp),
            maxItemsInEachRow = if (look != null) 2 else Int.MAX_VALUE,
        ) {
            val likeLabel = likeLabel(mine)
            val spoken = likeSpoken(mine)
            val chooseLabel = stringResource(R.string.feed_social_choose)
            Box(Modifier.wide(this)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (look != null) Arrangement.Center else Arrangement.Start,
                    modifier = Modifier
                        .then(if (look != null) Modifier.fillMaxWidth() else Modifier)
                        .heightIn(min = 56.dp)
                        .widthIn(min = 56.dp)
                        .clip(FamRadius.CardShape)
                        .barPill(pill, pillHeight)
                        .then(
                            if (env.readOnly) {
                                Modifier
                            } else {
                                // A touch gives (or takes back) ❤️; a long press chooses among the six (04/12).
                                Modifier.combinedClickable(
                                    onClick = { react(if (mine == null) GazetteReactions.first() else null) },
                                    onLongClick = { choosing = true },
                                )
                            },
                        )
                        .padding(horizontal = 8.dp)
                        .clearAndSetSemantics {
                            contentDescription = spoken
                            if (!env.readOnly) {
                                role = Role.Button
                                customActions = listOf(CustomAccessibilityAction(chooseLabel) { choosing = true; true })
                            }
                        },
                ) {
                    // « ♡ J'aime », then « ❤️ Tu as réagi » (maquette du 04/12): 18 sp, bold, dark brown.
                    Text(mine ?: "♡", style = style, color = ink)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        likeLabel,
                        style = style,
                        color = ink,
                        maxLines = if (look != null) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (look != null) Modifier.weight(1f, fill = false) else Modifier,
                    )
                }
                if (choosing) {
                    ReactionPicker(
                        mine = mine,
                        onPick = { reaction ->
                            choosing = false
                            react(if (reaction == mine) null else reaction)
                        },
                        onDismiss = { choosing = false },
                    )
                }
            }
            if (!inDetail && (social.own != null || social.commentable)) {
                val commentLabel = stringResource(R.string.feed_comment)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (look != null) Arrangement.Center else Arrangement.Start,
                    modifier = Modifier
                        .wide(this)
                        .heightIn(min = 56.dp)
                        .clip(FamRadius.CardShape)
                        .barPill(pill, pillHeight)
                        .then(
                            when {
                                // 💬 opens the field in the card (brief §4); without it, the card.
                                canComment -> Modifier.combinedClickable(onClick = { writing = true })
                                openComments != null -> Modifier.combinedClickable(onClick = openComments)
                                else -> Modifier
                            },
                        )
                        .padding(horizontal = 8.dp)
                        .clearAndSetSemantics {
                            contentDescription = commentLabel
                            role = Role.Button
                        },
                ) {
                    // « 💬 2 Commenter » (prototype).
                    Text("💬", style = style, color = ink)
                    Spacer(Modifier.width(8.dp))
                    if (comments.count > 0) {
                        Text("${comments.count}", style = style, color = ink)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(commentLabel, style = style, color = ink, maxLines = if (look != null) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (thread.reactions.isNotEmpty()) {
            // « ❤️😂👏 Noé, Inès et 4 autres »: who gave which reaction.
            ReactorsSummary(thread, env.me.id, textInk) { whoLiked = true }
        }
        if (!inDetail) {
            // The 2 last comments; a touch opens the card with all of them (brief §4).
            val shown = comments.last.takeLast(FEED_COMMENTS_SHOWN)
            if (shown.isNotEmpty()) {
                val allLabel = pluralStringResource(R.plurals.feed_comment_count, comments.count, comments.count)
                Column(
                    if (openComments != null) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(FamRadius.SmallShape)
                            .combinedClickable(onClickLabel = allLabel, onClick = openComments)
                    } else {
                        Modifier
                    },
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) { shown.forEach { FeedCommentText(it) } }
            }
        }
        if (whoLiked) WhoReactedSheet(thread, onClose = { whoLiked = false })
        if (!inDetail && writing && canComment) FeedCommentField(onSend = send, onClose = { writing = false })
    }
    }
}

/** « J'aime », or « Tu as réagi » once I reacted (maquette du 04/12). */
@Composable
private fun likeLabel(mine: String?): String =
    stringResource(if (mine == null) R.string.feed_social_like else R.string.feed_social_reacted)

/** What a reader of the screen says of the button: « J'aime », or « Ta réaction : Rire. Touche pour la retirer ». */
@Composable
private fun likeSpoken(mine: String?): String =
    if (mine == null) stringResource(R.string.feed_social_like) else stringResource(R.string.feed_social_reacted_spoken, stringResource(reactionLabel(mine)))

/**
 * « ♡ J'aime » across the detail (56 dp, radius 28): very dark grey with a lighter outline on the
 * black, the color of the cards on the background of the theme. A touch gives (or takes back) ❤️, a
 * long press chooses among the six.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailLikeButton(mine: String?, readOnly: Boolean, onReact: (String?) -> Unit) {
    val dark = LocalFeedDetailDark.current
    val background = if (dark) Color(0xFF2A2622) else MaterialTheme.colorScheme.surfaceVariant
    val outline = if (dark) Color(0xFF4A433C) else MaterialTheme.colorScheme.outlineVariant
    val ink = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    val likeLabel = likeLabel(mine)
    val spoken = likeSpoken(mine)
    val chooseLabel = stringResource(R.string.feed_social_choose)
    var choosing by remember { mutableStateOf(false) }
    val shape = FamRadius.Circle
    Box {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(shape)
                .background(background)
                .border(2.dp, outline, shape)
                .then(
                    if (readOnly) {
                        Modifier
                    } else {
                        Modifier.combinedClickable(
                            onClick = { onReact(if (mine == null) GazetteReactions.first() else null) },
                            onLongClick = { choosing = true },
                        )
                    },
                )
                .clearAndSetSemantics {
                    contentDescription = spoken
                    if (!readOnly) {
                        role = Role.Button
                        customActions = listOf(CustomAccessibilityAction(chooseLabel) { choosing = true; true })
                    }
                },
        ) {
            Text(mine ?: "♡", style = BarStyle, color = ink)
            Spacer(Modifier.width(8.dp))
            Text(likeLabel, style = BarStyle, color = ink)
        }
        if (choosing) {
            ReactionPicker(
                mine = mine,
                onPick = { reaction ->
                    choosing = false
                    onReact(if (reaction == mine) null else reaction)
                },
                onDismiss = { choosing = false },
            )
        }
    }
}

/** The ink and the size of the bar (prototype: 18 sp, 700, #3A2A1A). */
private val BarInk = Fam.Ink

/** The height of a pill of the bar, drawn in the middle of its 56 dp of touch. */
private val BAR_PILL = 44.dp

/** A pill of [pill] (44 dp high, rounded) behind a button of the bar, with room on its sides. */
private fun Modifier.barPill(pill: Color?, height: androidx.compose.ui.unit.Dp = BAR_PILL): Modifier = if (pill == null) {
    this
} else {
    drawBehind {
        val h = height.toPx().coerceAtMost(size.height)
        drawRoundRect(pill, topLeft = Offset(0f, (size.height - h) / 2), size = Size(size.width, h), cornerRadius = CornerRadius(h / 2))
    }.padding(horizontal = 6.dp)
}
private val BarStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)

/** A member of the family, for « Qui a réagi »: their photo and first name; given by the gazette. */
val LocalFeedMember = staticCompositionLocalOf<(String) -> Member?> { { null } }

/** « Camille Trop beau ! »: who in bold, then what, 2 lines at most (brief §4, « texte tronqué »). */
@Composable
fun FeedCommentText(line: FeedCommentLine) {
    Text(
        buildAnnotatedString {
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(line.authorName)
            pop()
            append(" ")
            append(line.text.replace(Regex("\\s+"), " "))
        },
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** « Écrire un commentaire… » in the card, focused at once, with its send button (56 dp). */
@Composable
private fun FeedCommentField(onSend: suspend (String) -> Boolean, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Focus once given, then lost with nothing written (a tap elsewhere): the field goes away.
    var hadFocus by remember { mutableStateOf(false) }
    val send = {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty() && !sending) {
            sending = true
            scope.launch {
                if (onSend(trimmed)) text = ""
                sending = false
            }
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.length <= FEED_COMMENT_MAX) text = it },
        placeholder = { Text(stringResource(R.string.feed_social_field)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() }),
        trailingIcon = {
            IconButton(onClick = { send() }, enabled = text.isNotBlank() && !sending, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.feed_social_send))
            }
        },
        maxLines = 4,
        shape = FamRadius.CardShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .focusRequester(focus)
            .onFocusChanged { state ->
                if (state.isFocused) hadFocus = true else if (hadFocus && text.isBlank() && !sending) onClose()
            },
    )
}
