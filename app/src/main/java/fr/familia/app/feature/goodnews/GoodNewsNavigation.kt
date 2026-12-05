package fr.familia.app.feature.goodnews

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.GoodNewsDetailDestination
import fr.familia.app.core.navigation.GoodNewsEditDestination
import fr.familia.app.core.navigation.GoodNewsFeedDestination
import fr.familia.app.feature.goodnews.detail.GoodNewsDetailRoute
import fr.familia.app.feature.goodnews.edit.GoodNewsEditRoute
import fr.familia.app.feature.goodnews.feed.GoodNewsFeedRoute
import fr.familia.app.feature.yearinreview.YearInReviewDestination

/** « Bonnes nouvelles » (récit 32): the feed, one news, its form. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.goodNewsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<GoodNewsFeedDestination> {
        GoodNewsFeedRoute(
            container = container,
            currentMember = currentMember,
            onPublish = { navController.navigate(GoodNewsEditDestination()) },
            onOpen = { id -> navController.navigate(GoodNewsDetailDestination(id)) },
            onEdit = { id -> navController.navigate(GoodNewsEditDestination(id)) },
            onBack = { navController.popBackStack() },
            onOpenYear = { year -> navController.navigate(YearInReviewDestination(year)) { launchSingleTop = true } },
        )
    }
    composable<GoodNewsDetailDestination> { entry ->
        val postId = entry.toRoute<GoodNewsDetailDestination>().postId
        GoodNewsDetailRoute(
            container = container,
            currentMember = currentMember,
            postId = postId,
            onEdit = { navController.navigate(GoodNewsEditDestination(postId)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<GoodNewsEditDestination> { entry ->
        GoodNewsEditRoute(
            container = container,
            currentMember = currentMember,
            postId = entry.toRoute<GoodNewsEditDestination>().postId,
            forChallenge = entry.toRoute<GoodNewsEditDestination>().forChallenge,
            onDone = { navController.popBackStack() },
            onBack = { navController.popBackStack() },
        )
    }
}
