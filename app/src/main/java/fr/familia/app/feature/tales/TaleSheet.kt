package fr.familia.app.feature.tales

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import fr.familia.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.ui.frenchCount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.taleWait
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.feature.feed.publish.PublishButton
import fr.familia.app.feature.feed.publish.PublishHeader
import fr.familia.app.feature.feed.publish.PublishSectionTitle
import fr.familia.app.feature.feed.publish.PublishTileShape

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
    val ready = state as? TaleSheetUiState.Ready
    val open = ready?.open
    val waiting = ready != null && ready.wait > 0
    Column(modifier.fillMaxWidth().imePadding()) {
        PublishHeader(
            me = me,
            subtitle = stringResource(
                when {
                    open == null -> R.string.tale_sheet_new_subtitle
                    waiting -> R.string.tale_title
                    else -> R.string.tale_sheet_write_subtitle
                },
            ),
            heading = stringResource(R.string.tale_title),
            closeLabel = stringResource(R.string.gazette_post_close),
            onClose = { if (ready?.sending != true) onClose() },
        )
        Box(Modifier.weight(1f, fill = false)) {
            when {
                ready == null -> SkeletonList(Modifier.fillMaxWidth().padding(16.dp), count = 3)
                open == null -> StartForm(ready, actions, onBackToPost)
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
                if (waiting) {
                    PublishButton(stringResource(R.string.tale_close), on = true, busy = false, onClick = onClose, modifier = button)
                } else {
                    PublishButton(
                        stringResource(if (open == null) R.string.tale_start_send else R.string.tale_write_send),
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
            .background(if (selected) Fam.AccentPale else Color.White)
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
            .background(Color.White)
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
                .background(Color.White)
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
 * « Dévoiler l'histoire ? » (l'admin 20/12, maquette tuile-histoire-FIGE-v2 état 5): the common window
 * before every « Dévoiler », in the tile, the menu and for the admin, because it is not undone; the
 * [count] sentences in its words, « Annuler » then « Dévoiler » filled. The reveal of the 7th day or at
 * 30 sentences is the server's and asks nothing.
 */
@Composable
fun TaleRevealDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.tale_reveal_title),
        body = pluralStringResource(R.plurals.tale_reveal_body, count, count),
        confirm = stringResource(R.string.tale_reveal),
        filled = true,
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
    val wait = open?.let { taleWait(it.count, row.mine) } ?: 0
    val title = when {
        open == null -> stringResource(R.string.tale_row_start)
        wait > 0 -> stringResource(R.string.tale_title)
        else -> stringResource(R.string.tale_row_write)
    }
    val detail = when {
        open == null -> stringResource(R.string.tale_row_start_detail)
        wait > 0 -> pluralStringResource(R.plurals.tale_row_wait, wait, wait)
        else -> pluralStringResource(R.plurals.tale_row_written, open.count, open.count)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(Color.White)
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
