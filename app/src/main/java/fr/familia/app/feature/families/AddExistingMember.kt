package fr.familia.app.feature.families

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamInfoDialog
import fr.familia.app.core.ui.form.ChoiceTile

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
    // Shown under what is missing once « Ajouter » was touched, instead of a button greyed without a word (FAM-105).
    var tried by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.families_add_existing, familyName)
    if (candidates.isEmpty()) {
        FamInfoDialog(title, stringResource(R.string.families_add_existing_none), onDismiss)
        return
    }
    val person = candidates.firstOrNull { it.member.id == chosen }
    val isChild = person != null && person.member.profile != MemberProfile.Adult
    FamConfirmDialog(
        title = title,
        confirm = stringResource(R.string.families_add_existing_action),
        onConfirm = {
            val h = household
            if (person != null && h != null && (!isChild || parents.isNotEmpty())) {
                onConfirm(person, h, if (isChild) parents else emptyList())
            } else {
                tried = true
            }
        },
        onDismiss = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    candidates.forEach { c ->
                        ChoiceTile(c.member.firstName, c.member.id == chosen, { chosen = c.member.id }, Modifier.fillMaxWidth(), subtitle = c.familyName)
                    }
                }
                if (tried && person == null) Missing(R.string.families_add_existing_no_one)
                Text(stringResource(R.string.families_add_existing_household), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    households.forEach { h -> ChoiceTile(h.name, h.id == household, { household = h.id }, Modifier.fillMaxWidth()) }
                }
                if (tried && household == null) Missing(R.string.families_add_existing_no_household)
                if (isChild) {
                    // A child needs at least one parent in the family it joins (rules: hasValidParents).
                    Text(stringResource(R.string.families_add_existing_parents), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                    adults.forEach { a ->
                        Tick(checked = a.id in parents, label = a.firstName) {
                            parents = if (a.id in parents) parents - a.id else (parents + a.id).take(MAX_PARENTS)
                        }
                    }
                    if (tried && parents.isEmpty()) Missing(R.string.families_add_existing_no_parent)
                }
            }
        },
    )
}

/** What is still to choose, in red and said by TalkBack when it appears. */
@Composable
private fun Missing(@StringRes text: Int) {
    Text(
        stringResource(text),
        color = Fam.Danger,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Tick(checked: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Checkbox) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
