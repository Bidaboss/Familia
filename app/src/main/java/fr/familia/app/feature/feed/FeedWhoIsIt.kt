package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.model.WhoIsItGuess
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.WhoIsItRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.ui.formatTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/*
 * « Qui est-ce ? » dans la gazette (l'admin, 29/11 : « Il faut que le "Qui est-ce ?" apparaisse sur
 * la Gazette »). Les règles de publication ne le prévoyaient pas : le plus simple, une carte quand
 * une nouvelle photo à deviner est posée. La photo en grand, l'indice, « Deviner » ; un toucher ouvre
 * le jeu. J'aime et commentaires comme les autres cartes, sur son fil « whoisit:id ».
 */

/** The photos to guess posted in the window, newest first. */
class WhoIsItFeedSource(private val posts: WhoIsItRepository) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        posts.observeLatest(window.limit).map { list -> whoIsItForFeed(list, window.since).map { WhoIsItFeedCard(it, WhoIsItCommentsGate(posts, it)) } }
}

/** The photos of the gazette: posted since [since]; one just sent, with no server time yet, waits for it. */
fun whoIsItForFeed(list: List<WhoIsItPost>, since: Instant): List<WhoIsItPost> =
    list.filter { it.createdAt?.isBefore(since) == false }

/**
 * The comments of a photo to guess open once I answered, and always to its author and the admin
 * (PRODUIT, 29/11): before, a comment could give the answer away. Shown only: the rules let the
 * family read the thread (a comfort, not a strong secret).
 */
class WhoIsItCommentsGate(private val posts: WhoIsItRepository?, private val post: WhoIsItPost) : FeedCommentsGate {
    @Composable
    override fun isOpen(env: FeedSocialEnv): Boolean {
        val me = env.me.id
        if (post.authorId == me || LocalIsOwner.current) return true
        val flow = remember(post.id, posts) { posts?.observeGuesses(post.id)?.catch { emit(emptyList()) } ?: flowOf(emptyList()) }
        val guesses by flow.collectAsStateWithLifecycle(initialValue = emptyList())
        return whoIsItAnswered(guesses, me)
    }
}

/** Whether [memberId] gave a guess (« Je ne sais pas » counts): the guesses are read only after one's own. */
fun whoIsItAnswered(guesses: List<WhoIsItGuess>, memberId: String): Boolean = guesses.any { it.memberId == memberId }

class WhoIsItFeedCard(val post: WhoIsItPost, private val gate: FeedCommentsGate? = null) : FeedCard {
    override val key: String = "whoisit:${post.id}"

    /** J'aime and comments on its thread, like every card. */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_who_is_it, commentsGate = gate)
    override val at: Instant = post.createdAt ?: Instant.EPOCH
    override val authorId: String = post.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenWhoIsIt(post.id) }
        FeedCardShell(
            tag = FeedTag.WhoIsIt,
            tone = FeedTone.Peach,
            onOpen = open,
            header = {
                FeedHeader(
                    member = context.member(post.authorId),
                    name = context.member(post.authorId)?.firstName ?: post.authorName,
                    action = stringResource(R.string.feed_action_who_is_it),
                    emoji = "🕵️",
                    time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
                )
            },
        ) {
            if (post.hint.isNotBlank()) {
                Text(post.hint, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            FeedPhotos(listOf(post.photoPath))
            if (!context.readOnly) {
                FilledTonalButton(onClick = open, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.feed_who_is_it_guess), fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
