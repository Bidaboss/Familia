package fr.familia.app.feature.members.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.HouseholdMemberPicker
import fr.familia.app.core.ui.form.ChoiceTile
import fr.familia.app.core.ui.form.ChoiceTiles
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.pickGroups
import fr.familia.app.feature.members.MembersViewModel
import fr.familia.app.feature.members.edit.FormError
import fr.familia.app.feature.members.edit.errorText
import fr.familia.app.feature.members.edit.labelRes

/*
 * What only the admin principal changes, in « Modifier » (règle 4, F9): Profil, Foyer et parents,
 * and « Retirer de Familia » at the bottom (F11). Nobody else ever sees these tiles.
 */

/** « Profil »: adult, child with the app, child without; the Google address of who signs in. */
@Composable
internal fun ProfileEdit(edit: FicheEdit, onDraft: (FicheDraft) -> Unit) {
    val draft = edit.draft
    val form = draft.form ?: return
    val errors = edit.admin?.errors.orEmpty()
    FicheSection(stringResource(R.string.profile_edit_profile)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceTiles(MemberProfile.entries, columns = 3) { profile, tileModifier ->
                ChoiceTile(
                    title = stringResource(profile.labelRes()),
                    selected = form.profile == profile,
                    onClick = { onDraft(draft.copy(form = form.copy(profile = profile))) },
                    modifier = tileModifier,
                )
            }
            if (form.needsEmail) {
                val help: @Composable () -> Unit = { Text(stringResource(R.string.member_email_help_optional)) }
                OutlinedTextField(
                    value = form.email,
                    onValueChange = { onDraft(draft.copy(form = form.copy(email = it.onOneLine()))) },
                    label = { Text(stringResource(R.string.member_email)) },
                    isError = FormError.EmailInvalid in errors || FormError.EmailTaken in errors,
                    supportingText = errorText(errors, FormError.EmailInvalid, FormError.EmailTaken) ?: help,
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = oneLineFieldAction()),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** « Foyer », and « Foyer et parents » for a child: the household to choose, « Nouveau foyer », the responsible adults. */
@Composable
internal fun HouseholdEdit(edit: FicheEdit, onDraft: (FicheDraft) -> Unit, onAddHousehold: (String) -> Unit) {
    val draft = edit.draft
    val form = draft.form ?: return
    val admin = edit.admin ?: return
    val errors = admin.errors
    var adding by rememberSaveable { mutableStateOf(false) }
    FicheSection(stringResource(if (form.needsParents) R.string.profile_edit_household_parents else R.string.profile_v2_household)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceTiles(admin.households, columns = 2) { household, tileModifier ->
                ChoiceTile(
                    title = household.name,
                    selected = household.id == form.householdId,
                    onClick = { onDraft(draft.copy(form = form.copy(householdId = household.id))) },
                    modifier = tileModifier,
                )
            }
            FamButton(
                "+ " + stringResource(R.string.member_household_new),
                onClick = { adding = true },
                modifier = Modifier.fillMaxWidth(),
                kind = FamButtonKind.Secondary,
            )
            errorText(errors, FormError.HouseholdMissing)?.invoke()
            if (form.needsParents) {
                Text(stringResource(R.string.member_parents), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.member_parents_help), style = MaterialTheme.typography.bodyMedium, color = ficheInkSoft())
                HouseholdMemberPicker(
                    groups = pickGroups(admin.adults, admin.households, form.householdId),
                    selected = form.parentIds,
                    onChange = { ids -> onDraft(draft.copy(form = form.copy(parentIds = ids))) },
                )
                errorText(errors, FormError.SoleParentOfChild, FormError.ParentsMissing, FormError.TooManyParents)?.invoke()
            }
        }
    }
    if (adding) {
        var name by rememberSaveable { mutableStateOf("") }
        FamConfirmDialog(
            title = stringResource(R.string.member_household_new),
            confirm = stringResource(R.string.action_create),
            confirmEnabled = name.isNotBlank(),
            onConfirm = { onAddHousehold(name); adding = false },
            onDismiss = { adding = false },
            content = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.onOneLine().take(MembersViewModel.MAX_HOUSEHOLD_NAME) },
                    label = { Text(stringResource(R.string.member_household_name)) },
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                )
            },
        )
    }
}

/**
 * « Retirer de Familia » (F11) at the bottom of « Modifier »: never the admin principal themselves,
 * and blocked, with why, while the member is a child's only responsible adult. What they shared
 * (recettes, photos, commentaires) goes with them.
 */
@Composable
internal fun RemovePart(firstName: String, edit: FicheEdit, onRemove: () -> Unit) {
    val admin = edit.admin ?: return
    if (admin.isSelf) {
        FicheSection(stringResource(R.string.profile_edit_remove_section)) {
            FicheRow("👑", stringResource(R.string.profile_edit_remove_self))
        }
        return
    }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val blocked = admin.soleParentOf.isNotEmpty()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FormDeleteButton(stringResource(R.string.profile_edit_remove_button, firstName), onClick = { confirm = true }, enabled = !blocked && !edit.saving)
        if (blocked) {
            Text(
                stringResource(R.string.member_remove_blocked, admin.soleParentOf.joinToString(", ")),
                style = onPhotoStyle(MaterialTheme.typography.bodyLarge),
            )
        }
    }
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.profile_edit_remove_title, firstName),
            body = stringResource(R.string.profile_edit_remove_body),
            confirm = stringResource(R.string.dialog_remove_member),
            danger = true,
            onConfirm = { confirm = false; onRemove() },
            onDismiss = { confirm = false },
        )
    }
}
