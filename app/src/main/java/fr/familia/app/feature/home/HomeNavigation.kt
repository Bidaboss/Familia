package fr.familia.app.feature.home

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.wishesListId
import fr.familia.app.core.navigation.ChallengesDestination
import fr.familia.app.core.navigation.EventDetailDestination
import fr.familia.app.core.navigation.GiftListDestination
import fr.familia.app.core.navigation.GoodNewsDetailDestination
import fr.familia.app.core.navigation.GoodNewsFeedDestination
import fr.familia.app.core.navigation.HomeRoute as HomeTabRoute
import fr.familia.app.core.navigation.JoinMeDestination
import fr.familia.app.core.navigation.MemberProfileDestination
import fr.familia.app.core.navigation.PollDetailDestination
import fr.familia.app.core.navigation.PollModifyDestination
import fr.familia.app.core.navigation.PollEditDestination
import fr.familia.app.core.navigation.PollsDestination
import fr.familia.app.core.navigation.SurpriseDestination
import fr.familia.app.core.navigation.TopLevelDestination
import fr.familia.app.core.navigation.navigateToTab
import fr.familia.app.feature.capsules.CapsuleDetailDestination
import fr.familia.app.feature.capsules.CapsulesDestination
import fr.familia.app.feature.discover.DiscoverModule
import fr.familia.app.feature.events.album.EventAlbumDestination
import fr.familia.app.feature.genealogy.GenealogyDestination
import fr.familia.app.feature.month.MonthSlideshowDestination
import fr.familia.app.feature.recipes.RecipeDetailDestination
import fr.familia.app.feature.recipes.RecipesDestination
import fr.familia.app.feature.trips.TripDetailDestination
import fr.familia.app.feature.trips.TripEditDestination
import fr.familia.app.feature.trips.TripPackingDestination
import fr.familia.app.feature.trips.TripPhotosDestination
import fr.familia.app.feature.trips.TripWordDestination
import fr.familia.app.feature.trips.TripsDestination
import fr.familia.app.feature.whoisit.WhoIsItPostDestination
import fr.familia.app.feature.yearago.MemoryAlbum
import fr.familia.app.feature.yearinreview.YearInReviewDestination

/**
 * The Accueil (récit 29): the gazette and « Ma journée ». Called by the NavHost of FamiliaApp.
 * [photo]: the photo of the theme and its header, or null; the three « Publier » open the sheet of FamiliaApp.
 */
fun NavGraphBuilder.homeGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
    photo: () -> PhotoHome?,
    onPublishPost: () -> Unit,
    onEditPost: (String) -> Unit,
    onJoinChallenge: () -> Unit,
    onWriteTale: () -> Unit = {},
) {
    composable<HomeTabRoute> {
        val shownPhoto = photo()
        val context = androidx.compose.ui.platform.LocalContext.current
        // Manga: the texts written on its paper in ink, on the Accueil only (thèmes spéciaux).
        androidx.compose.runtime.CompositionLocalProvider(
            fr.familia.app.core.theme.LocalPhotoInk provides if (shownPhoto != null) fr.familia.app.core.theme.accueilInk() else null,
        ) {
            HomeRoute(
                container = container,
                currentMember = currentMember,
                photo = shownPhoto,
                actions = HomeActions(
                    onOpenEvent = { id -> navController.navigate(EventDetailDestination(id)) },
                    onOpenEventIn = { familyId, id ->
                        fr.familia.app.core.family.openInFamily(
                            context,
                            container,
                            familyId,
                            androidx.core.os.bundleOf(fr.familia.app.core.notifications.FamiliaMessagingService.EXTRA_EVENT_ID to id),
                        )
                    },
                    onOpenPlanning = { navController.navigateToTab(TopLevelDestination.Planning) },
                    onOpenWishes = { id -> navController.navigate(GiftListDestination(wishesListId(id))) },
                    onOpenList = { id -> navController.navigate(GiftListDestination(id)) },
                    onOpenSurprise = ({ id -> navController.navigate(SurpriseDestination(id)) }),
                    onOpenGifts = { navController.navigateToTab(TopLevelDestination.Gifts) },
                    onOpenTrip = { id -> navController.navigate(TripDetailDestination(id)) },
                    onOpenPacking = { id -> navController.navigate(TripPackingDestination(id)) },
                    onOpenWord = { tripId, stepId -> navController.navigate(TripWordDestination(tripId, stepId)) },
                    onOpenAlbumPhoto = { album, photoId ->
                        when (album.kind) {
                            MemoryAlbum.Kind.Trip -> navController.navigate(TripPhotosDestination(album.id, photoId))
                            MemoryAlbum.Kind.Event -> navController.navigate(EventAlbumDestination(album.id, photoId))
                        }
                    },
                    onOpenPoll = { id -> navController.navigate(PollDetailDestination(id)) },
                    onModifyPoll = { id -> navController.navigate(PollModifyDestination(id)) },
                    onOpenPolls = { navController.navigate(PollsDestination) { launchSingleTop = true } },
                    onNewPoll = { navController.navigate(PollEditDestination) },
                    onNewTrip = { navController.navigate(TripEditDestination()) },
                    onOpenTrips = { navController.navigate(TripsDestination) { launchSingleTop = true } },
                ),
                onOpenGoodNewsFeed = { navController.navigate(GoodNewsFeedDestination) },
                onOpenGoodNews = { id -> navController.navigate(GoodNewsDetailDestination(id)) },
                onPublishPost = onPublishPost,
                onEditPost = onEditPost,
                onOpenWhoIsIt = { id -> navController.navigate(WhoIsItPostDestination(id)) },
                onOpenMonth = { month -> navController.navigate(MonthSlideshowDestination(month.year, month.monthValue)) },
                onJoinMe = { navController.navigate(JoinMeDestination) { launchSingleTop = true } },
                onJoinChallenge = onJoinChallenge,
                onWriteTale = onWriteTale,
                onOpenRecipe = { id -> navController.navigate(RecipeDetailDestination(id)) },
                onOpenChallenges = { navController.navigate(ChallengesDestination) { launchSingleTop = true } },
                onOpenYear = { year -> navController.navigate(YearInReviewDestination(year)) { launchSingleTop = true } },
                onOpenMyProfile = { navController.navigate(MemberProfileDestination(currentMember.id)) { launchSingleTop = true } },
                onOpenMember = { id -> navController.navigate(MemberProfileDestination(id)) },
                onOpenCapsule = { id -> navController.navigate(CapsuleDetailDestination(id)) },
                onOpenDiscover = { module ->
                    when (module) {
                        DiscoverModule.Polls -> navController.navigate(PollsDestination) { launchSingleTop = true }
                        DiscoverModule.Recipes -> navController.navigate(RecipesDestination())
                        DiscoverModule.Trips -> navController.navigate(TripsDestination) { launchSingleTop = true }
                        DiscoverModule.Capsules -> navController.navigate(CapsulesDestination) { launchSingleTop = true }
                        DiscoverModule.Genealogy -> navController.navigate(GenealogyDestination) { launchSingleTop = true }
                    }
                },
            )
        }
    }
}
