package fr.familia.app.feature.settings

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.CalendarFeedDestination
import fr.familia.app.core.navigation.NotificationSettingsDestination
import fr.familia.app.core.navigation.UpdateCheckDestination
import fr.familia.app.feature.calendarfeed.CalendarFeedRoute
import fr.familia.app.feature.update.UpdateCheckRoute

/** The settings of the account sheet: notifications, the calendar link, the update check. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.settingsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<NotificationSettingsDestination> {
        NotificationSettingsRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
        )
    }
    composable<CalendarFeedDestination> {
        CalendarFeedRoute(container = container, memberId = currentMember.id, onBack = { navController.popBackStack() })
    }
    composable<UpdateCheckDestination> {
        UpdateCheckRoute(container = container, onBack = { navController.popBackStack() })
    }
}
