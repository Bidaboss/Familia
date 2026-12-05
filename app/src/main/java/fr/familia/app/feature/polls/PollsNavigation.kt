package fr.familia.app.feature.polls

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.EventDetailDestination
import fr.familia.app.core.navigation.EventPollEditDestination
import fr.familia.app.core.navigation.PollDetailDestination
import fr.familia.app.core.navigation.PollEditDestination
import fr.familia.app.core.navigation.PollModifyDestination
import fr.familia.app.core.navigation.PollNewDestination
import fr.familia.app.core.navigation.PollsDestination
import fr.familia.app.feature.polls.detail.PollDetailRoute
import fr.familia.app.feature.polls.edit.PollEditRoute
import fr.familia.app.feature.polls.list.PollsRoute

/** « Sondages » (récits 2 bis et 2 ter): the list, a poll, its forms. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.pollsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    // --- Sondages (récits 2 bis et 2 ter), from the Planning bar ---
    composable<PollsDestination> {
        PollsRoute(
            container = container,
            currentMember = currentMember,
            onNew = { navController.navigate(PollEditDestination) },
            onOpen = { id -> navController.navigate(PollDetailDestination(id)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<PollDetailDestination> { entry ->
        PollDetailRoute(
            container = container,
            currentMember = currentMember,
            pollId = entry.toRoute<PollDetailDestination>().pollId,
            onOpenEvent = { id -> navController.navigate(EventDetailDestination(id)) },
            onBack = { navController.popBackStack() },
            onModify = { id -> navController.navigate(PollModifyDestination(id)) },
        )
    }
    composable<PollModifyDestination> { entry ->
        // Deleted from here: back to its page, which then sees it gone and goes back too.
        PollEditRoute(
            container = container,
            currentMember = currentMember,
            onDone = { navController.popBackStack() },
            pollId = entry.toRoute<PollModifyDestination>().pollId,
        )
    }
    composable<PollEditDestination> {
        PollEditRoute(container = container, currentMember = currentMember, onDone = { navController.popBackStack() })
    }
    composable<PollNewDestination> { entry ->
        val key = entry.toRoute<PollNewDestination>().kind
        PollEditRoute(
            container = container,
            currentMember = currentMember,
            onDone = { navController.popBackStack() },
            initialKind = fr.familia.app.core.model.Poll.Kind.entries.firstOrNull { it.key == key },
        )
    }
    composable<EventPollEditDestination> { entry ->
        PollEditRoute(
            container = container,
            currentMember = currentMember,
            onDone = { navController.popBackStack() },
            eventId = entry.toRoute<EventPollEditDestination>().eventId,
        )
    }
}
