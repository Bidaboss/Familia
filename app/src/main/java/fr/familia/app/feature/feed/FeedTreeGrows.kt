package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.EventCommentRepository
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.model.GoodNews
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Reaction
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import java.time.Instant
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * « L'arbre grandit » (retour du 24/12): the announcement Familia makes when the first member takes
 * part in the défi of the month (goodNews/challenge-{month}), as an automatic tile like the others:
 * the blue band with the month in yellow, the défi in serif, « Voir l'arbre », then the common foot.
 * Its J'aime and comments stay the ones of the announcement, so nothing already given is lost.
 */
class TreeGrowsFeedCard(
    val news: GoodNews,
    private val month: YearMonth,
    private val goodNews: GoodNewsRepository?,
    private val comments: EventCommentRepository?,
) : FeedCard {
    override val key: String = "goodNews:${news.id}"
    override val at: Instant = news.createdAt ?: Instant.EPOCH
    override val authorId: String = news.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        // The announcement itself: all its comments, « Masquer pour moi » and « Supprimer ».
        val open = { navigation.onOpenGoodNews(news.id) }
        val words = remember(news.text) { treeGrowsText(news.text) }
        GazetteTile(
            band = {
                GazetteLightBand(stringResource(R.string.defi_tree_grows_title), gazetteMonthLabel(month), words.emoji, GazetteBand.Auto)
            },
            onOpen = open,
        ) {
            GazetteBody {
                Text(
                    words.title,
                    style = GazettePostStyle.copy(fontSize = FamSize.Band, lineHeight = 25.sp),
                    modifier = Modifier.semantics { heading() },
                )
                // Once the month is over, nobody can take part any more.
                if (words.invitation != null && month == YearMonth.from(context.today)) {
                    Text(
                        words.invitation,
                        color = LocalGazettePalette.current.softText,
                        fontSize = FamSize.Text,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                navigation.onOpenDefi?.let { openDefi ->
                    FamButton(
                        stringResource(R.string.defi_tree_grows_see),
                        onClick = openDefi,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        kind = FamButtonKind.Secondary,
                    )
                }
            }
            GoodNewsFoot(news, goodNews, comments, onOpen = open)
        }
    }
}

/** The announcement cut for its tile: « 🎄 », « Le mois de Noël », « Chacun peut encore participer ! ». */
data class TreeGrowsText(val emoji: String, val title: String, val invitation: String?)

private val TreeGrowsSentence = Regex("""^(\S+) [^:]*[ \u00A0\u202F]: (.+)\. ([^.]+)$""")

/**
 * Cuts the sentence written by the server (celebrateChallenge in tree.ts), of today or of before
 * (« Défi réussi : … »). Another sentence is kept whole.
 */
fun treeGrowsText(text: String): TreeGrowsText {
    val (emoji, title, invitation) = TreeGrowsSentence.find(text.trim())?.destructured ?: return TreeGrowsText("🏆", text, null)
    return TreeGrowsText(emoji, title, invitation)
}

/** Le pied commun J'aime / Commenter (récit 157), on the J'aime and comments a good news has of its own. */
@Composable
private fun GoodNewsFoot(news: GoodNews, goodNews: GoodNewsRepository?, comments: EventCommentRepository?, onOpen: () -> Unit) {
    val env = LocalFeedSocialEnv.current ?: return
    val social = remember(news, comments) {
        FeedSocial(
            threadId = "goodNews:${news.id}",
            own = comments?.let { GoodNewsOwnComments(news, it) },
            commentable = false,
            reactions = goodNewsReactions,
        )
    }
    val ownEnv = remember(news, goodNews, comments, env) {
        FeedSocialEnv(GoodNewsThreads(news, goodNews, comments), env.comments, env.me, env.readOnly, env.container)
    }
    CompositionLocalProvider(LocalFeedCardSocial provides social, LocalFeedSocialEnv provides ownEnv) { FeedCardSocial(onOpen) }
}

/** The reactions of the gazette a good news can keep (the rules refuse 😢 there). */
internal val goodNewsReactions: List<String> = GazetteReactions.filter { reactionOfGoodNews(it) != null }

private fun reactionOfGoodNews(emoji: String): Reaction? = Reaction.entries.firstOrNull { it.emoji == emoji }

/** A good news read as a thread of the gazette; 👍, which the gazette does not have, reads as 👏. */
internal class GoodNewsThreads(
    private val news: GoodNews,
    private val goodNews: GoodNewsRepository?,
    private val comments: EventCommentRepository?,
) : GazetteThreadRepository {
    override fun observe(threadId: String): Flow<GazetteThread> {
        val thread = GazetteThread(
            reactions = news.reactions.mapValues { (_, r) -> (if (r == Reaction.ThumbsUp) Reaction.Clap else r).emoji },
            commentCount = news.commentCount,
        )
        if (comments == null || news.commentCount == 0) return flowOf(thread)
        return comments.observe(news.id, FEED_COMMENTS_SHOWN).map { page -> thread.copy(commenterIds = page.comments.map { it.authorId }.toSet()) }
    }

    override suspend fun react(threadId: String, memberId: String, reaction: String?) {
        goodNews?.react(news.id, memberId, reaction?.let(::reactionOfGoodNews))
    }
}

/** The comments of a good news; no comment yet: no listener, no read. */
internal class GoodNewsOwnComments(private val news: GoodNews, private val comments: EventCommentRepository) : FeedOwnComments {
    override fun observe(): Flow<FeedCommentsState> =
        if (news.commentCount == 0) {
            flowOf(FeedCommentsState(0, emptyList()))
        } else {
            comments.observe(news.id, FEED_COMMENTS_SHOWN).map { page ->
                FeedCommentsState(maxOf(news.commentCount, page.comments.size), page.comments.map { FeedCommentLine(it.authorName, it.text) })
            }
        }

    override suspend fun add(text: String, me: Member) = comments.add(news.id, text, me)
}
