package fr.familia.app.feature.families

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** « Familles » in Administration (récit 145), for the admin principal only. */
@Serializable
data object FamiliesDestination

@Composable
fun FamiliesRoute(container: AppContainer?, currentMember: Member, onBack: () -> Unit) {
    val repository = container?.familiesRepository
    val cards = remember(repository) { repository?.observeFamilies()?.catch { emit(emptyList()) } ?: flowOf(emptyList()) }
    val families by cards.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.families_failed)
    val createdText = stringResource(R.string.families_created, "%s")
    val deletedText = stringResource(R.string.families_deleted, "%s")
    val notEmptyText = stringResource(R.string.families_not_empty)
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
        message = message,
        onMessageShown = { message = null },
    )
}
