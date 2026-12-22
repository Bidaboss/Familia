package fr.familia.app.feature.trips

import fr.familia.app.core.ui.FamButtonTone
import fr.familia.app.core.ui.LocalFamTone
import androidx.navigation.NavBackStackEntry
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.toRoute
import fr.familia.app.BuildConfig
import fr.familia.app.core.album.book.PhotoBookDestination
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.navigation.TopLevelDestination
import fr.familia.app.feature.albums.AlbumsDestination
import fr.familia.app.feature.trips.carnet.CarnetRoute
import fr.familia.app.feature.trips.carnet.TripCarnetDestination
import fr.familia.app.feature.trips.detail.TripDetailRoute
import fr.familia.app.feature.trips.documents.TripDocumentsRoute
import fr.familia.app.feature.trips.edit.TripEditRoute
import fr.familia.app.feature.trips.enrich.TripEnrichRoute
import fr.familia.app.feature.trips.list.TripPart
import fr.familia.app.feature.trips.list.TripsRoute
import fr.familia.app.feature.trips.map.TripGlobeRoute
import fr.familia.app.feature.trips.map.TripMapRoute
import fr.familia.app.feature.trips.map.TripScreenOverMap
import fr.familia.app.feature.trips.money.TripMoneyRoute
import fr.familia.app.feature.trips.packing.TripPackingRoute
import fr.familia.app.feature.trips.photos.TripPhotosRoute
import fr.familia.app.feature.trips.phrases.TripPhrasesRoute
import fr.familia.app.feature.trips.place.PlaceEditRoute
import fr.familia.app.feature.trips.step.StepEditRoute
import fr.familia.app.feature.trips.word.StepWordRoute

/**
 * The screens of « Voyages » (V3): the list, a trip and the pages over its map. Called by the NavHost of FamiliaApp.
 * [viewingAs]: the admin looks through a member's eyes (no photo book then); [onAccount]: the sheet of my photo.
 */
fun NavGraphBuilder.tripsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
    viewingAs: Boolean,
    onAccount: () -> Unit,
) {
    tripScreen<TripsDestination> {
        TripsRoute(
            container = container,
            currentMember = currentMember,
            globeToken = BuildConfig.MAPBOX_PUBLIC_TOKEN,
            onOpenTrip = { id -> navController.navigate(TripDetailDestination(id)) },
            onAddTrip = { navController.navigate(TripEditDestination()) },
            onOpenCarnet = { navController.navigate(TripCarnetDestination) { launchSingleTop = true } },
            onAccount = onAccount,
            // A tab of the bar: no « Retour » then.
            onBack = if (TopLevelDestination.Trips in TopLevelDestination.TABS) null else ({ navController.popBackStack() }),
            onOpenAlbums = { navController.navigate(AlbumsDestination) { launchSingleTop = true } },
            onOpenGuestTrip = { familyId, id -> navController.navigate(fr.familia.app.feature.trips.guest.GuestTripDestination(familyId, id)) },
        )
    }
    tripScreen<fr.familia.app.feature.trips.guest.GuestTripDestination> { entry ->
        val guest = entry.toRoute<fr.familia.app.feature.trips.guest.GuestTripDestination>()
        fr.familia.app.feature.trips.guest.GuestTripRoute(container, currentMember, guest.familyId, guest.tripId, onBack = { navController.popBackStack() })
    }
    tripScreen<TripDetailDestination> { entry ->
        val tripId = entry.toRoute<TripDetailDestination>().tripId
        TripDetailRoute(
            container = container,
            currentMember = currentMember,
            tripId = tripId,
            openAt = entry.toRoute<TripDetailDestination>().open?.let { name -> TripPart.entries.firstOrNull { it.name == name } },
            readStepAtOpen = entry.toRoute<TripDetailDestination>().readStep,
            onEditTrip = { navController.navigate(TripEditDestination(tripId)) },
            onAddStep = { navController.navigate(TripStepEditDestination(tripId)) },
            onEditStep = { stepId -> navController.navigate(TripStepEditDestination(tripId, stepId)) },
            onSeePhotos = { navController.navigate(TripPhotosDestination(tripId)) },
            onOpenPhoto = { photoId -> navController.navigate(TripPhotosDestination(tripId, photoId)) },
            onOpenMap = { navController.navigate(TripMapDestination(tripId)) },
            onOpenPacking = { navController.navigate(TripPackingDestination(tripId)) },
            onOpenStories = { share -> navController.navigate(TripStoriesDestination(tripId, share)) },
            onOpenDocuments = { navController.navigate(TripDocumentsDestination(tripId)) },
            onOpenAbout = { navController.navigate(TripAboutDestination(tripId)) },
            onOpenEnrich = { navController.navigate(TripEnrichDestination(tripId)) },
            onOpenWord = { stepId -> navController.navigate(TripWordDestination(tripId, stepId)) },
            onOpenPlace = { placeId -> navController.navigate(TripPlaceDestination(tripId, placeId)) },
            onOpenTrace = { day -> navController.navigate(TripTraceDestination(tripId, day.toString())) { launchSingleTop = true } },
            onOpenPhrases = { country -> navController.navigate(TripPhrasesDestination(tripId, country)) },
            onOpenMoney = { currency -> navController.navigate(TripMoneyDestination(tripId, currency)) },
            onAddPlace = { stepId, kind, day -> navController.navigate(TripPlaceAddDestination(tripId, stepId, kind = kind.name, day = day?.toString())) },
            onInsertStep = { kind, day ->
                // Fiche F2 §3: a destination is chosen in its own screen and added in one touch; a transport keeps the form.
                if (kind == fr.familia.app.feature.trips.step.StepAddKind.Destination) {
                    navController.navigate(fr.familia.app.feature.trips.TripAddDestinationDestination(tripId, day.toString()))
                } else {
                    navController.navigate(TripStepEditDestination(tripId, kind = kind.name, day = day.toString()))
                }
            },
            onBack = { navController.popBackStack() },
        )
    }
    // Récit 151, écran E: « Mon tracé » of a day, a screen of its own (its map is the trace).
    tripScreen<TripTraceDestination> { entry ->
        val route = entry.toRoute<TripTraceDestination>()
        val day = runCatching { java.time.LocalDate.parse(route.day) }.getOrNull()
        if (day == null) {
            androidx.compose.runtime.LaunchedEffect(Unit) { navController.popBackStack() }
        } else {
            fr.familia.app.feature.trips.trace.TraceRoute(container, currentMember, route.tripId, day, onBack = { navController.popBackStack() })
        }
    }
    tripScreen<TripPackingDestination> { entry ->
        val route = entry.toRoute<TripPackingDestination>()
        // Règle 8 (récit 111): the screens of a trip pull up over its map, like its home.
        TripScreenOverMap(container, route.tripId) {
            TripPackingRoute(container = container, currentMember = currentMember, tripId = route.tripId, open = route.open, onBack = { navController.popBackStack() })
        }
    }
    // Récit 142: « Stories » of a trip, over its map like its other screens.
    tripScreen<TripStoriesDestination> { entry ->
        val route = entry.toRoute<TripStoriesDestination>()
        TripScreenOverMap(container, route.tripId) {
            fr.familia.app.feature.trips.story.TripStoriesRoute(
                container = container, currentMember = currentMember, tripId = route.tripId, share = route.share, onBack = { navController.popBackStack() },
                // ▶ plays the story in the viewer of the gazette (lot 3).
                viewer = { story, onClose -> fr.familia.app.feature.trips.story.TripStoryViewer(container, currentMember, route.tripId, story, onClose) },
            )
        }
    }
    tripScreen<TripPhrasesDestination> { entry ->
        val route = entry.toRoute<TripPhrasesDestination>()
        TripScreenOverMap(container, route.tripId) {
            TripPhrasesRoute(container = container, currentMember = currentMember, tripId = route.tripId, onBack = { navController.popBackStack() }, country = route.country)
        }
    }
    // Fiche F6: « Monnaie du voyage » is a sheet over the dimmed trip, the screen under it stays drawn.
    dialog<TripMoneyDestination>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false)) { entry ->
        val route = entry.toRoute<TripMoneyDestination>()
        TripMoneyRoute(container = container, currentMember = currentMember, tripId = route.tripId, onBack = { navController.popBackStack() }, stepCurrency = route.currency)
    }
    // Règle 8: « Enrichir avec une IA » pulls up over the map too, like the other screens of the trip.
    tripScreen<TripEnrichDestination> { entry ->
        val tripId = entry.toRoute<TripEnrichDestination>().tripId
        TripScreenOverMap(container, tripId) {
            TripEnrichRoute(container = container, currentMember = currentMember, tripId = tripId, onBack = { navController.popBackStack() })
        }
    }
    // Récit 103: the page of an accommodation, a restaurant or a spot of a destination.
    tripScreen<TripPlaceDestination> { entry ->
        val route = entry.toRoute<TripPlaceDestination>()
        TripScreenOverMap(container, route.tripId) {
            PlaceEditRoute(container, currentMember, route.tripId, route.placeId, onDone = { navController.popBackStack() })
        }
    }
    tripScreen<TripPlaceAddDestination> { entry ->
        val route = entry.toRoute<TripPlaceAddDestination>()
        // Retour du 02/12: a new excursion opens with the sheet pulled all the way up.
        val excursion = route.kind == TripPlaceKind.Excursion.name
        TripScreenOverMap(container, route.tripId, focusId = route.stepId, startLevel = if (excursion) 2 else null) {
            PlaceEditRoute(
                container = container,
                currentMember = currentMember,
                tripId = route.tripId,
                placeId = null,
                onDone = { navController.popBackStack() },
                stepId = route.stepId,
                kind = TripPlaceKind.entries.firstOrNull { it.name == route.kind },
                presetName = route.name,
                presetDay = route.day?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() },
            )
        }
    }
    tripScreen<TripCarnetDestination> {
        CarnetRoute(container = container, currentMember = currentMember, onBack = { navController.popBackStack() })
    }
    tripScreen<TripDocumentsDestination> { entry ->
        val tripId = entry.toRoute<TripDocumentsDestination>().tripId
        TripScreenOverMap(container, tripId) {
            TripDocumentsRoute(container = container, currentMember = currentMember, tripId = tripId, onBack = { navController.popBackStack() })
        }
    }
    // « À savoir » (retour d'essai du 03/12): pulled up over the map, like « Documents ».
    tripScreen<TripAboutDestination> { entry ->
        val tripId = entry.toRoute<TripAboutDestination>().tripId
        TripScreenOverMap(container, tripId) {
            fr.familia.app.feature.trips.detail.TripAboutRoute(
                container = container,
                currentMember = currentMember,
                tripId = tripId,
                links = fr.familia.app.feature.trips.detail.AboutPlacesLinks(
                    onOpenPhrases = { country -> navController.navigate(TripPhrasesDestination(tripId, country)) },
                    onOpenMoney = { currency -> navController.navigate(TripMoneyDestination(tripId, currency)) },
                    onAllAbout = { stepId -> navController.navigate(TripWordDestination(tripId, stepId)) },
                ),
                onBack = { navController.popBackStack() },
            )
        }
    }
    tripScreen<TripMapDestination> { entry ->
        val tripId = entry.toRoute<TripMapDestination>().tripId
        TripMapRoute(
            container = container,
            currentMember = currentMember,
            tripId = tripId,
            onOpenStep = { stepId -> navController.navigate(TripWordDestination(tripId, stepId)) },
            onEditStep = { stepId -> navController.navigate(TripStepEditDestination(tripId, stepId)) },
            onLaunch = { navController.navigate(TripGlobeDestination(tripId)) },
            onBack = { navController.popBackStack() },
        )
    }
    tripScreen<TripGlobeDestination> { entry ->
        val tripId = entry.toRoute<TripGlobeDestination>().tripId
        TripGlobeRoute(container, currentMember, tripId, BuildConfig.MAPBOX_PUBLIC_TOKEN, onBack = { navController.popBackStack() })
    }
    tripScreen<TripWordDestination> { entry ->
        val route = entry.toRoute<TripWordDestination>()
        TripScreenOverMap(container, route.tripId, focusId = route.stepId) {
            StepWordRoute(
                container = container,
                currentMember = currentMember,
                tripId = route.tripId,
                stepId = route.stepId,
                onEditStep = { navController.navigate(TripStepEditDestination(route.tripId, route.stepId)) },
                onBack = { navController.popBackStack() },
                onOpenPhrases = { country -> navController.navigate(TripPhrasesDestination(route.tripId, country)) },
                onOpenMoney = { currency -> navController.navigate(TripMoneyDestination(route.tripId, currency)) },
            )
        }
    }
    // Les comptes d'un voyage ou d'un événement sont retirés (01/12/2026) : la famille passe par Tricount.
    // Les dépenses déjà saisies restent dans la base ; leur code est retiré (21/12).
    tripScreen<TripPhotosDestination> { entry ->
        val route = entry.toRoute<TripPhotosDestination>()
        val tripId = route.tripId
        TripPhotosRoute(
            container = container,
            currentMember = currentMember,
            tripId = tripId,
            startPhotoId = route.photoId,
            onBack = { navController.popBackStack() },
            onMakeBook = if (!viewingAs) {
                { navController.navigate(PhotoBookDestination(PhotoBookDestination.TRIP, tripId)) }
            } else {
                null
            },
        )
    }
    tripScreen<TripEditDestination> { entry ->
        val tripId = entry.toRoute<TripEditDestination>().tripId
        TripEditRoute(
            container = container,
            currentMember = currentMember,
            tripId = tripId,
            onSaved = { savedId, _ ->
                if (tripId == null) {
                    // A new trip opens at once, in place of its form, its destination already on the
                    // timeline (retour du 25/11 soir: no more « Nouvel élément » form after it).
                    navController.navigate(TripDetailDestination(savedId)) {
                        popUpTo<TripEditDestination> { inclusive = true }
                    }
                } else {
                    navController.popBackStack()
                }
            },
            // The trip is gone: back past its view too.
            onDeleted = { navController.popBackStack<TripDetailDestination>(inclusive = true) },
            onBack = { navController.popBackStack() },
        )
    }
    tripScreen<fr.familia.app.feature.trips.TripAddDestinationDestination> { entry ->
        val route = entry.toRoute<fr.familia.app.feature.trips.TripAddDestinationDestination>()
        fr.familia.app.feature.trips.step.AddDestinationRoute(
            container = container,
            currentMember = currentMember,
            tripId = route.tripId,
            day = runCatching { java.time.LocalDate.parse(route.day) }.getOrElse { java.time.LocalDate.now() },
            onDone = { navController.popBackStack() },
        )
    }
    tripScreen<TripStepEditDestination> { entry ->
        val route = entry.toRoute<TripStepEditDestination>()
        StepEditRoute(
            container = container,
            currentMember = currentMember,
            tripId = route.tripId,
            stepId = route.stepId,
            presetPlace = route.place,
            presetKind = route.kind?.let { name -> fr.familia.app.feature.trips.step.StepAddKind.entries.firstOrNull { it.name == name } },
            presetDay = route.day?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() },
            onDone = { navController.popBackStack() },
        )
    }
}

/** A screen of Voyages: its buttons and windows are navy ([LocalFamTone]). */
private inline fun <reified T : Any> NavGraphBuilder.tripScreen(noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit) {
    composable<T> { entry ->
        CompositionLocalProvider(LocalFamTone provides FamButtonTone.Trip) { content(entry) }
    }
}
