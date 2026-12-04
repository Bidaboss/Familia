package fr.familia.app.feature.polls.event

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.form.FormTileHeading
import fr.familia.app.feature.polls.list.PollCard
import fr.familia.app.feature.polls.list.PollsUiState
import fr.familia.app.feature.polls.list.PollsViewModel
import java.time.LocalDate

/**
 * The polls of an event on its page (récit 2 quater): open ones first, then their results. A poll is
 * no longer launched from here (l'admin, 03/12): « Publier » in the gazette does it. Nothing shows, not
 * even [tile], while loading or when there is none.
 */
@Composable
fun EventPollsSection(
    container: AppContainer?,
    currentMember: Member,
    eventId: String,
    today: LocalDate,
    onOpenPoll: (pollId: String) -> Unit,
    /** The tile around, drawn only once there is something to show: no empty tile while loading. */
    tile: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
) {
    val viewModel: PollsViewModel = viewModel(
        key = "eventPolls-$eventId",
        factory = viewModelFactory {
            initializer { PollsViewModel(container?.pollRepository, container?.memberRepository, currentMember.id, eventId = eventId) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val success = state as? PollsUiState.Success ?: return
    if (success.isEmpty) return
    tile { EventPollsContent(success, today, onOpenPoll) }
}

@Composable
fun EventPollsContent(
    state: PollsUiState.Success,
    today: LocalDate,
    onOpenPoll: (pollId: String) -> Unit,
) {
    if (state.isEmpty) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormTileHeading(Icons.Outlined.Poll, stringResource(R.string.event_polls_title))
        (state.open + state.closed).forEach { row -> PollCard(row, today, onOpenPoll) }
    }
}
