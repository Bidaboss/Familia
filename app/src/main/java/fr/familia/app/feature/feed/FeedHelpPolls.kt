package fr.familia.app.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.PollRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.helpers
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.FamAnswerSegment
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.polls.canManagePoll
import fr.familia.app.feature.polls.detail.frenchTime
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * « Demander un coup de main » dans la gazette (récit 129 bis, spec du 30/11, image 3): the coups de
 * main asked by sondage, as [meId] sees them (viewerIds). Its question, the day and the place, « 1
 * sur 2 trouvée » with the first names, and « Je peux » / « Je ne peux pas ».
 */
class HelpPollFeedSource(private val polls: PollRepository, private val meId: String) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        polls.observeMine(meId).map { list ->
            pollsForFeed(list, window.since, window.limit).map { poll ->
                if (poll.kind == Poll.Kind.Help) HelpPollFeedCard(poll, polls) else PollFeedCard(poll, polls)
            }
        }
}

/**
 * The polls of the fil, as [HelpPollFeedSource] reads them (those its member sees): asked since
 * [since], newest first, [limit] at most; one just sent waits for its date. Every kind has its tile
 * (l'admin, 17/12: « le sondage doit apparaître comme une tuile sur la Gazette »), not only the coups de main.
 */
fun pollsForFeed(list: List<Poll>, since: Instant, limit: Int): List<Poll> = list
    .filter { it.createdAt?.isBefore(since) == false }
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

    /**
     * The ticket of the members' tiles (maquette coup-de-main-FIGE-v1, validated by the admin on 21/12,
     * DESIGN-1): the thin terracotta band « demande un coup de main · 10 h 08 » with 🤝, the question in
     * serif, the day in its block, the green bar with the faces of who said yes, then the track
     * « 🙋 Je peux · Je ne peux pas ». Its author has « Voir les réponses » and « ⋯ » instead.
     */
    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenPoll(poll.id) }
        val votesFlow = remember(poll.id, polls) { polls?.observeVotes(poll.id)?.catch { emit(emptyList()) } }
        val votes = votesFlow?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
        val now = Instant.now()
        val me = context.me.id
        val wanted = poll.help?.wanted ?: 1
        val found = helpers(poll, votes)
        val meWord = stringResource(R.string.feed_help_poll_me)
        val names = found.map { id -> if (id == me) meWord else context.member(id)?.firstName.orEmpty() }.filter { it.isNotEmpty() }
        val mine = poll.authorId == me
        val menuActions = pollMenuActions(poll, !context.readOnly && polls != null && canManagePoll(poll, context.me, context.family), now)
        var menu by remember(poll.id) { mutableStateOf(false) }
        var confirm by remember(poll.id) { mutableStateOf<PollConfirm?>(null) }
        val scope = rememberCoroutineScope()
        val failed = stringResource(R.string.feed_social_failed)
        fun write(block: suspend () -> Unit) {
            scope.launch {
                try {
                    withTimeoutOrNull(4_000) { block() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    AppMessages.say(failed)
                }
            }
        }
        val author = context.member(poll.authorId)
        val time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime())
        GazetteMemberTicket(
            member = author,
            name = author?.firstName ?: poll.authorName,
            subtitle = stringResource(R.string.feed_action_help) + " · " + time,
            emoji = "🤝",
            onOpen = open,
            onMenu = if (menuActions.any) ({ menu = true }) else null,
        ) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(poll.question, style = GazettePostStyle, modifier = Modifier.semantics { heading() })
                HelpWhen(poll)
                HelpFound(found.size, wanted, found.map { id -> context.member(id) to (context.member(id)?.firstName ?: "?") }, names)
                if (poll.isComplete) HelpComplete(poll)
                val repo = polls
                when {
                    mine -> HelpSeeAnswers(open)
                    repo != null -> HelpAnswer(poll, votes, repo, context, now)
                }
            }
        }
        if (menu) {
            PollMenu(
                actions = menuActions,
                onModify = { menu = false },
                onClose = { menu = false; confirm = PollConfirm.Close },
                onDelete = { menu = false; confirm = PollConfirm.Delete },
                onDismiss = { menu = false },
            )
        }
        confirm?.let { which ->
            PollConfirmDialog(
                which = which,
                help = true,
                onConfirm = {
                    confirm = null
                    when (which) {
                        PollConfirm.Close -> write { polls?.close(poll.id) }
                        PollConfirm.Delete -> write { polls?.delete(poll.id) }
                    }
                },
                onDismiss = { confirm = null },
            )
        }
    }
}

private val DayShort = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)
private val LongDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
private val CalendarShape = RoundedCornerShape(12.dp)
private val CompleteShape = RoundedCornerShape(14.dp)
private val SeeShape = RoundedCornerShape(28.dp)

/**
 * « VEN 26 » in a block of 44 at least (coins 12, [Fam.Sand], the day and its number in terracotta), and
 * on the right the hours, or the long day without hours; nothing for « Peu importe » (rule 4). The block
 * grows with the font.
 */
@Composable
private fun HelpWhen(poll: Poll) {
    val help = poll.help
    val (date, start) = poll.helpDay ?: return
    val end = help?.endTime
    val time = when {
        start != null && end != null -> "${frenchTime(start)} – ${frenchTime(end)}"
        start != null -> elidedStringResource(R.string.feed_help_poll_from, frenchTime(start))
        else -> null
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier
                .widthIn(min = 44.dp)
                .heightIn(min = 44.dp)
                .clip(CalendarShape)
                .background(Fam.Sand)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // 14 sp and not the 10 of the maquette: no text of the app under 14 sp (DesignLocksTest).
            Text(date.format(DayShort).trimEnd('.').uppercase(Locale.FRANCE), color = Fam.BandTerracotta, fontSize = FamSize.Note, lineHeight = 15.sp, fontWeight = FontWeight.Black)
            Text("${date.dayOfMonth}", color = Fam.BandTerracotta, fontSize = FamSize.Lead, lineHeight = 19.sp, fontWeight = FontWeight.Black)
        }
        Text(time ?: date.format(LongDay), fontWeight = FontWeight.Black, color = Fam.Ink, fontSize = FamSize.Text, modifier = Modifier.weight(1f))
    }
}

/**
 * The bar of 10 ([Fam.Filet], filled [Fam.Success]), then the faces of 24 of who said yes, overlapped in a
 * cream rim, and « 1 sur 2 trouvées · Jules » (rule 5). TalkBack reads the sentence at once, not the faces.
 */
@Composable
private fun HelpFound(count: Int, wanted: Int, faces: List<Pair<Member?, String>>, names: List<String>) {
    // The plural follows the number wanted: « 0 sur 1 trouvée », « 1 sur 2 trouvées » (passe design du 21/12, P3).
    val label = pluralStringResource(R.plurals.poll_help_found, wanted, count, wanted)
    val who = names.takeIf { it.isNotEmpty() }?.joinToString(", ")
    val spoken = listOfNotNull(label, who).joinToString(" · ")
    Column(Modifier.clearAndSetSemantics { contentDescription = spoken }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(FamRadius.Circle).background(Fam.Filet)) {
            if (count > 0) {
                Box(Modifier.fillMaxWidth((count.toFloat() / wanted).coerceIn(0f, 1f)).fillMaxHeight().clip(FamRadius.Circle).background(Fam.Success))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shown = faces.take(HELP_FACES)
            if (shown.isNotEmpty()) {
                Box {
                    shown.forEachIndexed { index, (member, name) ->
                        Box(Modifier.padding(start = (12 * index).dp)) { GazetteAvatar(member, name, size = 24.dp, rim = 1.5.dp) }
                    }
                }
            }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Fam.Ink, fontWeight = FontWeight.ExtraBold)) { append(label) }
                    if (who != null) withStyle(SpanStyle(color = Fam.InkSoft, fontWeight = FontWeight.Bold)) { append(" · $who") }
                },
                fontSize = FamSize.Note,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** The faces shown beside « 1 sur 2 trouvées ». */
internal const val HELP_FACES = 4

/** « ✓ Complet » or « ✓ Complet · événement créé », a green pill (rule 8). */
@Composable
private fun HelpComplete(poll: Poll) {
    Text(
        stringResource(if (poll.isAnyDay) R.string.feed_help_poll_complete else R.string.feed_help_poll_complete_event),
        color = Fam.Success,
        fontWeight = FontWeight.Black,
        fontSize = FamSize.Note,
        modifier = Modifier.clip(CompleteShape).background(Fam.SuccessPale).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** « Voir les réponses » of the author: outlined, 56 high (the touch of the project; 48 on the maquette), it opens the page of the demand (rule 9). */
@Composable
private fun HelpSeeAnswers(onOpen: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(SeeShape)
            .background(Fam.AnswerTrack)
            .border(1.5.dp, Fam.AnswerEdge, SeeShape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(stringResource(R.string.feed_help_poll_see_answers), color = Fam.AnswerChosen, fontSize = FamSize.Text, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
}

/** What the track shows for [meId]: the answer chosen, and whether a touch still counts (rules 6 to 8). */
internal data class HelpTrack(val chosen: DateAnswer?, val enabled: Boolean)

/**
 * The track of who is asked: open, to answer or change it; complete, inactive at 45 % for who had
 * answered, hidden for the others. Null: no track (the author, not asked, closed, Voir comme).
 */
internal fun helpTrack(poll: Poll, votes: List<PollVote>, meId: String, now: Instant, readOnly: Boolean): HelpTrack? {
    val mine = votes.firstOrNull { it.memberId == meId }?.answers?.firstOrNull()
    return when (helpPollAction(poll, votes, meId, now, readOnly)) {
        HelpPollAction.Answer -> HelpTrack(mine, enabled = true)
        HelpPollAction.SaidYes -> HelpTrack(mine, enabled = poll.isOpen(now))
        HelpPollAction.None -> if (poll.isComplete && mine != null && !readOnly && poll.authorId != meId) HelpTrack(mine, enabled = false) else null
    }
}

/**
 * « 🙋 Je peux · Je ne peux pas » on the track of « Je viens » (FamAnswerSegment, two parts). A touch on
 * the other part changes the answer at once while it is not complete; under it, after a yes « Tu peux
 * changer d'avis… », after a no « Réponse envoyée : pas cette fois. » (rule 7).
 */
@Composable
private fun HelpAnswer(poll: Poll, votes: List<PollVote>, polls: PollRepository, context: FeedContext, now: Instant) {
    val me = context.me.id
    val track = helpTrack(poll, votes, me, now, context.readOnly) ?: return
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.feed_social_failed)
    // The part touched shows at once, until the vote comes back.
    var pending by remember(poll.id) { mutableStateOf<DateAnswer?>(null) }
    val chosen = pending ?: track.chosen
    fun answer(answer: DateAnswer) {
        if (pending != null) return
        pending = answer
        scope.launch {
            try {
                withTimeoutOrNull(4_000) { polls.vote(poll.id, PollVote(me, listOf(answer), votedBy = me)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppMessages.say(failed)
            } finally {
                pending = null
            }
        }
    }
    val answers = listOf(DateAnswer.Yes, DateAnswer.No)
    val words = listOf(stringResource(R.string.poll_help_can), stringResource(R.string.poll_help_cannot))
    val labels = listOf(
        stringResource(R.string.feed_help_poll_answer, stringResource(R.string.feed_help_poll_can_spoken)),
        stringResource(R.string.feed_help_poll_answer, stringResource(R.string.poll_help_cannot)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FamAnswerSegment(
            words = words,
            chosen = answers.indexOf(chosen).takeIf { it >= 0 },
            onChoose = { answer(answers[it]) },
            labels = labels,
            enabled = track.enabled,
        )
        val hint = when {
            !track.enabled -> null
            chosen == DateAnswer.Yes -> stringResource(R.string.feed_help_poll_change)
            chosen == DateAnswer.No -> stringResource(R.string.poll_help_said_no)
            else -> null
        }
        if (hint != null) Text(hint, fontSize = FamSize.Note, color = Fam.InkSoft, fontWeight = FontWeight.Bold)
    }
}
