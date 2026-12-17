package fr.familia.app.feature.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.PollRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.polls.closingDayLabel
import fr.familia.app.feature.polls.kindLabel
import fr.familia.app.feature.polls.optionLabel
import java.time.Instant
import kotlinx.coroutines.flow.catch

/** What the tile of a poll offers [meId]: « Répondre » while asked, open and not answered, else « Voir ». */
enum class PollFeedAction { Answer, See }

fun pollFeedAction(poll: Poll, votes: List<PollVote>, meId: String, now: Instant, readOnly: Boolean): PollFeedAction = when {
    readOnly || meId !in poll.askedIds || !poll.isOpen(now) -> PollFeedAction.See
    votes.any { it.memberId == meId } -> PollFeedAction.See
    else -> PollFeedAction.Answer
}

/** How many of those asked have answered, as « 3 sur 12 ont répondu » says it. */
fun pollAnswered(poll: Poll, votes: List<PollVote>): Int = votes.map { it.memberId }.distinct().count { it in poll.askedIds }

/** The options a tile shows before « + n autres »: the first [POLL_TILE_OPTIONS]. */
internal const val POLL_TILE_OPTIONS = 3

/**
 * Un sondage dans la gazette (bug du 17/12, l'admin: « le sondage doit apparaître comme une tuile
 * sur la Gazette »): a « Trouver une date » or a « Choix libre », as those who see it read it. Its
 * question, its first options, « 3 sur 12 ont répondu », and « Répondre » or « Voir », which open
 * its page. J'aime and comments on its thread, like every card.
 */
class PollFeedCard(val poll: Poll, private val polls: PollRepository?) : FeedCard {
    override val key: String = "poll:${poll.id}"
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_tag_poll)
    override val at: Instant = poll.createdAt ?: Instant.EPOCH
    override val authorId: String = poll.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenPoll(poll.id) }
        val votesFlow = remember(poll.id, polls) { polls?.observeVotes(poll.id)?.catch { emit(emptyList()) } }
        val votes = votesFlow?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
        val now = Instant.now()
        FeedCardShell(
            tag = FeedTag.Poll,
            tone = FeedTone.Lilac,
            onOpen = open,
            header = {
                FeedHeader(
                    member = context.member(poll.authorId),
                    name = poll.authorName,
                    action = stringResource(R.string.feed_action_poll),
                    emoji = "📊",
                    time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(poll.question, fontSize = FamSize.Figure, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(kindLabel(poll.kind), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = PollInkSoft)
                val chosen = poll.chosen
                if (chosen != null && poll.kind == Poll.Kind.Date) {
                    Text("📅 " + optionLabel(poll, chosen, context.today), fontSize = FamSize.Body, fontWeight = FontWeight.Bold, color = PollInk)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        poll.options.take(POLL_TILE_OPTIONS).indices.forEach { index ->
                            Text("• " + optionLabel(poll, index, context.today), fontSize = FamSize.Body, color = PollInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        val more = poll.options.size - POLL_TILE_OPTIONS
                        if (more > 0) {
                            Text(pluralStringResource(R.plurals.feed_poll_more, more, more), fontSize = FamSize.Note, color = PollInkSoft, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                val status = buildList {
                    add(stringResource(R.string.poll_answered_count, pollAnswered(poll, votes), poll.askedIds.size))
                    when {
                        !poll.isOpen(now) -> add(stringResource(R.string.polls_section_closed))
                        poll.closesAt != null -> add(stringResource(R.string.feed_poll_until, closingDayLabel(poll.closesAt.atZone(FAMILY_ZONE).toLocalDate())))
                    }
                }.joinToString(" · ")
                Text(status, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = PollInk)
                when (pollFeedAction(poll, votes, context.me.id, now, context.readOnly)) {
                    PollFeedAction.Answer -> Button(
                        onClick = open,
                        shape = FamRadius.Circle,
                        colors = ButtonDefaults.buttonColors(containerColor = PollInk, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.polls_action_answer), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body) }
                    PollFeedAction.See -> OutlinedButton(
                        onClick = open,
                        shape = FamRadius.Circle,
                        border = BorderStroke(2.dp, PollInk.copy(alpha = 0.25f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PollInk),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.polls_action_see), fontWeight = FontWeight.Bold, fontSize = FamSize.Body) }
                }
            }
        }
    }
}

private val PollInk = Fam.Ink
private val PollInkSoft = Fam.InkSoft
