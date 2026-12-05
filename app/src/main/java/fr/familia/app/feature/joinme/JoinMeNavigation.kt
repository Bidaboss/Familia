package fr.familia.app.feature.joinme

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.JoinMeDestination

/** « Rejoignez-moi » (récit 33). Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.joinMeGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<JoinMeDestination> {
        JoinMeRoute(container = container, currentMember = currentMember, onDone = { navController.popBackStack() })
    }
}
