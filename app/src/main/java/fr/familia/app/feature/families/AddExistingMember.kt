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
import androidx.compose.material3.Checkbox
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

/** A person who can join a family, adult or child, from [familyId] ([familyName]). */
data class ExistingCandidate(val familyId: String, val familyName: String, val member: Member)

/**
 * The members of the other families not yet in the target (whose members have [targetIds] and
 * [targetEmails]), by family then first name; one card per person (a member of two families once,
 * same id everywhere). Children too (récit 145 quinquies: shared custody), with their parents chosen
 * in the target family.
 */
fun existingCandidates(others: List<ExistingCandidate>, targetIds: Set<String>, targetEmails: Set<String>): List<ExistingCandidate> =
    others
        .filter { it.member.id !in targetIds && (it.member.email == null || it.member.email !in targetEmails) }
        .distinctBy { it.member.id }
        .sortedWith(compareBy<ExistingCandidate> { it.familyName }.thenBy { it.member.firstName })

/** The parents a child starts with in the target: those of its card already there, at most 4. */
fun parentsAlreadyThere(child: Member, targetAdults: List<Member>): List<String> =
    child.parentIds.filter { id -> targetAdults.any { it.id == id } }.take(MAX_PARENTS)

const val MAX_PARENTS = 4

/** « Ajouter un membre existant »: who, then in which household of [familyName]. */
@Composable
fun AddExistingMemberDialog(
    familyName: String,
    candidates: List<ExistingCandidate>,
    households: List<Household>,
    adults: List<Member>,
    onConfirm: (ExistingCandidate, householdId: String, parentIds: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var household by rememberSaveable { mutableStateOf(households.singleOrNull()?.id) }
    var parents by rememberSaveable(chosen) {
        mutableStateOf(candidates.firstOrNull { it.member.id == chosen }?.let { parentsAlreadyThere(it.member, adults) } ?: emptyList())
    }
    val person = candidates.firstOrNull { it.member.id == chosen }
    val isChild = person != null && person.member.profile != MemberProfile.Adult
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
                if (isChild) {
                    // A child needs at least one parent in the family it joins (rules: hasValidParents).
                    Text(stringResource(R.string.families_add_existing_parents), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                    adults.forEach { a ->
                        Tick(checked = a.id in parents, label = a.firstName) {
                            parents = if (a.id in parents) parents - a.id else (parents + a.id).take(MAX_PARENTS)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { val h = household; if (person != null && h != null) onConfirm(person, h, if (isChild) parents else emptyList()) },
                enabled = person != null && household != null && (!isChild || parents.isNotEmpty()),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.families_add_existing_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun Tick(checked: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Checkbox, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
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
