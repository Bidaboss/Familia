package fr.familia.app.feature.feed

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.PollRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.PlaceKind
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.helpers
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.events.placeView
import fr.familia.app.feature.polls.detail.frenchTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * « Demander un coup de main » dans la gazette (récit 129 bis, spec du 30/11, image 3): the coups de
 * main asked by sondage, as [meId] sees them (viewerIds). Its question, the day and the place, « 1
 * sur 2 trouvée » with the first names, and « Je peux » / « Je ne peux pas ».
 */
class HelpPollFeedSource(private val polls: PollRepository, private val meId: String) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        polls.observeMine(meId).map { list -> helpPollsForFeed(list, window.since, window.limit).map { HelpPollFeedCard(it, polls) } }
}

/** The coups de main of the fil: asked since [since], newest first, [limit] at most; one just sent waits. */
fun helpPollsForFeed(list: List<Poll>, since: Instant, limit: Int): List<Poll> = list
    .filter { it.kind == Poll.Kind.Help && it.createdAt?.isBefore(since) == false }
    .sortedByDescending { it.createdAt }
    .take(limit)

/** What the card offers [meId]: answer, « Tu as dit oui », or nothing (the author, not asked, closed). */
enum class HelpPollAction { Answer, SaidYes, None }

fun helpPollAction(poll: Poll, votes: List<PollVote>, meId: String, now: Instant, readOnly: Boolean): HelpPollAction {
    val mine = votes.firstOrNull { it.memberId == meId }?.answers?.firstOrNull()
    return when {
        readOnly || poll.authorId == meId || meId !in poll.askedIds -> HelpPollAction.None
        mine == DateAnswer.Yes -> HelpPollAction.SaidYes
        poll.isOpen(now) -> HelpPollAction.Answer
        else -> HelpPollAction.None
    }
}

class HelpPollFeedCard(val poll: Poll, private val polls: PollRepository?) : FeedCard {
    override val key: String = "poll:${poll.id}"

    /** J'aime and comments on its thread, like every card (récit 115). */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_help)
    override val at: Instant = poll.createdAt ?: Instant.EPOCH
    override val authorId: String = poll.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenPoll(poll.id) }
        val votesFlow = remember(poll.id, polls) { polls?.observeVotes(poll.id)?.catch { emit(emptyList()) } }
        val votes = votesFlow?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
        val wanted = poll.help?.wanted ?: 1
        val found = helpers(poll, votes)
        val names = found.mapNotNull { id -> context.member(id)?.firstName }
        FeedCardShell(
            tag = FeedTag.Help,
            tone = FeedTone.Lilac,
            onOpen = open,
            header = {
                FeedHeader(
                    member = context.member(poll.authorId),
                    name = poll.authorName,
                    action = stringResource(R.string.feed_action_help),
                    emoji = "🤝",
                    time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(poll.question, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                HelpWhenWhere(poll, context)
                HelpFound(found.size, wanted, names)
                if (poll.isComplete) {
                    Text(
                        stringResource(if (poll.isAnyDay) R.string.feed_help_poll_complete else R.string.feed_help_poll_complete_event),
                        color = HelpGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(HelpGreenSoft).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                val repo = polls
                if (repo != null) HelpAnswer(poll, votes, repo, context, onOpen = open)
            }
        }
    }
}

private val HelpBrown = Color(0xFF3A2A1A)
private val HelpCream = Color(0xEBFFF8EC)
private val HelpGreen = Color(0xFF2E7D4F)
private val HelpGreenSoft = Color(0xFFE3F2E8)
private val HelpTrack = Color(0x1F3A2A1A)
private val DayShort = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)

/** « VEN 4 | 19 h – 23 h · chez … »; « Peu importe » shows only where, when there is a place. */
@Composable
private fun HelpWhenWhere(poll: Poll, context: FeedContext) {
    val help = poll.help
    val place = help?.let { placeView(it.placeKind, it.place, it.placeHouseholdId, context.family.households, placesOn = false)?.text }
    // « chez Alix et Sam » for a household, as on the maquette; an address or a free place as typed.
    val where = place?.let { if (help?.placeKind == PlaceKind.Household) stringResource(R.string.feed_help_poll_at_household, it) else it }
    val day = poll.helpDay
    if (day == null) {
        if (where != null) Text(stringResource(R.string.poll_help_place_at, where), fontWeight = FontWeight.Bold, color = HelpBrown)
        return
    }
    val (date, start) = day
    val end = help?.endTime
    val time = when {
        start != null && end != null -> "${frenchTime(start)} – ${frenchTime(end)}"
        start != null -> stringResource(R.string.feed_help_poll_from, frenchTime(start))
        else -> null
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(HelpBrown),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(date.format(DayShort).trimEnd('.').uppercase(Locale.FRANCE), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${date.dayOfMonth}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.weight(1f)) {
            Text(time ?: date.format(LongDay), fontWeight = FontWeight.Bold, color = HelpBrown, fontSize = 16.sp)
            where?.let { Text(it, color = HelpBrown.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

private val LongDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)

/** The green bar and « 1 sur 2 trouvée · Alix » (spec, image 3). */
@Composable
private fun HelpFound(count: Int, wanted: Int, names: List<String>) {
    val label = pluralStringResource(R.plurals.poll_help_found, count, count, wanted)
    val text = listOfNotNull(label, names.takeIf { it.isNotEmpty() }?.joinToString(", ")).joinToString(" · ")
    Column(Modifier.clearAndSetSemantics { contentDescription = text }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(HelpTrack)) {
            Box(Modifier.fillMaxWidth((count.toFloat() / wanted).coerceIn(0f, 1f)).fillMaxHeight().background(HelpGreen))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = HelpBrown, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** « 🙋 Je peux » / « Je ne peux pas » (style D), or « ✓ Tu as dit oui », which opens the page to change it. */
@Composable
private fun HelpAnswer(poll: Poll, votes: List<PollVote>, polls: PollRepository, context: FeedContext, onOpen: () -> Unit) {
    val me = context.me.id
    val action = helpPollAction(poll, votes, me, Instant.now(), context.readOnly)
    val scope = rememberCoroutineScope()
    val toast = LocalContext.current
    val failed = stringResource(R.string.feed_social_failed)
    var busy by remember(poll.id) { mutableStateOf(false) }
    fun answer(answer: DateAnswer) {
        busy = true
        scope.launch {
            try {
                polls.vote(poll.id, PollVote(me, listOf(answer), votedBy = me))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(toast, failed, Toast.LENGTH_LONG).show()
            } finally {
                busy = false
            }
        }
    }
    when (action) {
        HelpPollAction.None -> Unit
        HelpPollAction.SaidYes -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HelpBrown, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.feed_help_poll_said_yes), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
            if (!poll.isComplete) {
                Text(stringResource(R.string.feed_help_poll_change), fontSize = 13.sp, color = HelpBrown.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold)
            }
        }
        HelpPollAction.Answer -> {
            val mine = votes.firstOrNull { it.memberId == me }?.answers?.firstOrNull()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SideBySide { item ->
                    OutlinedButton(
                        enabled = !busy,
                        onClick = { answer(DateAnswer.Yes) },
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(2.dp, HelpBrown),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = HelpCream, contentColor = HelpBrown),
                        modifier = item.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.poll_help_can), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center) }
                    OutlinedButton(
                        enabled = !busy && mine != DateAnswer.No,
                        onClick = { answer(DateAnswer.No) },
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(2.dp, HelpTrack),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = HelpCream, contentColor = HelpBrown),
                        modifier = item.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.poll_help_cannot), fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center) }
                }
                if (mine == DateAnswer.No) {
                    Text(stringResource(R.string.poll_help_said_no), fontSize = 13.sp, color = HelpBrown.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
