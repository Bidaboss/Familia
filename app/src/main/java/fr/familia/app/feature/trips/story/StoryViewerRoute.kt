package fr.familia.app.feature.trips.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.viewas.ViewAsContainer
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.storyPlace
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/**
 * ▶ of the screen Stories (lot 2): the viewer of the gazette for [story] of the trip [tripId], with
 * its J'aime and comments. In « Voir comme », it only reads.
 */
@Composable
fun TripStoryViewer(container: AppContainer?, me: Member, tripId: String, story: TripStory, onClose: () -> Unit) {
    val trips = container?.tripRepository
    val trip by remember(trips, tripId) { trips?.observeTrip(tripId)?.catch { emit(null) } ?: flowOf<Trip?>(null) }.collectAsState(initial = null)
    val steps by remember(trips, tripId) { trips?.observeSteps(tripId)?.catch { emit(emptyList()) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val albums = container?.albumPhotoRepository
    val album by remember(albums, tripId) { albums?.observePhotos(tripAlbumFolder(tripId))?.catch { emit(emptyList()) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val members = container?.memberRepository
    val family by remember(members) { members?.observeFamily()?.catch { } ?: flowOf<Family?>(null) }.collectAsState(initial = null)
    val readOnly = container is ViewAsContainer
    val env = remember(container, me, readOnly) {
        container?.gazetteThreadRepository?.let { FeedSocialEnv(it, container.gazetteCommentRepository, me, readOnly, container) }
    }
    val shownTrip = trip ?: return
    val shownFamily = family ?: Family(emptyList(), listOf(me))
    val shown = StoryElements.shown(shownTrip, story, album, storyPlace(shownTrip, steps, story.day))
    // Récit 151, écran G: the traces shared that day close the story.
    val traces = fr.familia.app.feature.trips.trace.rememberSharedTraces(container, tripId, story.day)
    val colors = remember(shownTrip.participantIds) { fr.familia.app.feature.trips.trace.SharedTraces.colorsOf(shownTrip.participantIds) }
    StoryViewer(shown, FeedContext(me, shownFamily, LocalDate.now(FAMILY_ZONE), readOnly), env, onClose, traces = traces, traceColors = colors)
}
