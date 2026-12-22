package fr.familia.app.feature.families

import androidx.compose.runtime.Composable
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.restartOnFamily
import fr.familia.app.core.model.Member
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** « Familles » in Administration (récit 145), for the admin principal only. */
@Serializable
data object FamiliesDestination

@Composable
fun FamiliesRoute(container: AppContainer?, currentMember: Member, onBack: () -> Unit) {
    val repository = container?.familiesRepository
    // A list that did not load says so, with « Réessayer » (audit design du 11/12), rather than look empty.
    var attempt by remember { mutableIntStateOf(0) }
    var loadFailed by remember { mutableStateOf(false) }
    val cards = remember(repository, attempt) {
        repository?.observeFamilies()
            ?.onStart { loadFailed = false }
            ?.catch { e ->
                if (e is CancellationException) throw e
                loadFailed = true
                emit(emptyList())
            }
            ?: flowOf(emptyList())
    }
    val families by cards.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val failedTitle = stringResource(R.string.action_failed_title)
    val doneTitle = stringResource(R.string.action_done_title)
    val knowTitle = stringResource(R.string.good_to_know_title)
    val failed = stringResource(R.string.families_failed)
    val createdText = stringResource(R.string.families_created, "%s")
    val deletedText = stringResource(R.string.families_deleted, "%s")
    val notEmptyText = stringResource(R.string.families_not_empty)
    val addedText = elidedStringResource(R.string.families_added_existing, "{1}", "{2}")
    val alreadyText = stringResource(R.string.families_already_there)
    var adding by remember { mutableStateOf<AddingTo?>(null) }
    fun run(block: suspend () -> String?) {
        scope.launch {
            message = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed
            }
        }
    }
    FamiliesScreen(
        families = families,
        loadFailed = loadFailed,
        onRetry = { attempt++ },
        openFamilyId = container?.openFamilyId.orEmpty(),
        ownerFirstName = currentMember.firstName,
        onBack = onBack,
        onSaveCard = { card -> run { repository?.saveCard(card); null } },
        onCreate = { name, color, household ->
            run {
                repository?.createFamily(name, color, household, currentMember)
                createdText.replace("%s", name)
            }
        },
        onOpen = { card ->
            container?.openFamily(card.id)
            restartOnFamily(context)
        },
        onDelete = { card ->
            run {
                if (repository?.deleteFamily(card.id, currentMember) == true) deletedText.replace("%s", card.name) else notEmptyText
            }
        },
        onAddExisting = { card ->
            run {
                // Who could join: the adults of the other families; where: the households of this one.
                val app = container ?: return@run failed
                val target = app.forFamily(card.id)?.memberRepository?.observeFamily()?.first() ?: return@run failed
                val others = families.filter { it.id != card.id }.flatMap { other ->
                    // A family that cannot be read is left out, the others still offer their adults.
                    val family = try {
                        app.forFamily(other.id)?.memberRepository?.observeFamily()?.first()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    family?.members.orEmpty().map { ExistingCandidate(other.id, other.name, it) }
                }
                adding = AddingTo(
                    card,
                    existingCandidates(others, target.members.map { it.id }.toSet(), target.members.mapNotNull { it.email }.toSet()),
                    target.households,
                    target.members.filter { it.profile == fr.familia.app.core.model.MemberProfile.Adult },
                )
                null
            }
        },
        message = message,
        messageTitle = when (message) {
            failed -> failedTitle
            notEmptyText, alreadyText -> knowTitle
            else -> doneTitle
        },
        onMessageShown = { message = null },
    )
    adding?.let { to ->
        AddExistingMemberDialog(
            familyName = to.card.name,
            candidates = to.candidates,
            households = to.households,
            adults = to.adults,
            onConfirm = { c, household, parentIds ->
                adding = null
                run {
                    if (repository?.addExistingMember(c.familyId, to.card.id, c.member, household, parentIds) == true) {
                        addedText.replace("{1}", c.member.firstName).replace("{2}", to.card.name)
                    } else {
                        alreadyText
                    }
                }
            },
            onDismiss = { adding = null },
        )
    }
}

private class AddingTo(
    val card: fr.familia.app.core.family.FamilyCard,
    val candidates: List<ExistingCandidate>,
    val households: List<fr.familia.app.core.model.Household>,
    val adults: List<Member>,
)
