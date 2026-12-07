package fr.familia.app.feature.families

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile

/** A person who can join a family: an adult with an address, from [familyId] ([familyName]). */
data class ExistingCandidate(val familyId: String, val familyName: String, val member: Member)

/**
 * The adults with an address of the other families, not yet in the target (whose members have
 * [targetEmails]), by family then first name; one card per person (a member of two families once).
 */
fun existingCandidates(others: List<ExistingCandidate>, targetEmails: Set<String>): List<ExistingCandidate> =
    others
        .filter { it.member.profile == MemberProfile.Adult && it.member.email != null && it.member.email !in targetEmails }
        .distinctBy { it.member.email }
        .sortedWith(compareBy<ExistingCandidate> { it.familyName }.thenBy { it.member.firstName })

/** « Ajouter un membre existant »: who, then in which household of [familyName]. */
@Composable
fun AddExistingMemberDialog(
    familyName: String,
    candidates: List<ExistingCandidate>,
    households: List<Household>,
    onConfirm: (ExistingCandidate, householdId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var household by rememberSaveable { mutableStateOf(households.singleOrNull()?.id) }
    val person = candidates.firstOrNull { it.member.id == chosen }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.families_add_existing, familyName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (candidates.isEmpty()) {
                    Text(stringResource(R.string.families_add_existing_none), style = MaterialTheme.typography.bodyLarge)
                }
                candidates.forEach { c ->
                    Choice(selected = c.member.id == chosen, label = "${c.member.firstName} · ${c.familyName}") { chosen = c.member.id }
                }
                if (candidates.isNotEmpty()) {
                    Text(stringResource(R.string.families_add_existing_household), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                    households.forEach { h -> Choice(selected = h.id == household, label = h.name) { household = h.id } }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { val h = household; if (person != null && h != null) onConfirm(person, h) },
                enabled = person != null && household != null,
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.families_add_existing_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun Choice(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
