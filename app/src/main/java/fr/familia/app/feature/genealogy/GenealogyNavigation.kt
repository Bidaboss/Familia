package fr.familia.app.feature.genealogy

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.MemberProfileDestination

/** The family tree as a page. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.genealogyGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<GenealogyDestination> {
        GenealogyRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onOpenProfile = ({ id -> navController.navigate(MemberProfileDestination(id)) }),
        )
    }
}
