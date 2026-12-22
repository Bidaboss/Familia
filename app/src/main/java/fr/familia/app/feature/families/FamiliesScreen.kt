package fr.familia.app.feature.families

import fr.familia.app.core.ui.KeptWords
import fr.familia.app.core.ui.WordsBeside
import androidx.compose.ui.text.style.LineBreak
import fr.familia.app.core.ui.FamDialogButton
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.FamConfirmDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.family.FamilyCard
import fr.familia.app.core.theme.MemberColors
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.memberColorName

/**
 * « Familles » (récit 145, carte 169): the admin principal names the family of today, creates
 * another one, and opens the one to look after. Inside a family, its households and members are
 * managed with the usual screens of Administration, exactly as today.
 */
@Composable
fun FamiliesScreen(
    families: List<FamilyCard>,
    openFamilyId: String,
    ownerFirstName: String,
    onBack: () -> Unit,
    onSaveCard: (FamilyCard) -> Unit,
    onCreate: (name: String, colorIndex: Int, householdName: String) -> Unit,
    onOpen: (FamilyCard) -> Unit,
    /** Carte 168: deletes a family, only when empty; never the family of today nor the open one. */
    onDelete: ((FamilyCard) -> Unit)? = null,
    /** Récit 145: puts a member of another family in this one (one account, one card). */
    onAddExisting: ((FamilyCard) -> Unit)? = null,
    message: String? = null,
    onMessageShown: () -> Unit = {},
    /** The list did not load: the common error and « Réessayer » in its place. */
    loadFailed: Boolean = false,
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var openingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val root = families.firstOrNull { it.isRoot }
    GlassPage(title = stringResource(R.string.families_title), onBack = onBack, modifier = modifier) { padding ->
        if (loadFailed) {
            ErrorState(onRetry = onRetry, modifier = Modifier.padding(padding), title = stringResource(R.string.families_error_title))
            return@GlassPage
        }
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 8.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (root == null) {
                    Column(Modifier.fillMaxWidth().creamGlass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.families_name_root_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.families_empty), style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { editingId = ROOT_ID }, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.families_name_root_title))
                        }
                    }
                }
                families.forEach { card ->
                    FamilyRow(
                        card = card,
                        isOpen = card.id == openFamilyId,
                        onOpen = { if (card.id != openFamilyId) openingId = card.id },
                        onRename = { editingId = card.id },
                        onDelete = if (onDelete != null && !card.isRoot && card.id != openFamilyId) ({ deletingId = card.id }) else null,
                    )
                    if (onAddExisting != null && families.size > 1) {
                        // A white button (20/12): the brown text alone was lost on the photo of the theme.
                        fr.familia.app.core.ui.GlassButton(
                            stringResource(R.string.families_add_existing, card.name),
                            onClick = { onAddExisting(card) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (root != null) {
                FamiliaFab(
                    stringResource(R.string.families_new),
                    onClick = { creating = true },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
    if (creating) {
        FamilyDialog(
            title = stringResource(R.string.families_new),
            initial = FamilyCard("", "", (families.size * 3) % MemberColors.size),
            householdName = elidedStringResource(R.string.families_first_household_default, ownerFirstName),
            onConfirm = { name, color, household -> creating = false; onCreate(name, color, household.orEmpty()) },
            onDismiss = { creating = false },
        )
    }
    editingId?.let { id ->
        val card = families.firstOrNull { it.id == id } ?: FamilyCard(ROOT_ID, "", 0)
        FamilyDialog(
            title = stringResource(if (card.isRoot && root == null) R.string.families_name_root_title else R.string.families_edit_title),
            initial = card,
            householdName = null,
            onConfirm = { name, color, _ -> editingId = null; onSaveCard(card.copy(name = name, colorIndex = color)) },
            onDismiss = { editingId = null },
        )
    }
    openingId?.let { id ->
        val card = families.firstOrNull { it.id == id }
        if (card == null) {
            openingId = null
        } else {
            FamConfirmDialog(
                title = stringResource(R.string.families_open_title, card.name),
                body = stringResource(R.string.families_open_body),
                confirm = stringResource(R.string.families_open_action),
                onConfirm = { openingId = null; onOpen(card) },
                onDismiss = { openingId = null },
            )
        }
    }
    deletingId?.let { id ->
        val card = families.firstOrNull { it.id == id }
        if (card == null || onDelete == null) {
            deletingId = null
        } else {
            FamConfirmDialog(
                title = stringResource(R.string.families_delete_title, card.name),
                body = stringResource(R.string.families_delete_body),
                confirm = stringResource(R.string.dialog_delete_family),
                danger = true,
                onConfirm = { deletingId = null; onDelete(card) },
                onDismiss = { deletingId = null },
            )
        }
    }
    if (message != null) {
        AlertDialog(
            onDismissRequest = onMessageShown,
            text = { Text(message) },
            confirmButton = {
                FamDialogButton(stringResource(R.string.action_close), onClick = onMessageShown, strong = true)
            },
        )
    }
}

@Composable
private fun FamilyRow(card: FamilyCard, isOpen: Boolean, onOpen: () -> Unit, onRename: () -> Unit, onDelete: (() -> Unit)? = null) {
    val color = familyColor(card.colorIndex)
    val nameStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, lineBreak = LineBreak.Heading)
    val frame = Modifier
        .fillMaxWidth()
        .heightIn(min = 72.dp)
        .creamGlass()
        .clickable(role = Role.Button, onClick = onOpen)
        .padding(horizontal = 16.dp, vertical = 12.dp)
    // The name never breaks in a word: when its longest word has no room beside « Renommer » and
    // « Supprimer », the two actions go under it, as in large text (AUDIT-25 FAM-31, audit 19/12 AUDIT-1).
    WordsBeside(
        words = listOf(KeptWords(card.name, nameStyle)),
        modifier = frame,
        lead = FAMILY_DOT + FAMILY_DOT_GAP,
        gap = 0.dp,
        stackedIndent = FAMILY_DOT + FAMILY_DOT_GAP - 12.dp,
        start = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(FAMILY_DOT).background(color, CircleShape))
                Spacer(Modifier.width(FAMILY_DOT_GAP))
                Column {
                    Text(card.name, style = nameStyle)
                    if (isOpen) Text(stringResource(R.string.families_open), style = MaterialTheme.typography.bodySmall, color = color)
                }
            }
        },
    ) {
        TextButton(onClick = onRename, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(R.string.families_rename))
        }
        if (onDelete != null) {
            // In the red of deleting (audit design 21/12): told apart from « Modifier » before the confirmation.
            TextButton(
                onClick = onDelete,
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = fr.familia.app.core.theme.Fam.Danger),
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.families_delete_action))
            }
        }
    }
}

private val FAMILY_DOT = 28.dp
private val FAMILY_DOT_GAP = 14.dp

/** The name, the color and, for a new family, the first household of the admin principal. */
@Composable
private fun FamilyDialog(
    title: String,
    initial: FamilyCard,
    householdName: String?,
    onConfirm: (name: String, colorIndex: Int, householdName: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var color by rememberSaveable { mutableStateOf(initial.colorIndex) }
    var household by rememberSaveable { mutableStateOf(householdName.orEmpty()) }
    FamConfirmDialog(
        title = title,
        confirm = stringResource(if (householdName != null) R.string.action_create else R.string.member_save),
        confirmEnabled = name.isNotBlank() && (householdName == null || household.isNotBlank()),
        onConfirm = { onConfirm(name.trim(), color, household.trim().takeIf { householdName != null }) },
        onDismiss = onDismiss,
        // FAM-101: a touch beside the window or Retour no longer drops the name and the first household.
        dirty = name != initial.name || color != initial.colorIndex || household != householdName.orEmpty(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.onOneLine().take(NAME_MAX) },
                    label = { Text(stringResource(R.string.families_name)) },
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                )
                if (householdName != null) {
                    OutlinedTextField(
                        value = household,
                        onValueChange = { household = it.onOneLine().take(NAME_MAX) },
                        label = { Text(stringResource(R.string.families_first_household)) },
                        singleLine = oneLineField(),
                        maxLines = oneLineFieldMaxLines(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                    )
                }
                Text(stringResource(R.string.families_color), style = MaterialTheme.typography.labelLarge)
                fr.familia.app.core.ui.BalancedRows(MemberColors.size, 56.dp) { index ->
                    val chosen = index == color
                    val name = memberColorName(index)
                    // 56 dp to touch, a round of 48 dp drawn inside (rule of the project).
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.RadioButton) { color = index }
                            .semantics {
                                selected = chosen
                                contentDescription = name
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .background(MemberColors[index], CircleShape)
                                .border(if (chosen) 3.dp else 0.dp, if (chosen) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape),
                        )
                    }
                }
            }
        },
    )
}

/** The color of a family: one of the 13 member colors. */
fun familyColor(colorIndex: Int): Color = MemberColors[colorIndex.mod(MemberColors.size)]

private const val ROOT_ID = fr.familia.app.core.family.FamilyRoot.ROOT_FAMILY
private const val NAME_MAX = 40
