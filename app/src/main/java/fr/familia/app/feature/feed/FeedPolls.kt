package fr.familia.app.feature.feed

import fr.familia.app.core.ui.FamConfirmDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.PollRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.canBeOut
import fr.familia.app.core.model.isOutByOther
import fr.familia.app.core.model.pollCount
import fr.familia.app.core.model.tally
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.polls.canManagePoll
import fr.familia.app.feature.polls.closingDayLabel
import fr.familia.app.feature.polls.detail.frenchTime
import fr.familia.app.feature.polls.lastDayOf
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** [meId] answers from the tile: asked, the poll open, and not in « Voir comme ». */
fun pollCanAnswer(poll: Poll, meId: String, now: Instant, readOnly: Boolean): Boolean =
    !readOnly && meId in poll.askedIds && poll.isOpen(now)

/** How many of those asked have answered, as « 3 sur 12 ont répondu » says it; « pas concerné » left out. */
fun pollAnswered(poll: Poll, votes: List<PollVote>): Int = pollCount(poll, votes).answered

/**
 * A touch on the answer [index] of a « Choix libre »: with one answer, it replaces mine; with several,
 * it ticks or unticks it. Null when nothing changes (the same answer again, or the last one unticked:
 * the rules want one at least).
 */
fun choiceVoteAfterTap(poll: Poll, mine: PollVote?, index: Int, meId: String): PollVote? {
    val current = mine?.choices?.toSet().orEmpty()
    val next = when {
        poll.multiple -> if (index in current) current - index else current + index
        else -> setOf(index)
    }
    if (next.isEmpty() || next == current) return null
    return PollVote(memberId = meId, choices = next.sorted(), votedBy = meId)
}

/**
 * The answers of « Trouver une date » once [answer] is touched on the date [index]: what I touched
 * on the tile first ([local]), then what I had sent. A date not answered yet stays null.
 */
fun dateAnswersAfterTap(poll: Poll, mine: PollVote?, local: Map<Int, DateAnswer>, index: Int, answer: DateAnswer): List<DateAnswer?> =
    poll.options.indices.map { i -> if (i == index) answer else local[i] ?: mine?.answers?.getOrNull(i) }

/** The vote to send once each date has its answer (the rules want them all); null before. */
fun dateVoteOf(answers: List<DateAnswer?>, meId: String): PollVote? =
    if (answers.isNotEmpty() && answers.all { it != null }) PollVote(memberId = meId, answers = answers.filterNotNull(), votedBy = meId) else null

/** What the creator's « ⋯ » offers (l'admin, 17/12): Modifier while open and no date chosen, Terminer while open, Supprimer. */
data class PollMenuActions(val modify: Boolean, val close: Boolean, val delete: Boolean) {
    val any: Boolean get() = modify || close || delete
}

fun pollMenuActions(poll: Poll, canManage: Boolean, now: Instant): PollMenuActions = PollMenuActions(
    modify = canManage && poll.isOpen(now) && poll.chosen == null && poll.kind != Poll.Kind.Help,
    close = canManage && poll.isOpen(now),
    delete = canManage,
)

/** The answers a tile shows before « + n autres ». */
internal const val POLL_TILE_OPTIONS = 6

/**
 * Un sondage dans la gazette, style « ticket » (maquette tuile-sondage-v1, validée par l'admin le
 * 17/12, DESIGN-1): the terracotta band of its author, the question in serif, then the answers to
 * touch right there. « Choix libre »: one touch sends it, then the bars of the results with the faces
 * of those who chose. « Trouver une date »: ✓ oui, ? peut-être, ✕ non on each date, sent once each
 * date has its answer. Its author (and the admin principal) has « ⋯ »: Modifier, Terminer,
 * Supprimer. J'aime and comments on its thread, like every card.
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
        val allVotes = votesFlow?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
        val votes = allVotes.filter { it.memberId in poll.askedIds }
        val now = Instant.now()
        val me = context.me.id
        val mine = votes.firstOrNull { it.memberId == me }
        val canAnswer = polls != null && pollCanAnswer(poll, me, now, context.readOnly)
        // « 🙅 Pas concerné » (l'admin, 17/12): a child with the app leaves the poll in one touch.
        val canOut = canAnswer && canBeOut(poll, context.me)
        var reopened by remember(poll.id) { mutableStateOf(false) }
        // Said by my adult, « pas concerné » leaves my answers open: the last word is mine (retour d'essai, 19/12).
        val outByOther = mine?.isOutByOther() == true
        val isOut = mine?.out == true && !reopened && !outByOther
        val answering = canAnswer && !isOut
        val menuActions = pollMenuActions(poll, !context.readOnly && polls != null && canManagePoll(poll, context.me, context.family), now)
        var menu by remember(poll.id) { mutableStateOf(false) }
        var confirm by remember(poll.id) { mutableStateOf<PollConfirm?>(null) }
        // The dates touched on the tile, until each has its answer and the vote leaves.
        var local by remember(poll.id) { mutableStateOf<Map<Int, DateAnswer>>(emptyMap()) }
        var busy by remember(poll.id) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val failed = stringResource(R.string.feed_social_failed)
        fun write(block: suspend () -> Unit) {
            busy = true
            scope.launch {
                try {
                    // Offline, Firestore keeps it and sends it later.
                    withTimeoutOrNull(4_000) { block() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    AppMessages.say(failed)
                } finally {
                    busy = false
                }
            }
        }
        val author = context.member(poll.authorId)
        val time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime())
        GazetteMemberTicket(
            member = author,
            name = author?.firstName ?: poll.authorName,
            subtitle = stringResource(R.string.feed_poll_subtitle, time),
            emoji = "📊",
            onOpen = open,
            onMenu = if (menuActions.any) ({ menu = true }) else null,
        ) {
            Text(poll.question, style = GazettePostStyle, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            PollTags(poll, now)
            val tallies = tally(poll, votes)
            val showResults = (mine != null && !outByOther) || !canAnswer
            if (outByOther && canAnswer) {
                val by = mine?.votedBy?.let { context.member(it)?.firstName }
                Text(
                    "🙅 " + if (by != null) stringResource(R.string.poll_out_by, by) else stringResource(R.string.poll_out_by_adult),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    color = Fam.InkSoft,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val answers = votes.count { !it.out }
            when (poll.kind) {
                Poll.Kind.Choice -> poll.options.take(POLL_TILE_OPTIONS).forEachIndexed { index, text ->
                    val chosen = tallies.getOrNull(index)?.yes.orEmpty()
                    ChoiceRow(
                        text = text,
                        mine = mine?.choices?.contains(index) == true,
                        count = chosen.size,
                        fraction = if (answers == 0) 0f else chosen.size.toFloat() / answers,
                        faces = chosen.mapNotNull { context.member(it) },
                        showResults = showResults,
                        enabled = answering && !busy,
                        onClick = { choiceVoteAfterTap(poll, mine, index, me)?.let { vote -> write { polls?.vote(poll.id, vote) } } },
                    )
                }
                Poll.Kind.Date -> poll.options.forEachIndexed { index, option ->
                    val (day, hour) = Poll.dateOption(option) ?: return@forEachIndexed
                    DateRow(
                        day = day,
                        time = hour?.let(::frenchTime),
                        yes = tallies.getOrNull(index)?.yes?.size ?: 0,
                        maybe = tallies.getOrNull(index)?.maybe?.size ?: 0,
                        chosen = poll.chosen == index,
                        answer = local[index] ?: mine?.answers?.getOrNull(index),
                        first = index == 0,
                        enabled = answering && !busy,
                        onAnswer = { answer ->
                            val answers = dateAnswersAfterTap(poll, mine, local, index, answer)
                            val vote = dateVoteOf(answers, me)
                            if (vote == null) {
                                local = local + (index to answer)
                            } else {
                                local = emptyMap()
                                write { polls?.vote(poll.id, vote) }
                            }
                        },
                    )
                }
                Poll.Kind.Help -> Unit
            }
            val more = poll.options.size - POLL_TILE_OPTIONS
            if (poll.kind == Poll.Kind.Choice && more > 0) {
                Text(pluralStringResource(R.plurals.feed_poll_more, more, more), fontSize = FamSize.Note, color = Fam.InkSoft, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            }
            if (canOut) {
                PollOut(
                    isOut = isOut,
                    enabled = !busy,
                    onOut = { reopened = false; local = emptyMap(); write { polls?.vote(poll.id, PollVote(memberId = me, votedBy = me, out = true)) } },
                    onChange = { reopened = true },
                )
            }
            val count = pollCount(poll, votes)
            val answered = pluralStringResource(R.plurals.polls_answered_of, count.answered, count.answered, count.asked) +
                if (count.out > 0) " · " + pluralStringResource(R.plurals.poll_out_count, count.out, count.out) else ""
            val answeredNow = mine != null && !mine.out
            val left = if (poll.kind == Poll.Kind.Date) poll.options.indices.count { (local[it] ?: mine?.answers?.getOrNull(it)) == null } else 0
            val hint = when {
                answering && !answeredNow && left in 1 until poll.options.size ->
                    pluralStringResource(R.plurals.feed_poll_dates_left, left, left)
                answering && !answeredNow -> stringResource(R.string.feed_poll_tap) + " · " + answered
                answering -> stringResource(R.string.feed_poll_sent)
                else -> answered
            }
            Text(
                hint,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = if (answering && answeredNow) Fam.Success else Fam.InkSoft,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (menu) {
            PollMenu(
                actions = menuActions,
                onModify = { menu = false; navigation.onModifyPoll(poll.id) },
                onClose = { menu = false; confirm = PollConfirm.Close },
                onDelete = { menu = false; confirm = PollConfirm.Delete },
                onDismiss = { menu = false },
            )
        }
        confirm?.let { which ->
            PollConfirmDialog(
                which = which,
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

private enum class PollConfirm { Close, Delete }

/**
 * « 🙅 Pas concerné » under the answers of a child with the app (maquette non-concerne-v1, C); once
 * touched, « 🙅 Tu n'es pas concerné » and « Changer », which opens the answers again.
 */
@Composable
private fun PollOut(isOut: Boolean, enabled: Boolean, onOut: () -> Unit, onChange: () -> Unit) {
    if (isOut) {
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🙅 " + stringResource(R.string.poll_out_done_me), fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold, color = Fam.Ink, modifier = Modifier.weight(1f))
            TextButton(onClick = onChange, enabled = enabled, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.poll_out_change), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Fam.BandTerracotta)
            }
        }
    } else {
        FamButton(
            text = stringResource(R.string.poll_out_me),
            onClick = onOut,
            kind = FamButtonKind.Secondary,
            enabled = enabled,
            leading = "🙅",
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
        )
    }
}

// Only colors of Fam (no color written by hand outside the theme).
private val TagBackground = Fam.Sand
private val TagInk = Fam.Ink
private val ResultFill = Fam.Sand
private val MineFill = Fam.AccentPale
private val DayShort = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)

/** « 🗳️ Choix libre », « Plusieurs réponses », « ⏳ jusqu'au 21 déc. » or « Terminé ». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PollTags(poll: Poll, now: Instant) {
    val tags = buildList {
        add(if (poll.kind == Poll.Kind.Date) "🗓️ " + stringResource(R.string.poll_kind_date) else "🗳️ " + stringResource(R.string.poll_kind_choice))
        if (poll.kind == Poll.Kind.Choice && poll.multiple) add(stringResource(R.string.feed_poll_multiple))
        val closesAt = poll.closesAt
        when {
            !poll.isOpen(now) -> add(stringResource(R.string.poll_closed))
            closesAt != null -> add("⏳ " + stringResource(R.string.feed_poll_until, closingDayLabel(lastDayOf(closesAt))))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) {
        tags.forEach { tag ->
            Text(
                tag,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.ExtraBold,
                color = TagInk,
                modifier = Modifier.clip(FamRadius.SmallShape).background(TagBackground).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * One answer of a « Choix libre »: a pill of 56 with its round on the left. After my answer, the bar
 * of its share behind, the faces of those who chose it and their count; mine in terracotta with ✓.
 */
@Composable
private fun ChoiceRow(
    text: String,
    mine: Boolean,
    count: Int,
    fraction: Float,
    faces: List<Member>,
    showResults: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Box(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Fam.Surface)
            .border(2.dp, if (mine) Fam.BandTerracotta else Fam.Filet, shape)
            .selectable(selected = mine, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        if (showResults && fraction > 0f) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(if (mine) MineFill else ResultFill))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = 56.dp).fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (mine) Fam.BandTerracotta else Fam.Surface)
                    .border(2.5.dp, if (mine) Fam.BandTerracotta else Fam.Edge, CircleShape),
            ) {
                if (mine) Text("✓", color = Color.White, fontSize = FamSize.Text, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(12.dp))
            Text(text, fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold, color = Fam.Ink, modifier = Modifier.weight(1f, fill = false))
            if (showResults) {
                Faces(faces)
                Spacer(Modifier.weight(1f))
                Text("$count", fontSize = FamSize.Text, fontWeight = FontWeight.Black, color = Fam.Ink, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** The faces of the first three who chose, overlapping a little. */
@Composable
private fun Faces(members: List<Member>) {
    if (members.isEmpty()) return
    Row(Modifier.padding(start = 8.dp).clearAndSetSemantics { }) {
        members.take(3).forEachIndexed { i, member ->
            MemberAvatar(member, size = 22.dp, modifier = Modifier.offset(x = (-6 * i).dp))
        }
    }
}

/**
 * One date of « Trouver une date »: the day in a dark square, the hour and « 6 oui · 2 ? », then the
 * three rounds of 44 (✓ oui, ? peut-être, ✕ non) while I can answer. The date chosen says so.
 */
@Composable
private fun DateRow(
    day: LocalDate,
    time: String?,
    yes: Int,
    maybe: Int,
    chosen: Boolean,
    answer: DateAnswer?,
    first: Boolean,
    enabled: Boolean,
    onAnswer: (DateAnswer) -> Unit,
) {
    val below = isLargeText()
    Column {
        if (!first) Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(Fam.Line))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // Three touches of 56 and the day fit in 300 dp (a 360 dp screen): no room lost between them.
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(top = 6.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(min = 48.dp).clip(FamRadius.SmallShape).background(if (chosen) Fam.Success else Fam.Ink).padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(day.format(DayShort).trimEnd('.').uppercase(Locale.FRANCE), color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
                Text("${day.dayOfMonth}", color = Color.White, fontSize = FamSize.Figure, fontWeight = FontWeight.Black)
            }
            if (below) Spacer(Modifier.weight(1f)) else DateWords(chosen, time, yes, maybe, Modifier.weight(1f).padding(start = 8.dp, end = 2.dp))
            if (enabled || answer != null) {
                AnswerRound("✓", stringResource(R.string.feed_poll_yes), Fam.Success, answer == DateAnswer.Yes, enabled) { onAnswer(DateAnswer.Yes) }
                AnswerRound("?", stringResource(R.string.feed_poll_maybe), Fam.Highlight, answer == DateAnswer.Maybe, enabled, ink = Fam.Ink) { onAnswer(DateAnswer.Maybe) }
                AnswerRound("✕", stringResource(R.string.feed_poll_no), Fam.Danger, answer == DateAnswer.No, enabled) { onAnswer(DateAnswer.No) }
            }
        }
        // AUDIT-1 (17/12): at a large font size the hour and « 1 oui · 0 peut-être » go under the line, on
        // the whole width, instead of being cut in the middle of a word between the day and the rounds.
        if (below) DateWords(chosen, time, yes, maybe, Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

/** The hour (or « Date choisie ») and the counts of one date. */
@Composable
private fun DateWords(chosen: Boolean, time: String?, yes: Int, maybe: Int, modifier: Modifier) {
    Column(modifier) {
        val head = listOfNotNull(if (chosen) stringResource(R.string.feed_poll_chosen) else null, time).joinToString(" · ")
        if (head.isNotEmpty()) Text(head, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = if (chosen) Fam.Success else Fam.Ink)
        Text(stringResource(R.string.feed_poll_date_counts, yes, maybe), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Fam.InkSoft)
    }
}

/** A round of 44 in a touch of 56 (the rule of the project): filled with [color] when it is my answer. */
@Composable
private fun AnswerRound(symbol: String, label: String, color: Color, on: Boolean, enabled: Boolean, ink: Color = color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled && !on, role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = on
                role = Role.RadioButton
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (on) color else Fam.Surface)
                .border(2.dp, if (on) color else Fam.Filet, CircleShape),
        ) {
            Text(symbol, color = if (on) (if (ink == color) Color.White else ink) else ink, fontSize = FamSize.Title, fontWeight = FontWeight.Black)
        }
    }
}

/** « ⋯ » of the creator: Modifier, Terminer, Supprimer, white and dark ink like the menu of a publication. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PollMenu(actions: PollMenuActions, onModify: () -> Unit, onClose: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, contentColor = Fam.Ink) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.feed_poll_menu_title), style = MaterialTheme.typography.titleLarge, color = Fam.Ink, modifier = Modifier.semantics { heading() })
            if (actions.modify) FamButton(stringResource(R.string.poll_modify_title), onModify, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary, leading = "✏️")
            if (actions.close) FamButton(stringResource(R.string.poll_close), onClose, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary, leading = "🏁")
            if (actions.delete) FamButton(stringResource(R.string.poll_delete), onDelete, Modifier.fillMaxWidth(), kind = FamButtonKind.Danger, leading = "🗑️")
        }
    }
}

/** « Terminer le sondage ? » or « Supprimer ce sondage ? », the same words as the page of the poll. */
@Composable
private fun PollConfirmDialog(which: PollConfirm, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val close = which == PollConfirm.Close
    FamConfirmDialog(
        title = stringResource(if (close) R.string.poll_close_title else R.string.poll_delete_title),
        body = stringResource(if (close) R.string.poll_close_body else R.string.poll_delete_body),
        confirm = stringResource(if (close) R.string.dialog_close_poll else R.string.dialog_delete_poll),
        danger = !close,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
