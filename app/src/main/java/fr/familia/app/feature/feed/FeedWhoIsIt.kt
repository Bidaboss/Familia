package fr.familia.app.feature.feed

import fr.familia.app.core.photo.StorageImage
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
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
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.ui.formatTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant

/*
 * « Qui est-ce ? » dans la gazette (l'admin, 29/11 : « Il faut que le "Qui est-ce ?" apparaisse sur
 * la Gazette »). Les règles de publication ne le prévoyaient pas : le plus simple, une carte quand
 * une nouvelle photo à deviner est posée. La photo en grand, l'indice, « 🔒 Dévoilé dans n jours »
 * puis « ✅ Dévoilé ! » (récit 131), « Deviner » ; un toucher ouvre le jeu. J'aime et commentaires
 * comme les autres cartes, sur son fil « whoisit:id ».
 */

/** The photos to guess posted in the window, newest first. */
class WhoIsItFeedSource(private val posts: WhoIsItRepository) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        posts.observeLatest(window.limit).map { list -> whoIsItForFeed(list, window.since).map { WhoIsItFeedCard(it) } }
}

/** The photos of the gazette: posted since [since]; one just sent, with no server time yet, waits for it. */
fun whoIsItForFeed(list: List<WhoIsItPost>, since: Instant): List<WhoIsItPost> =
    list.filter { it.createdAt?.isBefore(since) == false }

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

/** What the button of the card says: guess, see my answer before the reveal, see them all after. */
enum class WhoIsItCardAction { Guess, Mine, See }

fun whoIsItCardAction(post: WhoIsItPost, meId: String, now: Instant): WhoIsItCardAction = when {
    post.isRevealed(now) -> WhoIsItCardAction.See
    post.authorId == meId || meId in post.guessers -> WhoIsItCardAction.Mine
    else -> WhoIsItCardAction.Guess
}

class WhoIsItFeedCard(val post: WhoIsItPost) : FeedCard {
    override val key: String = "whoisit:${post.id}"

    /** J'aime and comments on its thread, like every card. */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_who_is_it, commentsGate = WhoIsItCommentsGate(post))
    override val at: Instant = post.createdAt ?: Instant.EPOCH
    override val authorId: String = post.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenWhoIsIt(post.id) }
        val now = rememberNow(post)
        val revealed = post.isRevealed(now)
        // The « ticket » v2 (spec-tuiles-gazette-v2 §5, 04/12): the question, the mystery photo, the answer as a pill.
        GazetteMemberTicket(
            member = context.member(post.authorId),
            name = context.member(post.authorId)?.firstName ?: post.authorName,
            subtitle = stringResource(R.string.gazette_action_who_is_it) + " · " + formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
            emoji = "🕵️",
            onOpen = open,
        ) {
            val inks = LocalGazettePalette.current
            if (post.hint.isNotBlank()) {
                Text(post.hint, style = GazettePostStyle, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
            }
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp))) {
                StorageImage(post.photoPath, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                if (!revealed) {
                    Text(
                        "?",
                        color = Color.White,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Black,
                            shadow = androidx.compose.ui.graphics.Shadow(fr.familia.app.core.theme.FamGazette.TextShadow, androidx.compose.ui.geometry.Offset(0f, 2f), 8f),
                        ),
                        modifier = Modifier.align(Alignment.Center).clearAndSetSemantics { },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(whoIsItStatus(post, now), color = inks.softText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            val action = whoIsItCardAction(post, context.me.id, now)
            if (!context.readOnly || action == WhoIsItCardAction.See) {
                val label = when (action) {
                    WhoIsItCardAction.Guess -> R.string.feed_who_is_it_guess
                    WhoIsItCardAction.Mine -> R.string.feed_who_is_it_mine
                    WhoIsItCardAction.See -> R.string.feed_who_is_it_see
                }
                Spacer(Modifier.height(8.dp))
                // A pill of 44 in its 56 of touch (spec §9), the chip colors of the tile.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(role = Role.Button, onClick = open),
                ) {
                    Text(
                        stringResource(label),
                        color = inks.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .border(1.dp, inks.chipEdge, RoundedCornerShape(22.dp))
                            .background(inks.chip, RoundedCornerShape(22.dp))
                            .wrapContentHeight(Alignment.CenterVertically)
                            .padding(horizontal = 14.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
