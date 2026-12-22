package fr.familia.app.feature.feed.publish

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Poll
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.feature.polls.closingDayLabel
import fr.familia.app.feature.polls.edit.AskShortcut
import fr.familia.app.feature.polls.edit.AskedSection
import fr.familia.app.feature.polls.edit.DatesSection
import fr.familia.app.feature.polls.edit.HelpDetailsField
import fr.familia.app.feature.polls.edit.HelpSections
import fr.familia.app.feature.polls.edit.PollEditUiState
import fr.familia.app.feature.polls.edit.PollForm
import fr.familia.app.feature.polls.edit.PollFormError
import fr.familia.app.feature.polls.edit.errorText
import fr.familia.app.feature.polls.edit.toUtcDate
import fr.familia.app.feature.polls.edit.toUtcMillis
import fr.familia.app.feature.polls.kindLabel
import java.time.LocalDate
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import fr.familia.app.core.ui.isLargeText

/** What the poll drawn in the sheet does: the same callbacks as « Nouveau sondage ». */
class PollSheetActions(
    val onChange: ((PollForm) -> PollForm) -> Unit,
    val onAsked: (Set<String>) -> Unit,
    val onShortcut: (AskShortcut) -> Unit,
    val onAddOption: () -> Unit,
    val onRemoveOption: (Int) -> Unit,
    val onSave: () -> Unit,
)

/**
 * « 📊 Faire un sondage » drawn in the sheet itself (spec v1 du 05/12): the sheet changes on the spot,
 * with « ‹ Revenir au mot simple » to go back to the text, which is never lost. The kind (Choix libre,
 * Trouver une date), the question, the answers or dates, then, scrolling, « Plusieurs réponses
 * possibles », « Qui répond ? » and « Fin des réponses ». « Envoyer le sondage » stays fixed at the
 * bottom. The rules of the polls do not change: a new poll only, for who may ask one. Stateless.
 */
@Composable
fun PollSheetScreen(
    me: Member,
    state: PollEditUiState,
    actions: PollSheetActions,
    onBackToPost: () -> Unit,
    onClose: () -> Unit,
    planned: Map<LocalDate, List<Event>> = emptyMap(),
    today: LocalDate = familyToday(),
    modifier: Modifier = Modifier,
) {
    val editing = state as? PollEditUiState.Editing
    Column(modifier.fillMaxWidth().imePadding()) {
        PublishHeader(
            me = me,
            subtitle = stringResource(R.string.publish_poll_subtitle),
            heading = stringResource(R.string.poll_new_title),
            closeLabel = stringResource(R.string.gazette_post_close),
            onClose = { if (editing?.isSaving != true) onClose() },
        )
        Box(Modifier.weight(1f, fill = false)) {
            when (state) {
                PollEditUiState.Loading, PollEditUiState.Done, PollEditUiState.Deleted ->
                    SkeletonList(Modifier.fillMaxWidth().padding(16.dp), count = 3)
                PollEditUiState.Unavailable -> Column {
                    BackToPost(onBackToPost)
                    EmptyState(
                        icon = Icons.Outlined.Poll,
                        title = stringResource(R.string.poll_unavailable_title),
                        body = stringResource(R.string.poll_unavailable_body),
                    )
                }
                is PollEditUiState.Editing -> PollSheetForm(state, today, planned, actions, onBackToPost)
            }
        }
        editing?.let {
            // The same button as « Publier », fixed while the sheet scrolls (a light cream fade above it).
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Fam.Cream.copy(alpha = 0f), Fam.Cream), endY = 40f)),
            ) {
                PublishButton(
                    stringResource(if (it.form.kind == Poll.Kind.Help) R.string.poll_help_send else R.string.poll_send),
                    on = it.form.question.isNotBlank(),
                    busy = it.isSaving,
                    onClick = actions.onSave,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp),
                )
            }
        }
    }
}

/** « ‹ Revenir au mot simple »: back to the text, as it was left. */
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

@Composable
private fun PollSheetForm(
    state: PollEditUiState.Editing,
    today: LocalDate,
    planned: Map<LocalDate, List<Event>>,
    actions: PollSheetActions,
    onBackToPost: () -> Unit,
) {
    val form = state.form
    val errors = state.errors
    val onChange = actions.onChange
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        BackToPost(onBackToPost)
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Choix libre and Trouver une date, side by side; a child with the app only asks a coup de main.
            val pair = listOf(Poll.Kind.Choice, Poll.Kind.Date).filter { it in state.kinds }
            if (pair.isNotEmpty()) {
                if (isLargeText()) {
                    // Side by side, « Trouver une date » would break in the middle of its words (AUDIT-25, GAZ-31).
                    pair.forEach { kind ->
                        KindTile(kind, form.kind == kind, Modifier.fillMaxWidth()) { onChange { it.copy(kind = kind) } }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        pair.forEach { kind ->
                            KindTile(kind, form.kind == kind, Modifier.weight(1f).fillMaxHeight()) { onChange { it.copy(kind = kind) } }
                        }
                    }
                }
            }
            if (Poll.Kind.Help in state.kinds && state.kinds.size > 1) {
                KindTile(Poll.Kind.Help, form.kind == Poll.Kind.Help, Modifier.fillMaxWidth()) { onChange { it.copy(kind = Poll.Kind.Help) } }
            }

            QuestionField(form, errors, onChange)
            if (form.kind == Poll.Kind.Help) HelpDetailsField(form, errors, onChange)

            when (form.kind) {
                Poll.Kind.Help -> HelpSections(form, errors, today, planned, Modifier, onChange)
                Poll.Kind.Date -> {
                    PublishSectionTitle(stringResource(R.string.poll_dates), end = stringResource(R.string.poll_options_count, form.dates.size, Poll.MAX_DATES))
                    DatesSection(form, errors, today, planned, null, onChange, actions.onRemoveOption)
                    if (form.canAddOption) AddRow(stringResource(R.string.poll_add_date), actions.onAddOption)
                }
                Poll.Kind.Choice -> {
                    PublishSectionTitle(stringResource(R.string.poll_choices), end = stringResource(R.string.poll_options_count, form.choices.size, Poll.MAX_CHOICES))
                    form.choices.forEachIndexed { index, text -> ChoiceLine(index, text, form.canRemoveOption, onChange, actions.onRemoveOption) }
                    errorText(errors, PollFormError.TooFewOptions, PollFormError.OptionTooLong)?.invoke()
                    if (form.canAddOption) AddRow(stringResource(R.string.poll_add_choice), actions.onAddOption)
                    MultipleRow(form.multiple) { value -> onChange { it.copy(multiple = value) } }
                }
            }

            PublishSectionTitle(stringResource(R.string.poll_asked))
            AskedSection(state, actions.onAsked, actions.onShortcut)

            // A « coup de main » on a day ends with that day; « Peu importe » keeps its end date.
            if (form.kind != Poll.Kind.Help || form.help.anyDay) {
                PublishSectionTitle(stringResource(R.string.poll_closes))
                ClosesPills(form, errors, today, onChange)
            }

            if (state.saveFailed) {
                Text(
                    stringResource(R.string.poll_save_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/** « 🗳️ Choix libre / un lieu, un menu… » or « 🗓️ Trouver une date / oui, peut-être, non »: 64 high, terracotta when chosen. */
@Composable
private fun KindTile(kind: Poll.Kind, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(PublishTileShape)
            .background(if (selected) Fam.AccentPale else Color.White)
            .border(if (selected) 2.dp else 1.5.dp, if (selected) Fam.BandTerracotta else Fam.Filet, PublishTileShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        fr.familia.app.core.ui.PictoText(
            when (kind) {
                Poll.Kind.Choice -> "🗳️ "
                Poll.Kind.Date -> "${fr.familia.app.core.ui.Picto.Calendar.emoji} "
                Poll.Kind.Help -> "🤝 "
            } + kindLabel(kind),
            color = Fam.Ink,
            fontSize = FamSize.Text,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(
                when (kind) {
                    Poll.Kind.Choice -> R.string.poll_kind_choice_hint
                    Poll.Kind.Date -> R.string.poll_kind_date_hint
                    Poll.Kind.Help -> R.string.poll_kind_help_hint
                },
            ),
            color = Fam.InkSoft,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** « LA QUESTION » in a white frame, the question in serif 19, 120 characters at most. */
@Composable
private fun QuestionField(form: PollForm, errors: Set<PollFormError>, onChange: ((PollForm) -> PollForm) -> Unit) {
    val wrong = PollFormError.QuestionMissing in errors || PollFormError.QuestionTooLong in errors
    val label = stringResource(R.string.poll_tile_question)
    val focus = remember { FocusRequester() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PublishTileShape)
            .background(Color.White)
            .border(1.5.dp, if (wrong) MaterialTheme.colorScheme.error else Fam.Filet, PublishTileShape)
            // The whole tile opens the field, not only its first line (GAZ-31).
            .clickable(onClickLabel = label) { focus.requestFocus() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label.uppercase(java.util.Locale.FRANCE), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        val style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 25.sp, color = Fam.Ink, fontWeight = FontWeight.Bold)
        BasicTextField(
            value = form.question,
            onValueChange = { value -> if (value.length <= Poll.MAX_QUESTION) onChange { it.copy(question = value) } },
            textStyle = style,
            cursorBrush = SolidColor(Fam.BandTerracotta),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp).focusRequester(focus).semantics { contentDescription = label },
            decorationBox = { inner ->
                Box {
                    if (form.question.isEmpty()) {
                        Text(
                            stringResource(if (form.kind == Poll.Kind.Date) R.string.poll_question_hint_date else if (form.kind == Poll.Kind.Help) R.string.poll_help_question_hint else R.string.poll_question_hint_choice),
                            style = style.copy(color = Fam.InkSoft, fontWeight = FontWeight.Normal),
                        )
                    }
                    inner()
                }
            },
        )
    }
    errorText(errors, PollFormError.QuestionMissing, PollFormError.QuestionTooLong)?.invoke()
}

/** One proposed answer: a white line of 56, its number in a pale circle, the text, and ✕ (zone 56). */
@Composable
private fun ChoiceLine(index: Int, text: String, canRemove: Boolean, onChange: ((PollForm) -> PollForm) -> Unit, onRemove: (Int) -> Unit) {
    val label = stringResource(R.string.poll_choice_n, index + 1)
    val wrong = text.trim().length > Poll.MAX_OPTION
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(Color.White)
            .border(1.5.dp, if (wrong) MaterialTheme.colorScheme.error else Fam.Filet, PublishTileShape)
            .padding(start = 14.dp),
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Fam.Sand), contentAlignment = Alignment.Center) {
            Text("${index + 1}", color = Fam.Ink, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        }
        val style = TextStyle(fontSize = FamSize.Body, fontWeight = FontWeight.Bold, color = Fam.Ink).inRunningFont()
        BasicTextField(
            value = text,
            onValueChange = { value -> onChange { f -> f.copy(choices = f.choices.mapIndexed { i, c -> if (i == index) value.onOneLine() else c }) } },
            textStyle = style,
            singleLine = oneLineField(),
            maxLines = oneLineFieldMaxLines(),
            cursorBrush = SolidColor(Fam.BandTerracotta),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = oneLineFieldAction()),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 14.dp).semantics { contentDescription = label },
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text(label, style = style.copy(color = Fam.InkSoft, fontWeight = FontWeight.Normal))
                    inner()
                }
            },
        )
        if (canRemove) {
            IconButton(onClick = { onRemove(index) }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.poll_remove_option, label), tint = Fam.InkSoft)
            }
        }
    }
}

/** « ＋ Ajouter une réponse » or « ＋ Ajouter une date », in dashes. */
@Composable
private fun AddRow(text: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .dashedEdge(Fam.Filet, PublishTileShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
    ) {
        Text("＋ $text", color = Fam.BandTerracotta, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** « Plusieurs réponses possibles » and its switch (50 × 30), in a white line of 56. */
@Composable
private fun MultipleRow(on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(Color.White)
            .border(1.5.dp, Fam.Filet, PublishTileShape)
            .toggleable(value = on, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(stringResource(R.string.poll_multiple), color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = Fam.BandTerracotta, checkedThumbColor = Color.White),
        )
    }
}

/** « FIN DES RÉPONSES » in 4 pills (56 to touch): Sans fin, Dans 3 jours, Dans une semaine, Choisir un jour. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClosesPills(form: PollForm, errors: Set<PollFormError>, today: LocalDate, onChange: ((PollForm) -> PollForm) -> Unit) {
    var picker by rememberSaveable { mutableStateOf(false) }
    val in3 = today.plusDays(3)
    val in7 = today.plusDays(7)
    val other = form.closesOn?.takeIf { it != in3 && it != in7 }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        val pill = Modifier.weight(1f).fillMaxHeight()
        ClosePill(stringResource(R.string.poll_closes_never), form.closesOn == null, pill) { onChange { it.copy(closesOn = null) } }
        ClosePill(stringResource(R.string.poll_closes_3_days), form.closesOn == in3, pill) { onChange { it.copy(closesOn = in3) } }
        ClosePill(stringResource(R.string.poll_closes_week), form.closesOn == in7, pill) { onChange { it.copy(closesOn = in7) } }
        ClosePill(other?.let { closingDayLabel(it) } ?: stringResource(R.string.publish_closes_pick), other != null, pill) { picker = true }
    }
    FormHint(form.closesOn?.let { stringResource(R.string.poll_closes_value, closingDayLabel(it)) } ?: stringResource(R.string.poll_closes_none))
    errorText(errors, PollFormError.ClosesPast)?.invoke()
    if (picker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = (form.closesOn ?: in7).toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { picker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis -> onChange { it.copy(closesOn = millis.toUtcDate()) } }
                    picker = false
                }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_choose)) }
            },
            dismissButton = { TextButton(onClick = { picker = false }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun ClosePill(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) Fam.AccentPale else Color.White)
            .border(if (selected) 2.dp else 1.5.dp, if (selected) Fam.BandTerracotta else Fam.Filet, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Text(text, color = Fam.Ink, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 17.sp)
    }
}
