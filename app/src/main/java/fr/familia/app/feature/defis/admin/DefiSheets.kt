package fr.familia.app.feature.defis.admin

import androidx.compose.foundation.text.KeyboardOptions
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.rememberGuardedSheet
import fr.familia.app.core.ui.rememberLeaveGuard
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiParticipation
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip

/** The emojis offered first; any other can be typed. */
internal val DEFI_EMOJIS = listOf("🎄", "🌟", "🍲", "🌱", "🎲", "🎵", "🥾", "🏖️", "🎒", "🍂", "📜", "🏆", "📸", "🐾")

internal val DefiColor.nameRes: Int
    get() = when (this) {
        DefiColor.Forest -> R.string.defis_color_forest
        DefiColor.Plum -> R.string.defis_color_plum
        DefiColor.Ocean -> R.string.defis_color_ocean
        DefiColor.Berry -> R.string.defis_color_berry
        DefiColor.Night -> R.string.defis_color_night
        DefiColor.Rust -> R.string.defis_color_rust
        DefiColor.Teal -> R.string.defis_color_teal
        DefiColor.Cocoa -> R.string.defis_color_cocoa
    }

/** The menu ⋯ of a défi (écran 5): Modifier, Monter, Descendre, Supprimer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DefiMenuSheet(
    item: DefiItem,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                "${item.draft.emoji} ${item.draft.title}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            )
            MenuRow("✏️", stringResource(R.string.defis_menu_edit), onClick = onEdit)
            if (canMoveUp) MenuRow("⬆️", stringResource(R.string.defis_menu_up)) { onMove(-1) }
            if (canMoveDown) MenuRow("⬇️", stringResource(R.string.defis_menu_down)) { onMove(1) }
            MenuRow("🗑️", stringResource(R.string.defis_menu_delete), color = MaterialTheme.colorScheme.error, onClick = onDelete)
        }
    }
}

@Composable
private fun MenuRow(icon: String, label: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(icon, fontSize = FamSize.Figure)
        Text(label, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/** Créer / modifier (écran 6): emoji, titre, phrase, bouton, couleur, comment participer. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DefiEditSheet(initial: DefiDraft?, onSave: (DefiDraft) -> Unit, onDismiss: () -> Unit) {
    var emoji by rememberSaveable { mutableStateOf(initial?.emoji ?: DefiDraft().emoji) }
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var sentence by rememberSaveable { mutableStateOf(initial?.sentence.orEmpty()) }
    var button by rememberSaveable { mutableStateOf(initial?.button.orEmpty()) }
    var color by rememberSaveable { mutableStateOf(initial?.color ?: DefiColor.Forest) }
    var participation by rememberSaveable { mutableStateOf(initial?.participation ?: DefiParticipation.PhotoOrWord) }
    val draft = DefiDraft(emoji, title, sentence, button, color, participation)
    // CAD-26 (AUDIT-35): a swipe, a touch beside or Retour no longer drops a challenge being written.
    val guard = rememberLeaveGuard(dirty = draft != (initial ?: DefiDraft()), onLeave = onDismiss, handleBack = false)
    val sheet = rememberGuardedSheet(guard)
    ModalBottomSheet(onDismissRequest = sheet.onDismissRequest, sheetState = sheet.state) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (initial == null) R.string.defis_edit_new_title else R.string.defis_edit_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Label(stringResource(R.string.defis_edit_emoji))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DEFI_EMOJIS.forEach { e ->
                    val chosen = e == emoji
                    Box(
                        Modifier
                            .size(56.dp)
                            .border(
                                BorderStroke(if (chosen) 3.dp else 1.5.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                RoundedCornerShape(16.dp),
                            )
                            .selectable(selected = chosen, role = Role.RadioButton) { emoji = e },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = FamSize.Hero) }
                }
            }
            OutlinedTextField(
                value = if (emoji in DEFI_EMOJIS) "" else emoji,
                onValueChange = { emoji = it.trim().take(DefiDraft.MAX_EMOJI) },
                label = { Text(stringResource(R.string.defis_edit_emoji_other)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.onOneLine().take(DefiDraft.MAX_TITLE) },
                label = { Text(stringResource(R.string.defis_edit_name)) },
                supportingText = { Text("${title.length} / ${DefiDraft.MAX_TITLE}") },
                keyboardOptions = KeyboardOptions(imeAction = oneLineFieldAction()),
                singleLine = oneLineField(),
                maxLines = oneLineFieldMaxLines(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sentence,
                onValueChange = { sentence = it.take(DefiDraft.MAX_SENTENCE) },
                label = { Text(stringResource(R.string.defis_edit_sentence)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = button,
                onValueChange = { button = it.onOneLine().take(DefiDraft.MAX_BUTTON) },
                label = { Text(stringResource(R.string.defis_edit_button)) },
                placeholder = { Text(stringResource(R.string.defis_edit_button_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = oneLineFieldAction()),
                singleLine = oneLineField(),
                maxLines = oneLineFieldMaxLines(),
                modifier = Modifier.fillMaxWidth(),
            )
            Label(stringResource(R.string.defis_edit_color))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DefiColor.entries.forEach { c ->
                    val chosen = c == color
                    val name = stringResource(c.nameRes)
                    Box(
                        Modifier
                            .size(56.dp)
                            .border(BorderStroke(if (chosen) 3.dp else 0.dp, MaterialTheme.colorScheme.primary), CircleShape)
                            .padding(5.dp)
                            .background(Brush.verticalGradient(listOf(c.top, c.bottom)), CircleShape)
                            .selectable(selected = chosen, role = Role.RadioButton) { color = c }
                            .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center,
                    ) { if (chosen) Text("✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = FamSize.Figure) }
                }
            }
            Label(stringResource(R.string.defis_edit_how))
            ChipGroup {
                FormChip(
                    label = stringResource(R.string.defis_edit_how_photo),
                    selected = participation == DefiParticipation.PhotoOrWord,
                    onClick = { participation = DefiParticipation.PhotoOrWord },
                )
                FormChip(
                    label = stringResource(R.string.defis_edit_how_news),
                    selected = participation == DefiParticipation.News,
                    onClick = { participation = DefiParticipation.News },
                )
            }
            Text(
                stringResource(R.string.defis_edit_explain),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            FormSubmitButton(
                text = stringResource(R.string.defis_edit_save),
                onClick = { onSave(draft) },
                enabled = draft.canSave,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}

/** Supprimer (écran 7): confirmation in a sheet, the button in red. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DefiDeleteSheet(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("🗑️", fontSize = 32.sp)
            Text(
                stringResource(R.string.defis_delete_title, title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.defis_delete_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onConfirm,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.defis_delete_confirm), fontWeight = FontWeight.Bold) }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.defis_delete_keep))
            }
        }
    }
}
