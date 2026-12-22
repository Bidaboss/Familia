package fr.familia.app.feature.trips.packing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.PackingLine
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.feature.trips.TripPageCard
import fr.familia.app.feature.trips.TripPageCheck
import fr.familia.app.feature.trips.TripPageLink
import fr.familia.app.feature.trips.detail.TripPathColors

/** The ViewModel of the bags I see in [tripId]: mine, and those of my children who come (récit 62). */
@Composable
fun rememberPackingViewModel(container: AppContainer?, currentMember: Member, tripId: String): PackingViewModel {
    val context = LocalContext.current
    return viewModel(
        key = "packing-$tripId-${currentMember.id}",
        factory = viewModelFactory {
            initializer {
                PackingViewModel(
                    container?.packingRepository,
                    container?.tripRepository,
                    container?.memberRepository,
                    currentMember.id,
                    tripId,
                    context.resources.getStringArray(R.array.packing_default).toList(),
                )
            }
        },
    )
}

fun PackingViewModel.actions() = PackingActions(
    onToggle = this::toggle,
    onAdd = this::add,
    onRemove = this::remove,
    onKeepAsMyList = this::keepAsMyList,
    onDismissFailure = this::dismissFailure,
)

class PackingActions(
    val onToggle: (ownerId: String, index: Int, done: Boolean) -> Unit = { _, _, _ -> },
    val onAdd: (ownerId: String, label: String) -> Unit = { _, _ -> },
    val onRemove: (ownerId: String, index: Int) -> Unit = { _, _ -> },
    val onKeepAsMyList: () -> Unit = {},
    val onDismissFailure: () -> Unit = {},
)

/** Stateless: one white card per bag, on the light blue page of « Valise » (fiche F3). */
@Composable
fun PackingBags(state: PackingUiState, actions: PackingActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.sendFailed) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.packing_failed),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    color = Fam.Danger,
                    modifier = Modifier.weight(1f),
                )
                FamTextButton(stringResource(R.string.action_close), onClick = actions.onDismissFailure)
            }
        }
        state.bags.forEach { bag -> BagCard(bag, actions) }
    }
}

@Composable
internal fun BagCard(bag: BagUiState, actions: PackingActions) {
    val ownerId = bag.owner.memberId
    var adding by rememberSaveable(ownerId) { mutableStateOf(false) }
    var removing by rememberSaveable(ownerId) { mutableStateOf<Int?>(null) }
    var kept by rememberSaveable(ownerId) { mutableStateOf(false) }
    val variant = TripPathColors.Ink.copy(alpha = 0.7f)
    // Fiche F3: the title in Fredoka over the white card of the lines, on the light blue page.
    Text(
        if (bag.owner.isMe) stringResource(R.string.packing_my_bag) else elidedStringResource(R.string.packing_bag_of, bag.owner.firstName),
        fontFamily = titleFontFamily,
        fontSize = FamSize.Lead,
        fontWeight = FontWeight.Bold,
        color = TripPathColors.Ink,
        modifier = Modifier.semantics { heading() },
    )
    TripPageCard {
        // Vague 2 A: what is left, with a bar of what is already in the bag.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (bag.left == 0) stringResource(R.string.packing_all_done) else stringResource(R.string.packing_left, bag.left),
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = TripPathColors.Ink,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (bag.lines.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { packedShare(bag.lines.size, bag.left) },
                    color = TripPathColors.Ink,
                    trackColor = ProgressTrack,
                    modifier = Modifier.weight(1f).height(6.dp).clearAndSetSemantics { },
                )
            }
        }
        bag.lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = LineSeparator)
            LineRow(line, onToggle = { actions.onToggle(ownerId, index, it) }, onRemove = { removing = index })
        }
        TripPageLink(stringResource(R.string.packing_add), onClick = { adding = true })
        if (bag.owner.isMe) {
            if (kept) {
                Text(stringResource(R.string.packing_kept), fontSize = FamSize.Note, color = variant)
            } else {
                FamTextButton(stringResource(R.string.packing_keep), onClick = { actions.onKeepAsMyList(); kept = true })
            }
        }
    }
    if (adding) {
        AddDialog(onAdd = { actions.onAdd(ownerId, it) }, onDismiss = { adding = false })
    }
    removing?.let { index ->
        val line = bag.lines.getOrNull(index)
        if (line == null) {
            // Removed meanwhile (by the child, or the other parent): nothing left to ask.
            LaunchedEffect(index) { removing = null }
        } else {
            FamConfirmDialog(
                title = stringResource(R.string.packing_remove_title, line.label),
                confirm = stringResource(R.string.dialog_remove_from_case),
                danger = true,
                onConfirm = { actions.onRemove(ownerId, index); removing = null },
                onDismiss = { removing = null },
            )
        }
    }
}

@Composable
private fun LineRow(line: PackingLine, onToggle: (Boolean) -> Unit, onRemove: () -> Unit) {
    // A thing ticked vibrates (audit design); unticked, it does not.
    val tick = rememberTick()
    val variant = TripPathColors.Ink.copy(alpha = 0.7f)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp).toggleable(value = line.done, role = Role.Checkbox, onValueChange = { done -> if (done) tick(); onToggle(done) }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TripPageCheck(line.done)
            Spacer(Modifier.width(12.dp))
            Text(
                line.label,
                fontSize = FamSize.Body,
                fontWeight = FontWeight.Bold,
                color = if (line.done) variant else TripPathColors.Ink,
                textDecoration = if (line.done) TextDecoration.LineThrough else null,
            )
        }
        val removeLabel = stringResource(R.string.packing_remove_action, line.label)
        // AUDIT-21: a small grey cross instead of « Retirer » on every line; still 56 dp to touch.
        androidx.compose.material3.IconButton(onClick = onRemove, modifier = Modifier.size(56.dp)) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Filled.Close,
                contentDescription = removeLabel,
                tint = fr.familia.app.core.theme.Fam.InkSoft,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AddDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var label by rememberSaveable { mutableStateOf("") }
    // The window stays for the next thing (VOB-20): it says what was added, and leaves with « Terminé ».
    var added by rememberSaveable { mutableStateOf<String?>(null) }
    fun add() {
        val typed = label.trim()
        if (typed.isEmpty()) return
        onAdd(typed)
        added = typed
        label = ""
    }
    FamConfirmDialog(
        title = stringResource(R.string.packing_add),
        confirm = stringResource(R.string.packing_add_confirm),
        confirmEnabled = label.isNotBlank(),
        onConfirm = ::add,
        onDismiss = onDismiss,
        dismiss = stringResource(if (added == null) R.string.action_cancel else R.string.packing_add_done),
        content = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.onOneLine().take(PackingLine.MAX_LABEL) },
                label = { Text(stringResource(R.string.packing_add_label)) },
                singleLine = oneLineField(),
                maxLines = oneLineFieldMaxLines(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                supportingText = added?.let { thing ->
                    { Text(stringResource(R.string.packing_added, thing), fontSize = FamSize.Note, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

/** The part of the bag already packed, between 0 and 1 (vague 2 A). */
internal fun packedShare(total: Int, left: Int): Float =
    if (total <= 0) 0f else ((total - left).coerceIn(0, total).toFloat() / total)

private val ProgressTrack = Fam.Line
private val LineSeparator = Fam.Line
