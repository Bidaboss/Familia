package fr.familia.app.feature.members.admin

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.AdministrationDestination
import fr.familia.app.core.navigation.ExportDestination
import fr.familia.app.core.navigation.UsageDestination
import fr.familia.app.feature.announcements.AnnouncementDestination
import fr.familia.app.feature.announcements.AnnouncementRoute
import fr.familia.app.feature.announcements.AnnouncementsDestination
import fr.familia.app.feature.announcements.AnnouncementsRoute
import fr.familia.app.feature.crashes.CrashesDestination
import fr.familia.app.feature.crashes.CrashesRoute
import fr.familia.app.feature.export.ExportRoute
import fr.familia.app.feature.families.FamiliesDestination
import fr.familia.app.feature.families.FamiliesRoute
import fr.familia.app.feature.feedback.FeedbackListDestination
import fr.familia.app.feature.gifts.surprise.admin.OfferedSurprisesDestination
import fr.familia.app.feature.gifts.surprise.admin.OfferedSurprisesRoute
import fr.familia.app.feature.usage.UsageRoute

/** Administration and its screens (usage, export, plantages, annonces, surprises offertes). Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.administrationGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<AdministrationDestination> {
        AdministrationRoute(
            container = container,
            currentMember = currentMember,
            onOpenExport = { navController.navigate(ExportDestination) },
            onBack = { navController.popBackStack() },
            onOpenUsage = { navController.navigate(UsageDestination) },
            onOpenFeedback = { navController.navigate(FeedbackListDestination) },
            onOpenCrashes = { navController.navigate(CrashesDestination) { launchSingleTop = true } },
            onOpenAnnouncements = { navController.navigate(AnnouncementsDestination) { launchSingleTop = true } },
            onOpenOfferedSurprises = { navController.navigate(OfferedSurprisesDestination) { launchSingleTop = true } },
            onOpenFamilies = { navController.navigate(FamiliesDestination) { launchSingleTop = true } },
        )
    }
    composable<FamiliesDestination> {
        FamiliesRoute(container = container, currentMember = currentMember, onBack = { navController.popBackStack() })
    }
    composable<OfferedSurprisesDestination> {
        OfferedSurprisesRoute(container = container, currentMember = currentMember, onBack = { navController.popBackStack() })
    }
    composable<AnnouncementsDestination> {
        AnnouncementsRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onOpen = { id -> navController.navigate(AnnouncementDestination(id)) },
        )
    }
    composable<AnnouncementDestination> { entry ->
        AnnouncementRoute(
            container = container,
            announcementId = entry.toRoute<AnnouncementDestination>().announcementId,
            onBack = { navController.popBackStack() },
        )
    }
    composable<CrashesDestination> {
        CrashesRoute(container = container, onBack = { navController.popBackStack() })
    }
    composable<UsageDestination> {
        UsageRoute(container = container, currentMember = currentMember, onBack = { navController.popBackStack() })
    }
    composable<ExportDestination> {
        ExportRoute(container = container, memberId = currentMember.id, onBack = { navController.popBackStack() })
    }
}
