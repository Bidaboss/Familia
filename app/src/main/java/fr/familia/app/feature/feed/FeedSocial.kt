package fr.familia.app.feature.feed

import fr.familia.app.core.ui.UnsavedWork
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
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
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inLabelFont
import fr.familia.app.core.ui.AppMessages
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
    /** In the detail itself: the same foot, the comments in full under it (état O, récit 157). */
    inDetail: Boolean = false,
    /** The album viewer keeps its large J'aime alone (hors du pied commun, règle 21 du récit 157). */
    inViewer: Boolean = false,
    /** A button of the card itself that opens the field, like Commenter (« Lui souhaiter », 19/12). */
    writeRequest: FeedWriteRequest? = null,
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
    val failed = stringResource(R.string.feed_social_failed)
    var whoLiked by remember { mutableStateOf(false) }
    // Not saved: leaving the gazette for another menu closes an unused field (l'admin, 06/12). What was
    // written is kept by tile (GAZ-105, AUDIT-35): scrolled away and back, the field is there with it.
    var draft by rememberSaveable(social.threadId) { mutableStateOf("") }
    var writing by remember(social.threadId) { mutableStateOf(draft.isNotBlank()) }
    // Only a touch opens the keyboard, not a tile that comes back on screen.
    var focusField by remember(social.threadId) { mutableStateOf(false) }
    val write = {
        focusField = true
        writing = true
    }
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
                AppMessages.say(failed)
            }
        }
    }
    if (inViewer) {
        // The album viewer (inchangée): one large button « ♡ J'aime ».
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
    val memberOf = LocalFeedMember.current
    val reactors = reactorsText(reactorsLine(thread, env.me.id, stringResource(R.string.feed_reactors_you), memberOf))
    val footComments = when {
        social.own == null && !social.commentable -> FootComments.None
        !open -> FootComments.Closed
        else -> FootComments.Open
    }
    val footState = FootState(
        mine = mine,
        commented = thread.commentedBy(env.me.id),
        reactions = reactionSummary(thread),
        reactors = reactors,
        reactionCount = thread.reactions.size,
        commentCount = comments.count,
        comments = footComments,
        readOnly = env.readOnly,
    )
    if (inDetail) {
        // In the detail (état O): the two same buttons, then the summary; the comments in full under it.
        // Commenter goes down to the field and opens the keyboard, « n commentaires » only goes down.
        val detail = LocalDetailComments.current
        FamSocialFoot(
            state = footState,
            onReact = { react(it) },
            onComment = { detail?.write?.invoke() },
            onWho = if (thread.reactions.isNotEmpty()) ({ whoLiked = true }) else null,
            onComments = detail?.goDown,
            ink = if (LocalFeedDetailDark.current) DetailCream else LocalGazettePalette.current.text,
            summaryBelow = true,
        )
        if (whoLiked) WhoReactedSheet(thread, onClose = { whoLiked = false })
        return
    }
    // Counted for the silent update while it is on screen (REG-101).
    UnsavedWork.Track(draft.isNotBlank())
    val send: suspend (String) -> Boolean = { text ->
        // Emptied as it leaves, put back on a failure: a tile scrolled away meanwhile never offers it twice.
        draft = ""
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
            // The field may have closed on its empty text meanwhile: it opens again with the words.
            draft = text
            writing = true
            AppMessages.say(failed)
            false
        }
    }
    // « Lui souhaiter » (19/12): the same as Commenter, asked from above the foot.
    val asked = writeRequest?.pending == true
    LaunchedEffect(asked) {
        if (asked) {
            writeRequest?.pending = false
            if (canComment) write() else openComments?.invoke()
        }
    }
    // Le pied commun (récit 157): the last comment under the content, a thin line over it; then the
    // line of the summary and the two buttons, the same on every tile.
    val palette = LocalGazettePalette.current
    Column(Modifier.fillMaxWidth()) {
        comments.last.lastOrNull()?.let { line ->
            Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(palette.thinRule))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .then(if (openComments != null) Modifier.combinedClickable(onClickLabel = stringResource(R.string.feed_comments_open), onClick = openComments) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides palette.commentText) {
                    FeedCommentText(line)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        FamSocialFoot(
            state = footState,
            onReact = { react(it) },
            // Commenter: the field in the tile; without one, the comments of the detail (rule 9).
            onComment = { if (canComment) write() else openComments?.invoke() },
            onWho = if (thread.reactions.isNotEmpty()) ({ whoLiked = true }) else null,
            onComments = openComments,
        )
        if (writing && canComment) {
            Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                FeedCommentField(draft, onText = { draft = it }, takeFocus = focusField, onSend = send, onClose = { writing = false })
            }
        }
    }
    if (whoLiked) WhoReactedSheet(thread, onClose = { whoLiked = false })
}

/**
 * A button of a card, above its foot, that opens the field of its comments like Commenter: the
 * « Lui souhaiter » of the birthday (19/12). Handled once by the foot, then put back.
 */
@Stable
class FeedWriteRequest {
    var pending by mutableStateOf(false)
}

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
    val likeLabel = stringResource(R.string.feed_social_like)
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
                            role = Role.Button,
                            onLongClickLabel = chooseLabel,
                            onLongClick = { choosing = true },
                            onClick = { onReact(if (mine == null) GazetteReactions.first() else null) },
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

private val BarStyle: androidx.compose.ui.text.TextStyle
    @Composable @ReadOnlyComposable
    get() = androidx.compose.ui.text.TextStyle(fontSize = FamSize.Title, fontWeight = FontWeight.Bold).inLabelFont()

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

/** « Écrire un commentaire… » in the card, focused at once when touched open ([takeFocus]), with its send button (56 dp). */
@Composable
private fun FeedCommentField(
    text: String,
    onText: (String) -> Unit,
    takeFocus: Boolean,
    onSend: suspend (String) -> Boolean,
    onClose: () -> Unit,
) {
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(takeFocus) { if (takeFocus) runCatching { focus.requestFocus() } }
    // Focus once given, then lost with nothing written (a tap elsewhere): the field goes away.
    var hadFocus by remember { mutableStateOf(false) }
    val send = {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty() && !sending) {
            sending = true
            scope.launch {
                onSend(trimmed)
                sending = false
            }
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.length <= FEED_COMMENT_MAX) onText(it) },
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
