package fr.familia.app.feature.defis

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.navigation.ChallengesDestination
import fr.familia.app.core.viewas.LocalViewAs

/** La page Défis (récit 35 ter). Called by the NavHost of FamiliaApp; [onShare] opens the sheet « Publier » with the défi. */
fun NavGraphBuilder.defisGraph(
    navController: NavHostController,
    container: AppContainer?,
    onShare: () -> Unit,
) {
    composable<ChallengesDestination> {
        // La page Défis (récit 35 ter): the tree, the défi of the month, the next one.
        fr.familia.app.feature.defis.page.DefisRoute(
            container = container,
            onBack = { navController.popBackStack() },
            onShare = onShare,
            readOnly = LocalViewAs.current.viewed != null,
        )
    }
}
