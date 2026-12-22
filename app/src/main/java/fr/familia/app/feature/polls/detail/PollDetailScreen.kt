package fr.familia.app.feature.polls.detail

import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.form.FamAnswerSegment
import fr.familia.app.core.ui.isTightLine
import fr.familia.app.feature.polls.pollCountsLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Poll
import fr.familia.app.core.share.ShareButton
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamInfoDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.rememberLeaveGuard
import fr.familia.app.feature.polls.closingDayLabel
import fr.familia.app.feature.polls.edit.shortDayLabel
import fr.familia.app.feature.polls.kindLabel
import fr.familia.app.feature.polls.lastDayOf
import fr.familia.app.feature.polls.optionLabel
import fr.familia.app.feature.polls.shortDateLabel
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One poll, in the language of the Planning v2 (maquette Sondages v2, page 3): the header, « Ma
 * réponse » with its bars, the answers of my children, « Pour l'auteur » (« Terminer » and « 🗓️
 * Choisir le sam. 19 »), the results and the table by household. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollDetailScreen(
    state: PollDetailUiState,
    onAnswer: (memberId: String, index: Int, answer: DateAnswer) -> Unit,
    onToggleChoice: (memberId: String, index: Int) -> Unit,
    onSend: (memberId: String) -> Unit,
    onClose: () -> Unit,
    onChooseDate: (index: Int, title: String) -> Unit,
    onDelete: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    today: LocalDate = familyToday(),
    /** « Partager » vers une messagerie (PRD, récit 31); hidden when null. */
    onShare: (() -> Unit)? = null,
    /** « Modifier le sondage » (récit 127), for its author or the admin principal while it is open. */
    onModify: () -> Unit = {},
    /** « Je peux », « Je ne peux pas », « Je ne peux plus » of a « coup de main » (récit 129 bis), sent at once. */
    onAnswerHelp: (memberId: String, answer: DateAnswer) -> Unit = { _, _ -> },
    /** « Réessayer » when the poll did not load. */
    onRetry: () -> Unit = {},
    /** « 🙅 Noé n'est pas concerné » for a child (l'admin, 17/12), sent at once. */
    onOut: (memberId: String) -> Unit = {},
    /** « Changer » after « pas concerné »: the answers open again. */
    onReopen: (memberId: String) -> Unit = {},
) {
    // PLA-102 (AUDIT-35): an answer touched for me or a child and not sent, « ← » and Retour ask first.
    // A « coup de main » is sent at each touch: nothing waits there.
    val guard = rememberLeaveGuard(
        dirty = (state as? PollDetailUiState.Success)?.answers?.any { it.isUnsent } == true,
        onLeave = onBack,
        title = stringResource(R.string.poll_unsent_title),
        body = stringResource(R.string.poll_unsent_body),
        discard = stringResource(R.string.poll_unsent_discard),
    )
    GlassPage(
        title = stringResource(R.string.poll_detail_title),
        onBack = guard::leave,
        actions = {
            if (onShare != null && state is PollDetailUiState.Success) ShareButton(onClick = onShare)
        },
        // « Envoyer ma réponse », style D at the bottom.
        bottomBar = {
            val success = state as? PollDetailUiState.Success
            val mine = success?.answers?.firstOrNull { it.isMe }
            if (success != null && mine != null && !mine.isSaved && !mine.isOut && success.poll.kind != Poll.Kind.Help) {
                StickyActionBar(stringResource(R.string.poll_answer_send), onClick = { onSend(mine.memberId) }, enabled = !success.isBusy)
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                PollDetailUiState.Loading -> SkeletonList(Modifier.fillMaxSize().padding(horizontal = ClaySpacing.screen, vertical = 16.dp), count = 3)
                PollDetailUiState.Error -> ErrorState(onRetry = onRetry, title = stringResource(R.string.poll_error_title))
                PollDetailUiState.Missing -> GlassInk {
                    EmptyState(
                        icon = Icons.Outlined.Poll,
                        title = stringResource(R.string.poll_unavailable_title),
                        body = stringResource(R.string.poll_unavailable_body),
                        modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    )
                }
                is PollDetailUiState.Success -> if (state.poll.kind == Poll.Kind.Help) {
                    HelpContent(state, today, onAnswerHelp, onClose, onDelete, onOpenEvent)
                } else {
                    Content(state, today, onAnswer, onToggleChoice, onSend, onClose, onChooseDate, onDelete, onOpenEvent, onModify, onOut, onReopen)
                }
            }
        }
    }
    if ((state as? PollDetailUiState.Success)?.error != null) {
        FamInfoDialog(stringResource(R.string.action_failed_title), stringResource(R.string.poll_action_failed), onDismiss = onDismissError)
    }
}

@Composable
private fun Content(
    state: PollDetailUiState.Success,
    today: LocalDate,
    onAnswer: (String, Int, DateAnswer) -> Unit,
    onToggleChoice: (String, Int) -> Unit,
    onSend: (String) -> Unit,
    onClose: () -> Unit,
    onChooseDate: (Int, String) -> Unit,
    onDelete: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onModify: () -> Unit,
    onOut: (String) -> Unit,
    onReopen: (String) -> Unit,
) {
    val poll = state.poll
    var confirmClose by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<Int?>(null) }
    val leader = state.results.firstOrNull { it.isLeader }?.index
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(state, today, onOpenEvent)
        // Mine first, then the children I answer for.
        state.answers.sortedByDescending { it.isMe }.forEach { card ->
            AnswerSection(poll, card, state.results, today, onAnswer, onToggleChoice, onSend, onOut, onReopen, enabled = !state.isBusy)
        }
        val canClose = state.canManage && state.isOpen
        val chooseLeader = state.canChooseDate && leader != null
        // Modified while it is open and its date not chosen (récit 127); « Supprimer » is there.
        val canModify = canClose && poll.chosen == null
        if (canClose || chooseLeader) {
            GlassSection(stringResource(R.string.poll_for_author)) {
                if (canModify) {
                    GlassButton(stringResource(R.string.poll_modify_title), onClick = onModify, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth())
                }
                if (chooseLeader) {
                    // « … et prévient les 8 personnes qui ont dit oui ou peut-être » (récit 127).
                    val told = state.results.firstOrNull { it.index == leader }?.let { it.yesNames.size + it.maybeNames.size } ?: 0
                    Text(
                        if (told > 0) pluralStringResource(R.plurals.poll_author_hint_count, told, told) else stringResource(R.string.poll_author_hint),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                SideBySide(spacing = 10.dp) { item ->
                    if (canClose) {
                        GlassButton(stringResource(R.string.poll_close_confirm), onClick = { confirmClose = true }, enabled = !state.isBusy, modifier = item)
                    }
                    if (chooseLeader && leader != null) {
                        GlassButton(
                            stringResource(R.string.poll_choose_leader, leaderDayLabel(poll, leader)),
                            onClick = { choosing = leader },
                            enabled = !state.isBusy,
                            strong = true,
                            modifier = item,
                        )
                    }
                }
            }
        }

        GlassSection(stringResource(R.string.poll_results)) {
            state.results.forEach { result ->
                ResultRow(poll, result, today, canChoose = state.canChooseDate && !state.isBusy && result.index != leader, onChoose = { choosing = result.index })
            }
            if (state.results.all { it.yesNames.isEmpty() && it.maybeNames.isEmpty() }) FormHint(stringResource(R.string.poll_no_answer))
        }
        if (state.table.isNotEmpty() && state.results.any { it.yesNames.isNotEmpty() || it.maybeNames.isNotEmpty() }) {
            AnswersTable(poll, state.table)
        }
        if (state.canDelete && !canModify) {
            GlassButton(
                stringResource(R.string.poll_delete),
                onClick = { confirmDelete = true },
                enabled = !state.isBusy,
                danger = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            )
        }
    }

    if (confirmClose) {
        FamConfirmDialog(
            title = stringResource(R.string.poll_close_title),
            body = stringResource(R.string.poll_close_body),
            confirm = stringResource(R.string.dialog_close_poll),
            onConfirm = { confirmClose = false; onClose() },
            onDismiss = { confirmClose = false },
        )
    }
    if (confirmDelete) {
        FamConfirmDialog(
            title = stringResource(R.string.poll_delete_title),
            body = stringResource(R.string.poll_delete_body),
            confirm = stringResource(R.string.dialog_delete_poll),
            danger = true,
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
    val index = choosing
    if (index != null) {
        var title by rememberSaveable { mutableStateOf(poll.question.trim().removeSuffix("?").trim()) }
        FamConfirmDialog(
            title = stringResource(R.string.poll_choose_title, optionLabel(poll, index, today).lowercase()),
            confirm = stringResource(R.string.poll_choose_confirm),
            onConfirm = { choosing = null; onChooseDate(index, title) },
            onDismiss = { choosing = null },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.poll_choose_body))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.onOneLine().take(PollDetailViewModel.EVENT_TITLE_MAX) },
                        label = { Text(stringResource(R.string.poll_choose_event_title)) },
                        keyboardOptions = KeyboardOptions(imeAction = oneLineFieldAction()),
                        singleLine = oneLineField(),
                        maxLines = oneLineFieldMaxLines(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }
}

/**
 * A « coup de main » (récit 129 bis): the header, when, where and the details, « 1 sur 2 trouvée »
 * with the names and its bar, then « Je peux » / « Je ne peux pas » for me and each child I answer
 * for, sent at once. Once complete, « Je ne peux plus » for those who said yes. Its author ends it
 * (« Terminer »: the server then makes the event with those found) or deletes it once ended.
 */
@Composable
private fun HelpContent(
    state: PollDetailUiState.Success,
    today: LocalDate,
    onAnswerHelp: (String, DateAnswer) -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onOpenEvent: (String) -> Unit,
) {
    val poll = state.poll
    val help = poll.help
    var confirmClose by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val found = state.results.firstOrNull()?.yesNames.orEmpty()
    val wanted = help?.wanted ?: 1
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(state, today, onOpenEvent)
        GlassSection(stringResource(R.string.poll_help_section_ask)) {
            Text(helpWhen(poll, today), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            help?.details?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            val fraction = (found.size.toFloat() / wanted).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(10.dp).clip(FamRadius.Circle).background(GlassColors.Line).clearAndSetSemantics { }) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(GlassColors.Green))
            }
            val count = pluralStringResource(R.plurals.poll_help_found, found.size, found.size, wanted)
            Text(
                listOfNotNull(count, found.takeIf { it.isNotEmpty() }?.joinToString(", ")).joinToString(" · "),
                fontWeight = FontWeight.Bold,
                color = GlassColors.Green,
            )
        }
        state.answers.sortedByDescending { it.isMe }.forEach { card ->
            GlassSection(if (card.isMe) stringResource(R.string.poll_my_answer) else elidedStringResource(R.string.poll_answer_for, card.firstName)) {
                val answer = card.draft.answers.firstOrNull()
                SideBySide(spacing = 10.dp) { item ->
                    AnswerButton(
                        stringResource(R.string.poll_help_can),
                        selected = answer == DateAnswer.Yes && card.isSaved,
                        onClick = { if (!state.isBusy) onAnswerHelp(card.memberId, DateAnswer.Yes) },
                        modifier = item,
                    )
                    AnswerButton(
                        stringResource(R.string.poll_help_cannot),
                        selected = answer == DateAnswer.No && card.isSaved,
                        onClick = { if (!state.isBusy) onAnswerHelp(card.memberId, DateAnswer.No) },
                        modifier = item,
                    )
                }
                if (card.isSaved) {
                    FormHint(stringResource(if (answer == DateAnswer.Yes) R.string.poll_help_said_yes else R.string.poll_help_said_no))
                }
            }
        }
        if (state.withdrawable.isNotEmpty()) {
            GlassSection(stringResource(R.string.poll_help_section_withdraw)) {
                Text(stringResource(R.string.poll_help_withdraw_hint), fontWeight = FontWeight.SemiBold)
                state.withdrawable.forEach { card ->
                    GlassButton(
                        if (card.isMe) stringResource(R.string.poll_help_withdraw) else stringResource(R.string.poll_help_withdraw_for, card.firstName),
                        onClick = { onAnswerHelp(card.memberId, DateAnswer.No) },
                        enabled = !state.isBusy,
                        danger = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (state.canManage && state.isOpen) {
            GlassSection(stringResource(R.string.poll_for_author)) {
                Text(stringResource(R.string.poll_help_close_hint), fontWeight = FontWeight.SemiBold)
                GlassButton(stringResource(R.string.poll_close_confirm), onClick = { confirmClose = true }, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth())
            }
        }
        // A responsible adult of the child who asked may take it down at once (PRODUIT, 30/11).
        if (state.canDelete && (!state.isOpen || !state.canManage)) {
            GlassButton(
                stringResource(R.string.poll_delete),
                onClick = { confirmDelete = true },
                enabled = !state.isBusy,
                danger = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            )
        }
    }
    if (confirmClose) {
        FamConfirmDialog(
            title = stringResource(R.string.poll_close_title),
            body = stringResource(R.string.poll_help_close_body),
            confirm = stringResource(R.string.dialog_close_poll),
            onConfirm = { confirmClose = false; onClose() },
            onDismiss = { confirmClose = false },
        )
    }
    if (confirmDelete) {
        FamConfirmDialog(
            title = stringResource(R.string.poll_delete_title),
            body = stringResource(R.string.poll_delete_body),
            confirm = stringResource(R.string.dialog_delete_poll),
            danger = true,
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** « Ven. 4 décembre, 19 h – 23 h », or « Pas de date ni heure » for « Peu importe ». */
@Composable
internal fun helpWhen(poll: Poll, today: LocalDate): String {
    val (day, time) = poll.helpDay ?: return stringResource(R.string.poll_help_any_day)
    val dayLabel = optionLabel(poll.copy(kind = Poll.Kind.Date, options = listOf(Poll.dateOptionKey(day, null))), 0, today)
    val end = poll.help?.endTime
    return when {
        time != null && end != null -> stringResource(R.string.poll_help_when_range, dayLabel, frenchTime(time), frenchTime(end))
        time != null -> elidedStringResource(R.string.poll_help_when_from, dayLabel, frenchTime(time))
        else -> dayLabel
    }
}

/** « 19 h », « 19 h 30 ». */
internal fun frenchTime(time: java.time.LocalTime): String =
    formatTime(time)

/** « sam. 19 », the day of « 🗓️ Choisir le sam. 19 ». */
internal fun leaderDayLabel(poll: Poll, index: Int): String {
    val day = Poll.dateOption(poll.options.getOrNull(index).orEmpty())?.first ?: return ""
    return day.format(LEADER_DAY)
}

private val LEADER_DAY = DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)

/** The kind on a lilac pill, the question, then « Par Inès · jusqu'au 30 novembre · 3 sur 5 ont répondu ». */
@Composable
private fun Header(state: PollDetailUiState.Success, today: LocalDate, onOpenEvent: (String) -> Unit) {
    val poll = state.poll
    GlassSection(null) {
        Text(
            kindLabel(poll.kind),
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.bodySmall,
            color = GlassColors.Lilac,
            modifier = Modifier.clip(FamRadius.SmallShape).background(GlassColors.LilacPale).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Text(
            poll.question,
            fontWeight = FontWeight.ExtraBold,
            fontSize = FamSize.Large,
            lineHeight = 30.sp,
            modifier = Modifier.semantics { heading() },
        )
        val status = when {
            poll.kind == Poll.Kind.Help && poll.isComplete -> stringResource(R.string.poll_help_complete)
            poll.kind == Poll.Kind.Help && !state.isOpen -> stringResource(R.string.poll_closed)
            poll.kind == Poll.Kind.Help -> null
            poll.chosen != null -> stringResource(R.string.poll_chosen_date, optionLabel(poll, poll.chosen, today))
            !state.isOpen -> stringResource(R.string.poll_closed)
            poll.closesAt != null -> stringResource(R.string.poll_until, closingDayLabel(lastDayOf(poll.closesAt)))
            else -> null
        }
        val by = if (state.isMine) stringResource(R.string.poll_by_me) else stringResource(R.string.poll_by, state.authorName)
        val count = if (state.askedCount > 0 || state.outCount > 0) {
            pluralStringResource(R.plurals.polls_answered_of, state.answeredCount, state.answeredCount, state.askedCount) +
                if (state.outCount > 0) " · " + pluralStringResource(R.plurals.poll_out_count, state.outCount, state.outCount) else ""
        } else {
            null
        }
        Text(listOfNotNull(by, status, count).joinToString(" · "), fontWeight = FontWeight.Bold, color = GlassColors.Soft)
        if (state.isOpen) {
            Text(
                if (state.notAnsweredNames.isEmpty()) {
                    stringResource(R.string.poll_everyone_answered)
                } else {
                    stringResource(R.string.poll_not_answered, state.notAnsweredNames.joinToString(", "))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = GlassColors.Soft,
            )
        }
        val eventId = poll.createdEventId
        if (eventId != null) {
            GlassButton(stringResource(R.string.poll_see_event), onClick = { onOpenEvent(eventId) }, strong = true, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * « Ma réponse », or « Réponse de Noé » for a child I answer for. A date: its day and hour, « En
 * tête », its counts, a bar (dark lilac for yes, lilac for maybe), then Oui, Peut-être, Non. A free
 * choice: one pill per answer. Mine is sent by the button at the bottom, a child's here. A child
 * has « 🙅 Noé n'est pas concerné » below (l'admin, 17/12): one touch, and the card folds to
 * « 🙅 Noé : pas concerné · Changer ».
 */
@Composable
private fun AnswerSection(
    poll: Poll,
    card: AnswerCard,
    results: List<OptionResult>,
    today: LocalDate,
    onAnswer: (String, Int, DateAnswer) -> Unit,
    onToggleChoice: (String, Int) -> Unit,
    onSend: (String) -> Unit,
    onOut: (String) -> Unit,
    onReopen: (String) -> Unit,
    enabled: Boolean,
) {
    GlassSection(if (card.isMe) stringResource(R.string.poll_my_answer) else elidedStringResource(R.string.poll_answer_for, card.firstName)) {
        if (card.isOut) {
            OutFolded(card, onReopen = { onReopen(card.memberId) }, enabled = enabled)
            return@GlassSection
        }
        card.outBy?.let { by ->
            FormHint("🙅 " + if (by.isNotEmpty()) stringResource(R.string.poll_out_by, by) else stringResource(R.string.poll_out_by_adult))
        }
        if (poll.kind == Poll.Kind.Date) {
            poll.options.indices.forEach { i ->
                DateAnswerRow(poll, i, results.firstOrNull { it.index == i }, card, today, onAnswer)
            }
        } else if (poll.multiple) {
            poll.options.indices.forEach { i ->
                val selected = i in card.draft.choices
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = selected, role = Role.Checkbox) { onToggleChoice(card.memberId, i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = selected, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Text(optionLabel(poll, i, today), style = MaterialTheme.typography.bodyLarge)
                }
            }
        } else {
            ChipGroup {
                poll.options.indices.forEach { i ->
                    FormChip(optionLabel(poll, i, today), selected = i in card.draft.choices, onClick = { onToggleChoice(card.memberId, i) })
                }
            }
        }
        if (card.incomplete) {
            FormHint(
                stringResource(if (poll.kind == Poll.Kind.Date) R.string.poll_answer_incomplete else R.string.poll_answer_none_chosen),
                isError = true,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (card.isSaved) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = GlassColors.Green)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.poll_answer_saved), fontWeight = FontWeight.Bold, color = GlassColors.Green)
            }
        } else if (!card.isMe) {
            GlassButton(elidedStringResource(R.string.poll_answer_send_for, card.firstName), onClick = { onSend(card.memberId) }, enabled = enabled, strong = true, modifier = Modifier.fillMaxWidth())
        }
        if (card.canBeOut) {
            FamButton(
                text = if (card.isMe) stringResource(R.string.poll_out_me) else stringResource(R.string.poll_out_for, card.firstName),
                onClick = { onOut(card.memberId) },
                kind = FamButtonKind.Secondary,
                enabled = enabled,
                leading = "🙅",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** « 🙅 Noé : pas concerné » and « Changer », which opens the answers again. */
@Composable
private fun OutFolded(card: AnswerCard, onReopen: () -> Unit, enabled: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "🙅 " + if (card.isMe) stringResource(R.string.poll_out_done_me) else stringResource(R.string.poll_out_done, card.firstName),
            fontWeight = FontWeight.ExtraBold,
            color = GlassColors.Brown,
            modifier = Modifier.weight(1f),
        )
        FamTextButton(stringResource(R.string.poll_out_change), onClick = onReopen, enabled = enabled)
    }
}

/** One date: « Sam. 19 déc. 12 h », « En tête », its counts, the bar, and the three answers. */
@Composable
private fun DateAnswerRow(poll: Poll, index: Int, result: OptionResult?, card: AnswerCard, today: LocalDate, onAnswer: (String, Int, DateAnswer) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        // One flat row, the date taking the room, then the counts under it: the nested rows left big holes
        // around the leading date (AUDIT-25, PLA-01).
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayAndHour(poll, index, today, Modifier.weight(1f))
            if (result != null && (result.isLeader || result.isChosen)) LeaderPill(result.isChosen)
        }
        if (result != null) {
            Text(
                countsLabel(result),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                color = GlassColors.Soft,
            )
        }
        if (result != null) {
            val yes = result.yesNames.size
            val maybe = result.maybeNames.size
            val total = (askedCount(poll) ?: (yes + maybe)).coerceAtLeast(yes + maybe).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(10.dp).clip(FamRadius.Circle).background(GlassColors.Line).clearAndSetSemantics { }) {
                if (yes > 0) Box(Modifier.weight(yes.toFloat()).fillMaxHeight().background(GlassColors.Lilac))
                if (maybe > 0) Box(Modifier.weight(maybe.toFloat()).fillMaxHeight().background(GlassColors.LilacLight))
                val rest = total - yes - maybe
                if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
            }
        }
        val chosen = card.draft.answers.getOrNull(index)
        // The same track as on the tile of the Gazette: one under the other when a word does not fit (large
        // text, small phone), so « Peut-être » is never cut.
        val answers = DateAnswer.entries
        FamAnswerSegment(
            words = answers.map { answerLabel(it) },
            chosen = chosen?.let(answers::indexOf),
            onChoose = { onAnswer(card.memberId, index, answers[it]) },
        )
    }
}

/** « Sam. 19 déc. » in bold, then « 12 h » lighter; the text itself for an option that is not a date. */
@Composable
private fun DayAndHour(poll: Poll, index: Int, today: LocalDate, modifier: Modifier = Modifier) {
    val parsed = Poll.dateOption(poll.options.getOrNull(index).orEmpty())
    if (parsed == null) {
        Text(optionLabel(poll, index, today), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, modifier = modifier)
        return
    }
    val (day, time) = parsed
    if (isLargeText()) {
        // One under the other: side by side, « 12 h » was cut letter by letter (PLA-101, AUDIT-36).
        Column(modifier) {
            Text(shortDayLabel(day), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            if (time != null) Text(formatTime(time), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = GlassColors.Soft)
        }
        return
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(shortDayLabel(day), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
        if (time != null) {
            Text(
                formatTime(time),
                softWrap = false,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
                color = GlassColors.Soft,
            )
        }
    }
}

/** « En tête », or « Retenue » once chosen, on a pale green pill. */
@Composable
private fun LeaderPill(chosen: Boolean) {
    Text(
        stringResource(if (chosen) R.string.poll_chosen else R.string.poll_leading),
        fontWeight = FontWeight.ExtraBold,
        style = MaterialTheme.typography.bodySmall,
        color = GlassColors.Green,
        modifier = Modifier.clip(FamRadius.SmallShape).background(GlassColors.GreenPale).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** « Je peux » or « Je ne peux pas » of a coup de main: brown when chosen, white with a light edge otherwise. 56 dp high. */
@Composable
private fun AnswerButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = FamRadius.ButtonShape
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) GlassColors.Brown else Fam.Surface)
            .then(if (selected) Modifier else Modifier.border(1.5.dp, GlassColors.Line, shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) Fam.OnDark else GlassColors.Brown,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun countsLabel(result: OptionResult): String = pollCountsLabel(result.yesNames.size, result.maybeNames.size)

/** How many can answer, for the width of the bars: everyone asked, or null when unknown. */
private fun askedCount(poll: Poll): Int? = poll.askedIds.size.takeIf { it > 0 }

/** A line of the results: the option, its counts and names, « Choisir cette date » for the author. */
@Composable
private fun ResultRow(poll: Poll, result: OptionResult, today: LocalDate, canChoose: Boolean, onChoose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        val label = optionLabel(poll, result.index, today)
        val leads = result.isChosen || result.isLeader
        if (isTightLine()) {
            // The pill under the date: beside it, « 19 décembre » was cut in the word.
            Text(label, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            if (leads) LeaderPill(result.isChosen)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                if (leads) LeaderPill(result.isChosen)
            }
        }
        val counts = if (poll.kind == Poll.Kind.Date) countsLabel(result) else stringResource(R.string.poll_count_choice, result.yesNames.size)
        Text(counts, fontWeight = FontWeight.Bold, color = GlassColors.Soft)
        if (result.yesNames.isNotEmpty()) {
            Text(
                if (poll.kind == Poll.Kind.Date) stringResource(R.string.poll_yes_names, result.yesNames.joinToString(", ")) else result.yesNames.joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (result.maybeNames.isNotEmpty()) {
            Text(stringResource(R.string.poll_maybe_names, result.maybeNames.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
        }
        if (canChoose) GlassButton(stringResource(R.string.poll_choose_date), onChoose, modifier = Modifier.padding(top = 4.dp))
    }
}

/** « Par foyer »: a column per date, a row per member asked, ✓ ? ✗ or – while not answered. */
@Composable
private fun AnswersTable(poll: Poll, table: List<TableGroup>) {
    val yes = stringResource(R.string.poll_answer_yes)
    val maybe = stringResource(R.string.poll_answer_maybe)
    val no = stringResource(R.string.poll_answer_no)
    GlassSection(stringResource(R.string.poll_by_household)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
            Spacer(Modifier.weight(1.4f))
            poll.options.indices.forEach { i ->
                Text(shortDateLabel(poll, i), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        table.forEach { group ->
            Text(
                group.household,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = GlassColors.Soft,
                modifier = Modifier.padding(top = 8.dp),
            )
            group.rows.forEach { row ->
                // Read aloud as « Camille : sam. 19/12 oui, dim. 20/12 peut-être ».
                val spoken = row.firstName + " : " + poll.options.indices.joinToString(", ") { i ->
                    shortDateLabel(poll, i) + " " + when (row.answers[i]) {
                        DateAnswer.Yes -> yes
                        DateAnswer.Maybe -> maybe
                        DateAnswer.No -> no
                        null -> "–"
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp).clearAndSetSemantics { contentDescription = spoken },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.firstName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.4f))
                    row.answers.forEach { answer ->
                        Text(
                            when (answer) {
                                DateAnswer.Yes -> "✓"
                                DateAnswer.Maybe -> "?"
                                DateAnswer.No -> "✗"
                                null -> "–"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (answer) {
                                DateAnswer.Yes -> GlassColors.Green
                                DateAnswer.No -> GlassColors.Danger
                                DateAnswer.Maybe -> GlassColors.Lilac
                                null -> GlassColors.Soft
                            },
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun answerLabel(answer: DateAnswer): String = stringResource(
    when (answer) {
        DateAnswer.Yes -> R.string.poll_answer_yes
        DateAnswer.Maybe -> R.string.poll_answer_maybe
        DateAnswer.No -> R.string.poll_answer_no
    },
)

/** Fictional data for previews and screenshots. */
/** A « coup de main » with one helper found out of two (récit 129 bis), for previews and screenshots. */
internal fun previewHelpDetail(): PollDetailUiState.Success {
    val base = previewPollDetail()
    return base.copy(
        poll = base.poll.copy(
            kind = Poll.Kind.Help,
            question = "Qui peut garder Noé vendredi soir ?",
            options = listOf("2026-12-04 19:00"),
            closesAt = Instant.parse("2026-12-04T23:00:00Z"),
            help = fr.familia.app.core.model.HelpAsk(2, "Il dîne à 19 h 30. Merci !", java.time.LocalTime.of(23, 0), "Foyer Petit"),
        ),
        answers = listOf(
            AnswerCard("me", "Camille", isMe = true, draft = Draft(listOf(DateAnswer.Yes)), isSaved = true),
        ),
        results = listOf(OptionResult(0, listOf("Camille"), emptyList(), isLeader = false, isChosen = false)),
        table = emptyList(),
        answeredCount = 2,
    )
}

internal fun previewPollDetail(kind: Poll.Kind = Poll.Kind.Date): PollDetailUiState.Success {
    val poll = Poll(
        id = "p1",
        kind = kind,
        question = if (kind == Poll.Kind.Date) "Quand fait-on le repas de Noël ?" else "Quel restaurant pour l'anniversaire ?",
        options = if (kind == Poll.Kind.Date) listOf("2026-12-19 12:30", "2026-12-20", "2026-12-26") else listOf("La Pizzeria", "Le Bistrot", "La Crêperie"),
        multiple = false,
        askedIds = listOf("me", "jules", "noe", "ines", "lou"),
        viewerIds = listOf("ines", "me", "jules", "noe", "lou"),
        eventId = null,
        closesAt = Instant.parse("2026-11-30T23:00:00Z"),
        closed = false,
        chosen = null,
        createdEventId = null,
        authorId = "ines",
        authorName = "Inès",
        createdAt = null,
    )
    val date = kind == Poll.Kind.Date
    return PollDetailUiState.Success(
        poll = poll,
        isOpen = true,
        isMine = false,
        authorName = "Inès",
        answers = listOf(
            AnswerCard("me", "Camille", isMe = true, draft = if (date) Draft(listOf(DateAnswer.Yes, DateAnswer.Maybe, DateAnswer.No)) else Draft(choices = setOf(1)), isSaved = true),
            AnswerCard("noe", "Noé", isMe = false, draft = if (date) Draft(listOf(DateAnswer.Yes, null, null)) else Draft(), isSaved = false),
        ),
        results = listOf(
            OptionResult(0, listOf("Camille", "Inès", "Lou"), listOf(), isLeader = true, isChosen = false),
            OptionResult(1, listOf("Inès"), listOf("Camille"), isLeader = false, isChosen = false),
            OptionResult(2, listOf(), listOf("Lou"), isLeader = false, isChosen = false),
        ),
        table = if (date) {
            listOf(
                TableGroup("Foyer Martin", listOf(TableRow("Camille", listOf(DateAnswer.Yes, DateAnswer.Maybe, DateAnswer.No)), TableRow("Jules", listOf(null, null, null)), TableRow("Noé", listOf(null, null, null)))),
                TableGroup("Foyer Petit", listOf(TableRow("Inès", listOf(DateAnswer.Yes, DateAnswer.Yes, DateAnswer.No)), TableRow("Lou", listOf(DateAnswer.Yes, DateAnswer.No, DateAnswer.Maybe)))),
            )
        } else {
            emptyList()
        },
        notAnsweredNames = listOf("Jules", "Noé"),
        canManage = false,
        canChooseDate = false,
        answeredCount = 3,
        askedCount = 5,
    )
}

@FamiliaPreviews
@Composable
private fun PollDetailScreenPreview() {
    FamiliaTheme {
        Surface {
            PollDetailScreen(previewPollDetail(), { _, _, _ -> }, { _, _ -> }, {}, {}, { _, _ -> }, {}, {}, {}, {}, today = LocalDate.of(2026, 11, 20))
        }
    }
}
