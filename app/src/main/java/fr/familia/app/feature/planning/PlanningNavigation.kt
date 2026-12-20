package fr.familia.app.feature.planning

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.EventDetailDestination
import fr.familia.app.core.navigation.EventEditDestination
import fr.familia.app.core.navigation.PlanningRoute as PlanningTab
import fr.familia.app.core.navigation.PollEditDestination
import fr.familia.app.core.navigation.PollsDestination
import fr.familia.app.feature.polls.canAskPoll
import fr.familia.app.feature.polls.rememberPollsSummary
import fr.familia.app.feature.trips.TripDetailDestination
import java.time.LocalDate

/**
 * The Planning, a page of the Accueil (récit 82). Called by the NavHost of FamiliaApp.
 * [planningStart]: the day asked by LocalOpenPlanningOn (epoch day), read when the page shows; [onPlanningStartShown] forgets it.
 */
fun NavGraphBuilder.planningGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
    planningStart: () -> Long?,
    onPlanningStartShown: () -> Unit,
) {
    composable<PlanningTab> {
        PlanningRoute(
            container = container,
            currentMember = currentMember,
            // The day touched in the Planning is the new event's day (retour d'essai 07/12).
            onAddEvent = { day -> navController.navigate(EventEditDestination(date = day?.toEpochDay())) },
            onOpenEvent = { id -> navController.navigate(EventDetailDestination(id)) },
            onOpenTrip = { id -> navController.navigate(TripDetailDestination(id)) },
            onOpenGuestTrip = { familyId, id -> navController.navigate(fr.familia.app.feature.trips.guest.GuestTripDestination(familyId, id)) },
            // « + Ajouter » and the card « Sondages » replace the buttons of the bar (récit 75).
            onAddPoll = if (canAskPoll(currentMember)) ({ navController.navigate(PollEditDestination) }) else null,
            onOpenPolls = ({ navController.navigate(PollsDestination) { launchSingleTop = true } }),
            polls = rememberPollsSummary(container, currentMember.id),
            startDay = planningStart()?.let(LocalDate::ofEpochDay),
            onStartShown = onPlanningStartShown,
        )
    }
}
