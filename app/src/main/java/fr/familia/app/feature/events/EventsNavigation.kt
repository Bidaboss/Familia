package fr.familia.app.feature.events

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.album.book.PhotoBookDestination
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.EventDetailDestination
import fr.familia.app.core.navigation.EventEditDestination
import fr.familia.app.core.navigation.PollDetailDestination
import fr.familia.app.core.ui.Confirmation
import fr.familia.app.feature.events.album.EventAlbumDestination
import fr.familia.app.feature.events.album.EventAlbumRoute
import fr.familia.app.feature.events.detail.EventDetailRoute
import fr.familia.app.feature.events.edit.EventEditRoute
import fr.familia.app.feature.recipes.RecipeDetailDestination

/**
 * An event: its page, its album and its form. Called by the NavHost of FamiliaApp.
 * [viewingAs]: the admin looks through a member's eyes (no photo book then); [confirm]: « C'est enregistré » at the bottom.
 */
fun NavGraphBuilder.eventsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
    viewingAs: Boolean,
    confirm: (Confirmation) -> Unit,
) {
    composable<EventDetailDestination> { entry ->
        val eventId = entry.toRoute<EventDetailDestination>().eventId
        EventDetailRoute(
            container = container,
            currentMember = currentMember,
            eventId = eventId,
            onEdit = { navController.navigate(EventEditDestination(eventId)) },
            onOpenAlbum = { navController.navigate(EventAlbumDestination(eventId)) },
            onOpenRecipe = ({ id -> navController.navigate(RecipeDetailDestination(id)) }),
            onOpenPoll = { id -> navController.navigate(PollDetailDestination(id)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<EventAlbumDestination> { entry ->
        val route = entry.toRoute<EventAlbumDestination>()
        val eventId = route.eventId
        EventAlbumRoute(
            container = container,
            currentMember = currentMember,
            eventId = eventId,
            startPhotoId = route.photoId,
            onBack = { navController.popBackStack() },
            onMakeBook = if (!viewingAs) {
                { navController.navigate(PhotoBookDestination(PhotoBookDestination.EVENT, eventId)) }
            } else {
                null
            },
        )
    }
    composable<EventEditDestination> { entry ->
        val destination = entry.toRoute<EventEditDestination>()
        EventEditRoute(
            container = container,
            currentMember = currentMember,
            eventId = destination.eventId,
            prefillTitle = destination.title,
            prefillDate = destination.date?.let(java.time.LocalDate::ofEpochDay),
            onDone = { confirmation ->
                // A deleted event has no detail left: back to the planning.
                val deleted = confirmation == Confirmation.Deleted
                if (!deleted || !navController.popBackStack<EventDetailDestination>(inclusive = true)) {
                    navController.popBackStack()
                }
                confirm(confirmation)
            },
            onBack = { navController.popBackStack() },
        )
    }
}
