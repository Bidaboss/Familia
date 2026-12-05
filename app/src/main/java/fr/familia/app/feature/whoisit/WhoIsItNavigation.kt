package fr.familia.app.feature.whoisit

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member

/** « Qui est-ce ? ». Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.whoIsItGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<WhoIsItDestination> {
        WhoIsItListRoute(
            container = container,
            meId = currentMember.id,
            onOpen = { id -> navController.navigate(WhoIsItPostDestination(id)) },
            onAdd = { navController.navigate(WhoIsItEditDestination) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<WhoIsItEditDestination> {
        WhoIsItEditRoute(
            container = container,
            currentMember = currentMember,
            onPublished = { id -> navController.navigate(WhoIsItPostDestination(id)) { popUpTo<WhoIsItEditDestination> { inclusive = true } } },
            onBack = { navController.popBackStack() },
        )
    }
    composable<WhoIsItPostDestination> { entry ->
        WhoIsItPostRoute(
            container = container,
            currentMember = currentMember,
            postId = entry.toRoute<WhoIsItPostDestination>().postId,
            onBack = { navController.popBackStack() },
        )
    }
}
