package fr.familia.app.feature.members

import fr.familia.app.core.ui.FamConfirmDialog
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import fr.familia.app.R
import fr.familia.app.core.model.Household
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines

/** Asks for the new name of [household]; "Enregistrer" stays off while the name is empty or unchanged. */
@Composable
internal fun RenameHouseholdDialog(household: Household, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(household.id) { mutableStateOf(household.name) }
    FamConfirmDialog(
        title = stringResource(R.string.household_rename_title),
        confirm = stringResource(R.string.member_save),
        confirmEnabled = name.isNotBlank() && name.trim() != household.name,
        onConfirm = { onConfirm(name) },
        onDismiss = onDismiss,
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
