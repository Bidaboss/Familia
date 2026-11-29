package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
        posts.observeLatest(window.limit).map { list -> whoIsItForFeed(list, window.since).map(::WhoIsItFeedCard) }
}

/** The photos of the gazette: posted since [since]; one just sent, with no server time yet, waits for it. */
fun whoIsItForFeed(list: List<WhoIsItPost>, since: Instant): List<WhoIsItPost> =
    list.filter { it.createdAt?.isBefore(since) == false }

class WhoIsItFeedCard(val post: WhoIsItPost) : FeedCard {
    override val key: String = "whoisit:${post.id}"

    /** J'aime and comments on its thread, like every card. */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_who_is_it)
    override val at: Instant = post.createdAt ?: Instant.EPOCH
    override val authorId: String = post.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenWhoIsIt(post.id) }
        FeedCardShell(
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
