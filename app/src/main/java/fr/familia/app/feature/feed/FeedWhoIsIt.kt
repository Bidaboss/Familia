package fr.familia.app.feature.feed

import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamEmoji
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.photo.StorageImage
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.WhoIsItRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.model.whoIsItDaysLeft
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inTitleFont
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.ui.formatTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.Instant

/*
 * « Qui est-ce ? » dans la gazette (l'admin, 29/11 : « Il faut que le "Qui est-ce ?" apparaisse sur
 * la Gazette »). Les règles de publication ne le prévoyaient pas : le plus simple, une carte quand
 * une nouvelle photo à deviner est posée. La photo en grand, l'indice, « 🔒 Dévoilé dans n jours »
 * puis « ✅ Dévoilé ! » (récit 131), « Deviner » ; un toucher ouvre le jeu. J'aime et commentaires
 * comme les autres cartes, sur son fil « whoisit:id ». Au dévoilement, la même carte remonte.
 */

/**
 * The photos to guess of the window, posted or revealed in it. Each one comes back up at its reveal,
 * once (CADRAGE-1, 01/01), even with the gazette open at that moment.
 */
class WhoIsItFeedSource(private val posts: WhoIsItRepository, private val clock: () -> Instant = Instant::now) : FeedSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        // Posted before the window but revealed in it: « les dernières photos » would miss them.
        val revealed = posts.observeRevealSince(window.since).catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        return combine(posts.observeLatest(window.limit), revealed) { latest, others -> (latest + others).distinctBy { it.id } }
            .flatMapLatest { list ->
                flow {
                    while (true) {
                        val now = clock()
                        emit(whoIsItForFeed(list, window.since, now))
                        val next = list.mapNotNull { it.revealAt }.filter { it.isAfter(now) }.minOrNull() ?: break
                        delay(Duration.between(now, next).toMillis() + 1_000)
                    }
                }
            }
    }
}

/**
 * When the card of [post] stands in la gazette: when it was posted, then, once revealed, at its
 * reveal, on its date or early: the same card comes back up, never a second one. A photo from before
 * v2 (no reveal) stays where it was posted; null for one just sent, with no server time yet.
 */
fun whoIsItFeedAt(post: WhoIsItPost, now: Instant): Instant? {
    val posted = post.createdAt ?: return null
    return post.revealAt?.takeIf { post.isRevealed(now) && it.isAfter(posted) } ?: posted
}

/** The cards of the gazette: the photos that stand in it since [since]. */
fun whoIsItForFeed(list: List<WhoIsItPost>, since: Instant, now: Instant): List<WhoIsItFeedCard> =
    list.mapNotNull { post -> whoIsItFeedAt(post, now)?.takeIf { !it.isBefore(since) }?.let { WhoIsItFeedCard(post, it) } }

/**
 * The comments of a photo to guess open at the reveal, and always to its author and the admin
 * (récit 131): before, a comment could give the answer away. Shown only: the rules let the family
 * read the thread (a comfort, not a strong secret).
 */
class WhoIsItCommentsGate(private val post: WhoIsItPost) : FeedCommentsGate {
    @Composable
    override fun isOpen(env: FeedSocialEnv): Boolean {
        if (post.authorId == env.me.id || LocalIsOwner.current) return true
        return post.isRevealed(rememberNow(post))
    }
}

/** The time, again at the reveal of [post], so that a card left open changes on its own. */
@Composable
private fun rememberNow(post: WhoIsItPost): Instant {
    var now by remember(post.revealAt) { mutableStateOf(Instant.now()) }
    LaunchedEffect(post.revealAt) {
        val wait = post.revealAt?.let { Duration.between(Instant.now(), it).toMillis() } ?: 0L
        if (wait > 0) {
            delay(wait + 1_000)
            now = Instant.now()
        }
    }
    return now
}

/** « 🔒 Dévoilé dans 3 jours », « 🔒 Dévoilé demain à 18 h », then « ✅ Dévoilé ! ». */
@Composable
fun whoIsItStatus(post: WhoIsItPost, now: Instant): String {
    val at = post.revealAt
    if (at == null || post.isRevealed(now)) return stringResource(R.string.who_is_it_revealed)
    val time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime())
    return when (val days = whoIsItDaysLeft(at, now, FAMILY_ZONE)) {
        0L -> stringResource(R.string.who_is_it_locked_today, time)
        1L -> stringResource(R.string.who_is_it_locked_tomorrow, time)
        else -> pluralStringResource(R.plurals.who_is_it_locked_days, days.toInt(), days.toInt())
    }
}

/**
 * How many answered (l'admin, 19/12 : « quand une personne a répondu, il faut indiquer x personnes ont
 * répondu ») : the number only, never who nor what, so the game stays a secret until the reveal.
 * The author never guesses; left out all the same.
 */
fun whoIsItAnsweredCount(post: WhoIsItPost): Int = post.guessers.distinct().count { it != post.authorId }

/** What the button of the card says: guess, see my answer before the reveal, see them all after. */
enum class WhoIsItCardAction { Guess, Mine, See }

fun whoIsItCardAction(post: WhoIsItPost, meId: String, now: Instant): WhoIsItCardAction = when {
    post.isRevealed(now) -> WhoIsItCardAction.See
    post.authorId == meId || meId in post.guessers -> WhoIsItCardAction.Mine
    else -> WhoIsItCardAction.Guess
}

class WhoIsItFeedCard(
    val post: WhoIsItPost,
    /** Where it stands in la gazette (whoIsItFeedAt): when posted, then at its reveal. */
    override val at: Instant = post.createdAt ?: Instant.EPOCH,
) : FeedCard {
    override val key: String = "whoisit:${post.id}"

    /** J'aime and comments on its thread, like every card. */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_who_is_it, commentsGate = WhoIsItCommentsGate(post))
    override val authorId: String = post.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenWhoIsIt(post.id) }
        val now = rememberNow(post)
        val revealed = post.isRevealed(now)
        // Back up at its reveal, its band says so: « lance » at that time would be wrong.
        val backUp = post.createdAt?.isBefore(at) == true
        // The « ticket » v2 (spec-tuiles-gazette-v2 §5, 04/12): the question, the mystery photo, the answer as a pill.
        GazetteMemberTicket(
            member = context.member(post.authorId),
            name = context.member(post.authorId)?.firstName ?: post.authorName,
            subtitle = stringResource(if (backUp) R.string.gazette_action_who_is_it_revealed else R.string.gazette_action_who_is_it) + " · " + formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
            emoji = "🕵️",
            onOpen = open,
        ) {
            val inks = LocalGazettePalette.current
            if (post.hint.isNotBlank()) {
                Text(post.hint, style = GazettePostStyle, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
            }
            Box(Modifier.fillMaxWidth().height(190.dp).clip(FamGazetteShapes.Photo)) {
                StorageImage(post.photoPath, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                if (!revealed) {
                    Text(
                        "?",
                        color = Fam.OnDark,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = FamEmoji.Poster,
                            fontWeight = FontWeight.Black,
                            shadow = androidx.compose.ui.graphics.Shadow(Fam.PhotoShade.copy(alpha = 0.30f), androidx.compose.ui.geometry.Offset(0f, 2f), 8f),
                        ).inTitleFont(),
                        modifier = Modifier.align(Alignment.Center).clearAndSetSemantics { },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(whoIsItStatus(post, now), color = inks.softText, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
            val answered = whoIsItAnsweredCount(post)
            if (answered > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    pluralStringResource(R.plurals.feed_who_is_it_answered, answered, answered),
                    color = inks.softText,
                    fontSize = FamSize.Note,
                )
            }
            val action = whoIsItCardAction(post, context.me.id, now)
            if (!context.readOnly || action == WhoIsItCardAction.See) {
                val label = when (action) {
                    WhoIsItCardAction.Guess -> R.string.feed_who_is_it_guess
                    WhoIsItCardAction.Mine -> R.string.feed_who_is_it_mine
                    WhoIsItCardAction.See -> R.string.feed_who_is_it_see
                }
                Spacer(Modifier.height(8.dp))
                GazetteAnswer(stringResource(label), onClick = open)
            }
        }
    }
}
