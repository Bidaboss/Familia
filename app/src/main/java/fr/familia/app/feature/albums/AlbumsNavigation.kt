package fr.familia.app.feature.albums

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.book.PhotoBookDestination
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.EventDetailDestination
import fr.familia.app.core.navigation.GoodNewsDetailDestination
import fr.familia.app.core.navigation.RecapDestination
import fr.familia.app.feature.albums.book.PhotoBookRoute
import fr.familia.app.feature.events.album.EventAlbumDestination
import fr.familia.app.feature.month.MonthSlideshowDestination
import fr.familia.app.feature.month.MonthSlideshowRoute
import fr.familia.app.feature.recap.RecapRoute
import fr.familia.app.feature.trips.TripDetailDestination
import fr.familia.app.feature.trips.TripPhotosDestination
import fr.familia.app.feature.trips.TripsDestination
import fr.familia.app.feature.yearinreview.YearInReviewDestination
import fr.familia.app.feature.yearinreview.YearInReviewRoute
import fr.familia.app.feature.yearinreview.openableReviewYear
import java.time.LocalDate
import java.time.YearMonth

/** « Se souvenir »: Albums, an album, the photos of the gazette, the photo book, the month, the year and the week. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.albumsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<AlbumsDestination> {
        AlbumsRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onOpenAlbum = { album -> navController.navigate(albumGridDestination(album, container?.openFamilyId)) },
            onOpenMonth = { month -> navController.navigate(MonthSlideshowDestination(month.year, month.monthValue)) },
            onOpenTrips = ({ navController.navigate(TripsDestination) { launchSingleTop = true } }),
            onOpenFeedPhotos = { month -> navController.navigate(FeedPhotosDestination(month.year, month.monthValue)) },
            // « Notre année » at the head of Albums (récit 143), on the same days it showed in Tout Familia.
            onOpenYear = openableReviewYear(LocalDate.now(), forCard = true)?.let { year ->
                { navController.navigate(YearInReviewDestination(year)) { launchSingleTop = true } }
            },
        )
    }
    composable<AlbumGridDestination> { entry ->
        val destination = entry.toRoute<AlbumGridDestination>()
        if (destination.familyId != null) {
            OtherFamilyAlbumRoute(container, currentMember, destination.familyId, destination.albumKey, onBack = { navController.popBackStack() })
            return@composable
        }
        AlbumGridRoute(
            container = container,
            currentMember = currentMember,
            albumKey = destination.albumKey,
            onBack = { navController.popBackStack() },
            onOpenRef = { album ->
                when (album.kind) {
                    AlbumKind.Trip -> navController.navigate(TripDetailDestination(album.refId))
                    else -> navController.navigate(EventDetailDestination(album.refId))
                }
            },
            // Photos are still sent from the album of the event or the trip (récits 15 et 41).
            onAdd = { album ->
                when (album.kind) {
                    AlbumKind.Trip -> navController.navigate(TripPhotosDestination(album.refId))
                    else -> navController.navigate(EventAlbumDestination(album.refId))
                }
            },
        )
    }
    composable<FeedPhotosDestination> { entry ->
        val route = entry.toRoute<FeedPhotosDestination>()
        FeedPhotosRoute(
            container = container,
            currentMember = currentMember,
            month = YearMonth.of(route.year, route.month),
            onBack = { navController.popBackStack() },
            onOpenNews = { id -> navController.navigate(GoodNewsDetailDestination(id)) },
        )
    }
    composable<PhotoBookDestination> { entry ->
        PhotoBookRoute(
            container = container,
            album = entry.toRoute<PhotoBookDestination>(),
            onBack = { navController.popBackStack() },
        )
    }
    composable<MonthSlideshowDestination> { entry ->
        val route = entry.toRoute<MonthSlideshowDestination>()
        MonthSlideshowRoute(
            container = container,
            currentMember = currentMember,
            month = YearMonth.of(route.year, route.month),
            onBack = { navController.popBackStack() },
        )
    }
    composable<YearInReviewDestination> { entry ->
        YearInReviewRoute(
            container = container,
            currentMember = currentMember,
            year = entry.toRoute<YearInReviewDestination>().year,
            onBack = { navController.popBackStack() },
        )
    }
    composable<RecapDestination> {
        RecapRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onOpenGoodNews = { id -> navController.navigate(GoodNewsDetailDestination(id)) },
            onOpenTrip = { id -> navController.navigate(TripDetailDestination(id)) },
        )
    }
}
