package fr.familia.app.feature.tales

import fr.familia.app.core.theme.FamRadius
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleBallotEnd
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.taleWait
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.frenchCount
import fr.familia.app.feature.feed.publish.PublishButton
import fr.familia.app.feature.feed.publish.PublishHeader
import fr.familia.app.feature.feed.publish.PublishSectionTitle
import fr.familia.app.feature.feed.publish.PublishTileShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/*
 * Le volet de « L'histoire sans fin » (maquette FIGE-v6, B à G): like the poll, the sheet of Publier
 * changes on the spot. Begin a story (three beginnings offered, or one's own), write the next
 * sentence seeing only the last one, the orange box when someone wrote just before, the calm words
 * of the two last authors. The button « Publier » style B stays fixed above the keyboard.
 */

/** The actions of the volet. */
class TaleSheetActions(
    val onText: (String) -> Unit = {},
    val onChoose: (String) -> Unit = {},
    val onWriteFor: (String?) -> Unit = {},
    val onSend: () -> Unit = {},
    /** An end touched in the vote (I). */
    val onPick: (String) -> Unit = {},
)

/**
 * The volet, stateless. [onBackToPost]: « ‹ Revenir au mot simple » when it came from the row of
 * Publier (null when opened from the tile or Ma journée).
 */
@Composable
fun TaleSheetScreen(
    me: Member,
    state: TaleSheetUiState,
    actions: TaleSheetActions,
    onBackToPost: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // While it closes (sent), and when my own voice moves the story to its next time before the answer
    // comes back, what was there stays: no flash of an empty « Nouvelle histoire » (retour du 29/12).
    val last = remember { arrayOfNulls<TaleSheetUiState.Ready>(1) }
    val now = state as? TaleSheetUiState.Ready
    val before = last[0]
    if (now != null && !(now.sending && before?.open != null && now.status != before.status)) last[0] = now
    val ready = last[0]
    val open = ready?.open
    val waiting = ready != null && ready.wait > 0
    Column(modifier.fillMaxWidth().imePadding()) {
        PublishHeader(
            me = me,
            subtitle = stringResource(
                when {
                    open == null -> R.string.tale_sheet_new_subtitle
                    open.status == TaleStatus.Ending -> R.string.tale_sheet_end_subtitle
                    open.status == TaleStatus.Voting -> R.string.tale_sheet_vote_subtitle
                    waiting -> R.string.tale_title
                    else -> R.string.tale_sheet_write_subtitle
                },
            ),
            heading = stringResource(
                when (open?.status) {
                    TaleStatus.Ending -> R.string.tale_write_end
                    TaleStatus.Voting -> R.string.tale_day_vote_title
                    else -> R.string.tale_title
                },
            ),
            closeLabel = stringResource(R.string.gazette_post_close),
            onClose = { if (ready?.sending != true) onClose() },
        )
        Box(Modifier.weight(1f, fill = false)) {
            when {
                ready == null -> SkeletonList(Modifier.fillMaxWidth().padding(16.dp), count = 3)
                open == null -> StartForm(ready, actions, onBackToPost)
                open.status == TaleStatus.Ending -> EndForm(ready, open, actions, onBackToPost)
                open.status == TaleStatus.Voting -> VoteForm(ready, actions, onBackToPost)
                else -> WriteForm(ready, open, actions, onBackToPost)
            }
        }
        if (ready != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Fam.Cream.copy(alpha = 0f), Fam.Cream), endY = 40f)),
            ) {
                val button = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp)
                if (waiting || ready.closed) {
                    FamButton(stringResource(R.string.tale_close), onClick = onClose, modifier = button.fillMaxWidth(), kind = FamButtonKind.Secondary)
                } else {
                    val kid = ready.children.firstOrNull { it.id == ready.forId }?.firstName
                    PublishButton(
                        when {
                            open == null -> stringResource(R.string.tale_start_send)
                            open.status == TaleStatus.Ending && kid != null -> stringResource(R.string.tale_end_send_kid, kid)
                            open.status == TaleStatus.Ending -> stringResource(R.string.tale_end_send)
                            open.status == TaleStatus.Voting -> stringResource(R.string.tale_vote_send)
                            open.countdown == 1 -> stringResource(R.string.tale_write_last)
                            else -> stringResource(R.string.tale_write_send)
                        },
                        on = ready.canSend,
                        busy = ready.sending,
                        onClick = actions.onSend,
                        modifier = button,
                    )
                }
            }
        }
    }
}

/** « ‹ Revenir au mot simple ». */
@Composable
private fun BackToPost(onClick: () -> Unit) {
    Text(
        "‹ " + stringResource(R.string.publish_poll_back),
        color = Fam.BandTerracotta,
        fontSize = FamSize.Text,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    )
}

/** B and C: the rule in one sentence, three beginnings, the field of the first sentence. */
@Composable
private fun StartForm(state: TaleSheetUiState.Ready, actions: TaleSheetActions, onBackToPost: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        if (onBackToPost != null) BackToPost(onBackToPost)
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (onBackToPost == null) 16.dp else 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Notice(stringResource(R.string.tale_sheet_rule), Fam.AccentPale, Fam.Filet)
            if (state.moved) Notice(stringResource(R.string.tale_sheet_started_meanwhile), TaleOrangePale, TaleOrange)
            PublishSectionTitle(stringResource(R.string.tale_sheet_starters))
            state.starters.forEach { starter ->
                StarterRow(starter, selected = state.chosen == starter) { actions.onChoose(starter) }
            }
            SentenceField(
                label = stringResource(R.string.tale_sheet_first),
                hint = stringResource(R.string.tale_sheet_first_hint),
                text = state.text,
                onText = actions.onText,
            )
            Problems(state)
        }
    }
}

/** D, E and F: the traits, the last sentence, the field (or the calm words of F), « J'écris pour ». */
@Composable
private fun WriteForm(state: TaleSheetUiState.Ready, open: Tale, actions: TaleSheetActions, onBackToPost: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        if (onBackToPost != null) BackToPost(onBackToPost)
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (onBackToPost == null) 16.dp else 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.moved) Notice(stringResource(R.string.tale_sheet_moved), TaleOrangePale, TaleOrange)
            LastSentence(open, state.mine)
            if (state.wait > 0) {
                Notice(waitWords(state.wait, open), Fam.AccentPale, Fam.Filet)
            } else {
                SentenceField(
                    label = stringResource(R.string.tale_sheet_next),
                    hint = stringResource(R.string.tale_sheet_next_hint),
                    text = state.text,
                    onText = actions.onText,
                )
            }
            if (state.children.isNotEmpty()) WriteForRow(state.children, state.forId, actions.onWriteFor)
            if (state.wait == 0) {
                Text(stringResource(R.string.tale_sheet_final), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
                Problems(state)
            }
        }
    }
}

/**
 * E: the two last sentences to remind, « Ma fin / Pour Jules » for a parent, the field of the end
 * (filled with the end already written, « Modifier ma fin »), « n / 200 », the secret in one sentence.
 */
@Composable
private fun EndForm(state: TaleSheetUiState.Ready, open: Tale, actions: TaleSheetActions, onBackToPost: (() -> Unit)?) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.saved, state.forId) { if (state.saved) scroll.animateScrollTo(0) }
    Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
        if (onBackToPost != null) BackToPost(onBackToPost)
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (onBackToPost == null) 16.dp else 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.closed) Notice(stringResource(R.string.tale_sheet_closed), TaleOrangePale, TaleOrange)
            if (state.saved && !state.closed) SavedNext(R.string.tale_saved_next_end, state)
            TaleRecentText(open, Fam.Ink, Fam.InkSoft)
            if (state.children.isNotEmpty()) VoiceChoice(stringResource(R.string.tale_sheet_end_mine), state.children, state.forId, actions.onWriteFor)
            SentenceField(
                label = stringResource(R.string.tale_sheet_end_label),
                hint = stringResource(R.string.tale_sheet_end_hint),
                text = state.text,
                onText = actions.onText,
            )
            val until = open.votingAt?.let { taleWhen(it, taleToday()) } ?: stringResource(R.string.tale_when_tomorrow)
            Text(stringResource(R.string.tale_sheet_end_help, until), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
            Problems(state)
        }
    }
}

/**
 * I: « Personne ne sait qui a écrit quoi, ni qui vote pour quoi. », the ends as radio buttons in my
 * own order, my end (or the child's) dashed and greyed, never touchable, « Mon vote / Pour Jules ».
 */
@Composable
private fun VoteForm(state: TaleSheetUiState.Ready, actions: TaleSheetActions, onBackToPost: (() -> Unit)?) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.saved, state.forId) { if (state.saved) scroll.animateScrollTo(0) }
    Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
        if (onBackToPost != null) BackToPost(onBackToPost)
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (onBackToPost == null) 16.dp else 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.closed) Notice(stringResource(R.string.tale_sheet_closed), TaleOrangePale, TaleOrange)
            if (state.saved && !state.closed) SavedNext(R.string.tale_saved_next_vote, state)
            Text(stringResource(R.string.tale_sheet_vote_help), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
            if (state.children.isNotEmpty()) VoiceChoice(stringResource(R.string.tale_sheet_vote_mine), state.children, state.forId, actions.onWriteFor)
            val kid = state.children.firstOrNull { it.id == state.forId }?.firstName
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.ballot.forEachIndexed { i, end ->
                    BallotRow(
                        end = end,
                        position = i + 1,
                        total = state.ballot.size,
                        selected = state.picked == end.key,
                        own = end.key == state.ownKey,
                        ownLabel = if (kid != null) stringResource(R.string.tale_vote_own_kid, kid) else stringResource(R.string.tale_vote_own),
                        onClick = { actions.onPick(end.key) },
                    )
                }
            }
            Problems(state)
        }
    }
}

/** « C'est enregistré. Maintenant, choisis pour Jules. »: one voice given, the volet now on the next one. */
@Composable
private fun SavedNext(words: Int, state: TaleSheetUiState.Ready) {
    val who = state.children.firstOrNull { it.id == state.forId }?.firstName ?: stringResource(R.string.tale_you)
    TaleVotedLine(stringResource(words, who), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/** One end of the vote: a radio, the end in serif; selected: terracotta; mine: dashed, greyed, its line under. */
@Composable
private fun BallotRow(end: TaleBallotEnd, position: Int, total: Int, selected: Boolean, own: Boolean, ownLabel: String, onClick: () -> Unit) {
    val shape = FamRadius.CardShape
    val spoken = if (own) stringResource(R.string.tale_vote_own_a11y) else stringResource(R.string.tale_vote_a11y, position, total)
    val edge = when {
        selected -> Modifier.border(2.5.dp, Fam.BandTerracotta, shape)
        own -> Modifier.dashedBorder(Fam.BallotEdge, 16.dp)
        else -> Modifier.border(1.5.dp, Fam.BallotEdge, shape)
    }
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(
                when {
                    selected -> Fam.BallotSelected
                    own -> Fam.BallotMine
                    else -> Fam.OnDark
                },
            )
            .then(edge)
            .selectable(selected = selected, enabled = !own, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "$spoken. ${end.text}" }
            .padding(12.dp),
    ) {
        Radio(selected, own)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(end.text, style = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Text, lineHeight = 23.sp), color = if (own) Fam.TaleSoft else Fam.Ink)
            if (own) Text(ownLabel, color = Fam.TaleSoft, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** The drawn radio of 22: empty, filled terracotta with a white ring, or greyed. */
@Composable
private fun Radio(on: Boolean, disabled: Boolean) {
    val ring = when {
        disabled -> Fam.BallotEdge
        on -> Fam.BandTerracotta
        else -> Fam.TaleSoft
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(top = 2.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(if (disabled) Fam.BallotMine else Fam.Surface)
            .border(2.dp, ring, CircleShape)
            .clearAndSetSemantics { },
    ) {
        if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(Fam.BandTerracotta))
    }
}

/** A dashed edge, drawn: Compose has no dashed border. */
private fun Modifier.dashedBorder(color: Color, radius: androidx.compose.ui.unit.Dp): Modifier = drawBehind {
    val stroke = 1.5.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/**
 * « Ma fin | Pour Jules » (E), « Mon vote | Pour Jules » (I): who the end or the vote counts for, a
 * segmented choice of 56; the chosen part dark.
 */
@Composable
private fun VoiceChoice(mine: String, children: List<Member>, forId: String?, onChoose: (String?) -> Unit) {
    val shape = FamRadius.ButtonShape
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Fam.AnswerTrack)
            .border(1.5.dp, Fam.TaleSoft, shape)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        val parts = listOf<Pair<String?, String>>(null to mine) + children.map { it.id to stringResource(R.string.tale_sheet_for_kid, it.firstName) }
        parts.forEach { (id, label) ->
            val on = id == forId
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(if (on) Fam.Ink else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onChoose(id) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(label, color = if (on) Fam.OnDark else Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            }
        }
    }
}

private val TaleOrange = Fam.Waits
private val TaleOrangePale = Fam.WaitsPale

@Composable
private fun Notice(text: String, background: Color, edge: Color) {
    Text(
        text,
        color = Fam.Ink,
        fontSize = FamSize.Text,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .clip(PublishTileShape)
            .background(background)
            .border(1.5.dp, edge, PublishTileShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** « ⏳ Deux autres membres doivent écrire avant que tu puisses réécrire. L'histoire se dévoile dim. 27 déc. » */
@Composable
private fun waitWords(wait: Int, open: Tale): String {
    // « dim. 27 déc. » already ends with its dot: the sentence gives the last one (audit design 20/12).
    val day = open.revealAt?.let { taleDayLabel(it) }.orEmpty().removeSuffix(".")
    return pluralStringResource(R.plurals.tale_sheet_wait, wait, day)
}

/** How many sentences stay hidden, then the three last ones in serif italic and who the last is from. */
@Composable
private fun LastSentence(open: Tale, mine: TaleMine?) {
    val hidden = taleHiddenCount(open)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hidden > 0) {
            Text(pluralStringResource(R.plurals.tale_hidden_sentences, hidden, hidden), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        }
        TaleRecentText(open, Fam.Ink, Fam.InkSoft)
        val mineLast = mine?.lastAt != null && mine.lastAt == open.count && taleWait(open.count, mine) > 0
        Text(
            stringResource(
                when {
                    mineLast -> R.string.tale_sheet_last_mine
                    open.shown.size > 1 -> R.string.tale_sheet_recent_secret
                    else -> R.string.tale_sheet_last_secret
                },
            ),
            color = Fam.InkSoft,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** One beginning offered: a white line of 56, terracotta once touched. */
@Composable
private fun StarterRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = Fam.Ink,
        fontSize = FamSize.Body,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(if (selected) Fam.AccentPale else Fam.Surface)
            .border(if (selected) 2.dp else 1.5.dp, if (selected) Fam.BandTerracotta else Fam.Filet, PublishTileShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

/** The field of a sentence: its label, the text in serif, « n / 200 » under it. */
@Composable
private fun SentenceField(label: String, hint: String, text: String, onText: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PublishTileShape)
            .background(Fam.Surface)
            .border(1.5.dp, Fam.Filet, PublishTileShape)
            .clickable(onClickLabel = label) { focus.requestFocus() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label.uppercase(java.util.Locale.FRANCE), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        val style = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Title, lineHeight = 25.sp, color = Fam.Ink, fontWeight = FontWeight.SemiBold)
        BasicTextField(
            value = text,
            onValueChange = { value -> if (value.length <= Tale.MAX_TEXT) onText(value) },
            textStyle = style,
            cursorBrush = SolidColor(Fam.BandTerracotta),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).focusRequester(focus).semantics { contentDescription = label },
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text(hint, style = style.copy(color = Fam.InkSoft, fontWeight = FontWeight.Normal))
                    inner()
                }
            },
        )
        Text(
            stringResource(R.string.publish_text_count, text.length, frenchCount(Tale.MAX_TEXT)),
            color = Fam.InkSoft,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** « ✍️ J'écris pour : moi › »: only for a parent of a child without the app. */
@Composable
private fun WriteForRow(children: List<Member>, forId: String?, onWriteFor: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val me = stringResource(R.string.tale_sheet_for_me)
    val who = children.firstOrNull { it.id == forId }?.firstName ?: me
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(PublishTileShape)
                .background(Fam.Surface)
                .border(1.5.dp, Fam.Filet, PublishTileShape)
                .clickable(role = Role.Button) { open = true }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text("✍️", fontSize = FamSize.Title, modifier = Modifier.clearAndSetSemantics { })
            Text(stringResource(R.string.tale_sheet_for, who), color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
            Text("›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(me, fontSize = FamSize.Body) }, onClick = { open = false; onWriteFor(null) }, modifier = Modifier.heightIn(min = 56.dp))
            children.forEach { child ->
                DropdownMenuItem(text = { Text(child.firstName, fontSize = FamSize.Body) }, onClick = { open = false; onWriteFor(child.id) }, modifier = Modifier.heightIn(min = 56.dp))
            }
        }
    }
}

/** What is missing or went wrong, under the field. */
@Composable
private fun Problems(state: TaleSheetUiState.Ready) {
    val words = when {
        state.pickTouched -> stringResource(R.string.tale_sheet_pick)
        state.emptyTouched -> stringResource(R.string.tale_sheet_empty)
        state.childWait > 0 -> {
            val name = state.children.firstOrNull { it.id == state.forId }?.firstName.orEmpty()
            pluralStringResource(R.plurals.tale_sheet_child_wait, state.childWait, name, state.childWait)
        }
        state.failed -> stringResource(R.string.tale_failed)
        else -> null
    } ?: return
    Text(
        words,
        color = MaterialTheme.colorScheme.error,
        fontSize = FamSize.Text,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * « Passer à la fin ? » (concours de fins, maquette P): the common window before the admin's « Passer
 * à la fin », because it is not undone; « Annuler » then « Passer à la fin » filled. The ends of the
 * 7th day or of 30 sentences are the server's and ask nothing.
 */
@Composable
fun TaleSkipDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.tale_skip_title),
        body = stringResource(R.string.tale_skip_body),
        confirm = stringResource(R.string.tale_admin_skip),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** What the row of Publier says (A, A bis). */
data class TaleRowState(val open: Tale?, val mine: TaleMine?)

/**
 * A: « Commencer une histoire sans fin · Une phrase chacun, dévoilée à la fin › », with the dragon.
 * A bis: « Écrire la suite de l'histoire · 4 phrases déjà écrites », or, for one of the two last
 * authors, « L'histoire sans fin · encore n phrase(s) avant ton tour », still touchable to read.
 */
@Composable
fun TalePublishRow(row: TaleRowState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val open = row.open
    val wait = open?.takeIf { it.writing }?.let { taleWait(it.count, row.mine) } ?: 0
    val title = when {
        open == null -> stringResource(R.string.tale_row_start)
        open.status == TaleStatus.Ending -> stringResource(R.string.tale_row_end)
        open.status == TaleStatus.Voting -> stringResource(R.string.tale_row_vote)
        wait > 0 -> stringResource(R.string.tale_title)
        else -> stringResource(R.string.tale_row_write)
    }
    val countdown = open?.countdown
    val detail = when {
        open == null -> stringResource(R.string.tale_row_start_detail)
        open.status == TaleStatus.Ending -> stringResource(R.string.tale_row_end_detail)
        open.status == TaleStatus.Voting -> pluralStringResource(R.plurals.tale_voting_title, open.ends.size, open.ends.size)
        wait > 0 -> pluralStringResource(R.plurals.tale_row_wait, wait, wait)
        countdown != null -> pluralStringResource(R.plurals.tale_countdown, countdown, countdown)
        else -> pluralStringResource(R.plurals.tale_row_written, open.count, open.count)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(Fam.Surface)
            .border(1.5.dp, Fam.Filet, PublishTileShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Image(painterResource(R.drawable.ic_histoire_sans_fin), contentDescription = null, modifier = Modifier.size(32.dp))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
            Text(detail, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold)
        }
        Text("›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
    }
}


/** What the row of Publier shows, live; null while unknown or without stories (no repository). */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun rememberTaleRow(tales: TaleRepository?, meId: String): TaleRowState? {
    val flow = remember(tales, meId) {
        tales?.observeLatest(1)
            ?.map { list -> list.firstOrNull { !it.revealed } }
            ?.catch { e -> if (e is CancellationException) throw e else emit(null) }
            ?.flatMapLatest { open ->
                if (open == null) {
                    flowOf(TaleRowState(null, null))
                } else {
                    tales.observeMine(open.id, meId)
                        .catch { e -> if (e is CancellationException) throw e else emit(null) }
                        .map { TaleRowState(open, it) }
                }
            }
            ?: flowOf(null)
    }
    return flow.collectAsStateWithLifecycle(initialValue = null).value
}
