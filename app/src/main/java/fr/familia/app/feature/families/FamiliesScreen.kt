package fr.familia.app.feature.families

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
            ErrorState(onRetry = onRetry, modifier = Modifier.padding(padding))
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
                        TextButton(onClick = { onAddExisting(card) }, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.families_add_existing, card.name))
                        }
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
            householdName = stringResource(R.string.families_first_household_default, ownerFirstName),
            onConfirm = { name, color, household -> creating = false; onCreate(name, color, household.orEmpty()) },
            onDismiss = { creating = false },
        )
    }
    editingId?.let { id ->
        val card = families.firstOrNull { it.id == id } ?: FamilyCard(ROOT_ID, "", 0)
        FamilyDialog(
            title = stringResource(if (card.isRoot && root == null) R.string.families_name_root_title else R.string.families_rename),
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
            AlertDialog(
                onDismissRequest = { openingId = null },
                title = { Text(stringResource(R.string.families_open_title, card.name)) },
                text = { Text(stringResource(R.string.families_open_body)) },
                confirmButton = {
                    TextButton(onClick = { openingId = null; onOpen(card) }, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.families_open_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { openingId = null }, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
    }
    deletingId?.let { id ->
        val card = families.firstOrNull { it.id == id }
        if (card == null || onDelete == null) {
            deletingId = null
        } else {
            AlertDialog(
                onDismissRequest = { deletingId = null },
                title = { Text(stringResource(R.string.families_delete_title, card.name)) },
                text = { Text(stringResource(R.string.families_delete_body)) },
                confirmButton = {
                    TextButton(onClick = { deletingId = null; onDelete(card) }, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.families_delete_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingId = null }, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
    }
    if (message != null) {
        AlertDialog(
            onDismissRequest = onMessageShown,
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = onMessageShown, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
}

@Composable
private fun FamilyRow(card: FamilyCard, isOpen: Boolean, onOpen: () -> Unit, onRename: () -> Unit, onDelete: (() -> Unit)? = null) {
    val color = familyColor(card.colorIndex)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .creamGlass()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).background(color, CircleShape))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(card.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (isOpen) Text(stringResource(R.string.families_open), style = MaterialTheme.typography.bodySmall, color = color)
        }
        TextButton(onClick = onRename, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(R.string.families_rename))
        }
        if (onDelete != null) {
            TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.families_delete_action))
            }
        }
    }
}

/** The name, the color and, for a new family, the first household of the admin principal. */
@OptIn(ExperimentalLayoutApi::class)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(NAME_MAX) },
                    label = { Text(stringResource(R.string.families_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                if (householdName != null) {
                    OutlinedTextField(
                        value = household,
                        onValueChange = { household = it.take(NAME_MAX) },
                        label = { Text(stringResource(R.string.families_first_household)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                }
                Text(stringResource(R.string.families_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemberColors.indices.forEach { index ->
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), color, household.trim().takeIf { householdName != null }) },
                enabled = name.isNotBlank() && (householdName == null || household.isNotBlank()),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(if (householdName != null) R.string.action_create else R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** The color of a family: one of the 13 member colors. */
fun familyColor(colorIndex: Int): Color = MemberColors[colorIndex.mod(MemberColors.size)]

private const val ROOT_ID = fr.familia.app.core.family.FamilyRoot.ROOT_FAMILY
private const val NAME_MAX = 40
