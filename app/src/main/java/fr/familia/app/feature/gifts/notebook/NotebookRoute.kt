package fr.familia.app.feature.gifts.notebook

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.NotebookOccasion
import fr.familia.app.core.ui.AppMessages

/** Connects « Mes cadeaux à offrir » to its ViewModel. */
@Composable
fun NotebookRoute(
    container: AppContainer?,
    currentMember: Member,
    onBack: () -> Unit,
    onOpenList: (listId: String) -> Unit,
    onAddIdea: (at: NotebookOccasion?) -> Unit,
    onEditIdea: (entryId: String) -> Unit,
    onProposeIdea: (entryId: String) -> Unit,
    onAddPurchase: (at: NotebookOccasion) -> Unit = {},
) {
    // « Mon budget » (récit 57): adults only, the children do not have it.
    val budget = currentMember.profile == MemberProfile.Adult
    val viewModel: NotebookViewModel = viewModel(
        key = "notebook-$budget",
        factory = viewModelFactory {
            initializer {
                NotebookViewModel(
                    container?.notebookRepository, currentMember.id, gifts = container?.giftRepository,
                    occasionBudget = budget,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.said.collect { AppMessages.say(context, it) } }
    NotebookScreen(
        state = state,
        actions = NotebookActions(
            onBack = onBack,
            onRetry = viewModel::retry,
            onSelect = viewModel::select,
            onToggleArchive = viewModel::toggleArchive,
            onSetStatus = viewModel::setStatus,
            onSetOccasion = viewModel::setOccasion,
            onSetBudget = viewModel::setBudget,
            onOpenList = onOpenList,
            onAddIdea = onAddIdea,
            onEditIdea = onEditIdea,
            onProposeIdea = onProposeIdea,
            onSetOccasionBudget = viewModel::setOccasionBudget,
            onAddPurchase = onAddPurchase,
        ),
    )
}
