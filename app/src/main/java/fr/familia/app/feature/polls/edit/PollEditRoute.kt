package fr.familia.app.feature.polls.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.feature.polls.rememberPlanned

/**
 * Connects the « Nouveau sondage » form to its ViewModel, and closes it once sent; [eventId]: asked
 * from that event (récit 2 quater). [pollId]: « Modifier le sondage » (récit 127), and [onDeleted]
 * once it is deleted from there.
 */
@Composable
fun PollEditRoute(
    container: AppContainer?,
    currentMember: Member,
    onDone: () -> Unit,
    eventId: String? = null,
    pollId: String? = null,
    onDeleted: () -> Unit = onDone,
    /** The kind chosen at first: « Demander un coup de main » from « Publier » (récit 129 bis). */
    initialKind: fr.familia.app.core.model.Poll.Kind? = null,
) {
    val viewModel: PollEditViewModel = viewModel(
        key = "pollEdit-$eventId-$pollId-${initialKind?.key}",
        factory = viewModelFactory {
            initializer {
                PollEditViewModel(
                    container?.pollRepository, container?.memberRepository, currentMember.id,
                    eventId = eventId, events = container?.eventRepository,
                    savedState = createSavedStateHandle(),
                    pollId = pollId,
                    initialKind = initialKind,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) {
        if (state == PollEditUiState.Done) onDone()
        if (state == PollEditUiState.Deleted) onDeleted()
    }
    val form = (state as? PollEditUiState.Editing)?.form
    // A « coup de main » checks its one day (récit 129 bis), a date poll each date proposed.
    val days = if (form?.kind == fr.familia.app.core.model.Poll.Kind.Help) {
        listOfNotNull(form.help.day.takeIf { !form.help.anyDay })
    } else {
        form?.dates?.mapNotNull { it.day }?.distinct().orEmpty()
    }
    val planned = rememberPlanned(container, currentMember.id, days)
    PollEditScreen(
        state = state,
        planned = planned,
        onChange = viewModel::update,
        onAsked = viewModel::setAsked,
        onShortcut = viewModel::applyShortcut,
        onAddOption = viewModel::addOption,
        onRemoveOption = viewModel::removeOption,
        onSave = viewModel::save,
        onBack = onDone,
        onDelete = viewModel::delete,
    )
}
