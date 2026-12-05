package fr.familia.app.feature.feedback

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.FeedbackOrigin
import fr.familia.app.core.model.Member

/** « Une idée ? Un souci ? » (récit 6 sexies): the form, my requests, Retours. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.feedbackGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<FeedbackListDestination> {
        FeedbackListRoute(container = container, onBack = { navController.popBackStack() })
    }
    composable<FeedbackFormDestination> { entry ->
        val origin = FeedbackOrigin.fromKey(entry.toRoute<FeedbackFormDestination>().origin)
        FeedbackFormRoute(
            container = container,
            currentMember = currentMember,
            origin = origin,
            onBack = { navController.popBackStack() },
            onOpenMine = { navController.navigate(MyFeedbackDestination) { launchSingleTop = true } },
        )
    }
    composable<MyFeedbackDestination> {
        MyFeedbackRoute(container = container, currentMember = currentMember, onBack = { navController.popBackStack() })
    }
}
