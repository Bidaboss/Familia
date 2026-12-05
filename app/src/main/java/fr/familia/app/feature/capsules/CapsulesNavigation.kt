package fr.familia.app.feature.capsules

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member

/** The time capsules (récit 39). Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.capsulesGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<CapsulesDestination> {
        CapsulesRoute(
            container = container,
            currentMember = currentMember,
            onOpen = { id -> navController.navigate(CapsuleDetailDestination(id)) },
            onBack = { navController.popBackStack() },
            onAdd = { navController.navigate(CapsuleEditDestination) },
        )
    }
    composable<CapsuleEditDestination> {
        CapsuleEditRoute(
            container = container,
            currentMember = currentMember,
            // The sealed capsule opens in place of the form.
            onSealed = { id -> navController.navigate(CapsuleDetailDestination(id)) { popUpTo<CapsuleEditDestination> { inclusive = true } } },
            onBack = { navController.popBackStack() },
        )
    }
    composable<CapsuleDetailDestination> { entry ->
        CapsuleDetailRoute(
            container = container,
            currentMember = currentMember,
            capsuleId = entry.toRoute<CapsuleDetailDestination>().capsuleId,
            onBack = { navController.popBackStack() },
        )
    }
}
