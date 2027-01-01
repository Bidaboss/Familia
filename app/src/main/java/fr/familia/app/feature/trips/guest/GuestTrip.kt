package fr.familia.app.feature.trips.guest

import fr.familia.app.core.theme.FamRadius
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.CommentPage
import fr.familia.app.core.data.TripEndFilm
import fr.familia.app.core.data.TripEndFilms
import fr.familia.app.core.data.TripFilm
import fr.familia.app.core.data.TripFilms
import fr.familia.app.core.family.familyTagOf
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.photo.PrefetchPhotoLink
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.opensFullScreen
import fr.familia.app.core.photo.rememberFullScreenPhotos
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.SectionLabel
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.video.VideoPlayerSheet
import fr.familia.app.core.video.VideoThumbnail
import fr.familia.app.feature.albums.albumCommentThreads
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Plusieurs familles (DEV-9): a trip of another family that the member follows as a guest. */
@Serializable
data class GuestTripDestination(val familyId: String, val tripId: String)

/** A guest trip of a tapped notification, in the one string the app passes on: « famille/voyage » (no « / » in an id). */
fun guestTripLink(familyId: String, tripId: String): String = "$familyId/$tripId"

/** The page of [link] when it is a guest trip (see [guestTripLink]), else null: a trip of the open family. */
fun guestTripOf(link: String): GuestTripDestination? {
    val parts = link.split('/')
    return if (parts.size == 2 && parts.all { it.isNotBlank() }) GuestTripDestination(parts[0], parts[1]) else null
}

/**
 * A trip of another family, for one of its followers there (a guest, DEV-9): its dates, its steps,
 * its photos, and the one thread of its photos where both families comment. Read only, but for the
 * comments: the trip belongs to its family. Nothing else of that family is shown.
 */
@Composable
fun GuestTripRoute(container: AppContainer?, currentMember: Member, familyId: String, tripId: String, onBack: () -> Unit) {
    // L'admin, 12/12: the guest sees the trip as its family does (same screen), but for what is
    // personal (Valise, Documents, notes vocales, « À prévoir », stories). Its photos, films and
    // the one thread of comments open on the page of the album below.
    var album by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (album) {
        androidx.activity.compose.BackHandler { album = false }
        GuestTripAlbumRoute(container, currentMember, familyId, tripId, onBack = { album = false })
        return
    }
    val other = remember(container, familyId) { container?.forFamily(familyId) }
    val guestPhotos = remember(container, familyId, tripId) { container?.guestTripPhotos(familyId, tripId) }
    // The guest in that family: an id of their own, in no list of the trip, so nothing is theirs to change.
    val me = remember(currentMember) { currentMember.copy(id = "guest:" + (currentMember.uid ?: currentMember.id), isAdmin = false) }
    CompositionLocalProvider(LocalPhotoStorage provides (guestPhotos ?: other?.photoStorage ?: LocalPhotoStorage.current)) {
        fr.familia.app.feature.trips.detail.TripDetailRoute(
            container = other,
            currentMember = me,
            tripId = tripId,
            onEditTrip = {},
            onAddStep = {},
            onEditStep = {},
            onSeePhotos = { album = true },
            onBack = onBack,
            onOpenPhoto = { album = true },
            guestPeople = { container?.guestTripPeople(familyId, tripId).orEmpty() },
        )
    }
}

/** The photos, films and the one thread of comments of a shared trip, for its guest (DEV-9). */
@Composable
fun GuestTripAlbumRoute(container: AppContainer?, currentMember: Member, familyId: String, tripId: String, onBack: () -> Unit) {
    val other = remember(container, familyId) { container?.forFamily(familyId) }
    val trips = other?.tripRepository
    val trip by remember(trips, tripId) { trips?.observeTrip(tripId)?.safe(null) ?: flowOf(null) }.collectAsStateWithLifecycle(null)
    val steps by remember(trips, tripId) { trips?.observeSteps(tripId)?.safe(emptyList()) ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(emptyList())
    val photosRepo = other?.albumPhotoRepository
    val photos by remember(photosRepo, tripId) {
        photosRepo?.observePhotos(tripAlbumFolder(tripId))?.safe(emptyList()) ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    // The thread of the newest day of photos: where the album's comment goes, as in the family.
    val threadId = albumCommentThreads(tripAlbumFolder(tripId), photos).firstOrNull()?.threadId
    val commentsRepo = other?.gazetteCommentRepository
    val comments by remember(commentsRepo, threadId) {
        val empty = CommentPage(emptyList(), false)
        val page: Flow<CommentPage>? = if (threadId != null) commentsRepo?.observe(threadId, 50)?.safe(empty) else null
        page ?: flowOf(empty)
    }.collectAsStateWithLifecycle(CommentPage(emptyList(), false))
    var myFamily by remember { mutableStateOf("") }
    LaunchedEffect(container) { myFamily = container?.let { familyTagOf(it, it.openFamilyId).name }.orEmpty() }
    val scope = rememberCoroutineScope()
    val uid = currentMember.uid
    val films by remember(other, tripId) {
        other?.tripFilmRepository?.observe(tripId)?.safe(emptyList()) ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val endFilm by remember(other, tripId) {
        other?.tripEndFilmRepository?.observe(tripId)?.safe(null) ?: flowOf(null)
    }.collectAsStateWithLifecycle(null)
    // Storage knows only the members of the trip's family: a guest's files come through the server.
    val guestPhotos = remember(container, familyId, tripId) { container?.guestTripPhotos(familyId, tripId) }
    CompositionLocalProvider(LocalPhotoStorage provides (guestPhotos ?: other?.photoStorage ?: LocalPhotoStorage.current)) {
        GuestTripScreen(
            tripId = tripId,
            trip = trip,
            steps = steps,
            photos = photos,
            films = films,
            endFilm = endFilm,
            comments = comments.comments.map { GuestComment(it.id, it.authorName, it.text) },
            canComment = threadId != null && uid != null && commentsRepo != null,
            onBack = onBack,
            onSend = { text ->
                val id = threadId ?: return@GuestTripScreen
                val repo = commentsRepo ?: return@GuestTripScreen
                val me = guestAuthor(uid ?: return@GuestTripScreen, currentMember.firstName, myFamily)
                scope.launch {
                    try {
                        repo.add(id, text, me)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Refused or offline: Firestore sends it later, or the trip is no longer followed.
                    }
                }
            },
        )
    }
}

/** A guest signs « guest:{uid} » (the rules check it), with their first name and their family. */
internal fun guestAuthor(uid: String, firstName: String, familyName: String): Member = Member(
    id = "guest:$uid",
    firstName = listOf(firstName, familyName).filter { it.isNotBlank() }.joinToString(" · ").take(40),
    email = null,
    birthDate = null,
    householdId = "",
    profile = MemberProfile.Adult,
    isAdmin = false,
    parentIds = emptyList(),
    uid = uid,
)

private fun <T> Flow<T>.safe(fallback: T): Flow<T> = catch { e -> if (e is CancellationException) throw e else emit(fallback) }

/** A comment as the guest reads it: who (with their family when it is not the trip's) and what. */
data class GuestComment(val id: String, val author: String, val text: String)

@Composable
internal fun GuestTripScreen(
    tripId: String,
    trip: Trip?,
    steps: List<TripStep>,
    photos: List<AlbumPhoto>,
    films: List<TripFilm>,
    endFilm: TripEndFilm?,
    comments: List<GuestComment>,
    canComment: Boolean,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
) {
    val fullScreen = rememberFullScreenPhotos()
    var playing by rememberSaveable(key = "guest-trip-video") { mutableStateOf<String?>(null) }
    playing?.let { path -> VideoPlayerSheet(path, onClose = { playing = null }) }
    val stills = photos.filterNot { it.isVideo }.map { it.photoPath }
    GlassPage(title = trip?.title.orEmpty(), onBack = onBack) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (trip == null) {
                item(key = "gone") { Text(stringResource(R.string.guest_trip_gone), style = MaterialTheme.typography.bodyLarge) }
                return@LazyColumn
            }
            item(key = "head") {
                Column(Modifier.fillMaxWidth().creamGlass(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.guest_trip_dates, frenchDate(trip.startDate, "d MMMM"), frenchDate(trip.endDate, "d MMMM yyyy")),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(elidedStringResource(R.string.guest_trip_of, trip.creatorName), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (steps.isNotEmpty()) {
                item(key = "steps-title") { SectionLabel(stringResource(R.string.guest_trip_steps)) }
                steps.forEach { step ->
                    item(key = "step-${step.id}") {
                        Column(Modifier.fillMaxWidth().creamGlass(16.dp).padding(14.dp)) {
                            Text(step.place, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Text(frenchDate(step.departDate, "EEEE d MMMM"), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (photos.isNotEmpty()) {
                item(key = "photos-title") { SectionLabel(stringResource(R.string.guest_trip_photos)) }
                photos.chunked(3).forEachIndexed { index, row ->
                    item(key = "photos-$index") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { photo ->
                                val tile = Modifier.weight(1f).aspectRatio(1f).clip(FamRadius.SmallShape)
                                if (photo.isVideo) {
                                    VideoThumbnail(photo.thumbnailPath, onPlay = { playing = photo.videoPath }, modifier = tile, durationMs = photo.videoMs)
                                } else {
                                    PrefetchPhotoLink(photo.photoPath)
                                    StorageImage(
                                        photo.thumbnailPath,
                                        stringResource(R.string.guest_trip_photo, stills.indexOf(photo.photoPath) + 1, stills.size),
                                        tile.opensFullScreen(fullScreen, stills, stills.indexOf(photo.photoPath).coerceAtLeast(0)),
                                    )
                                }
                            }
                            repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (films.isNotEmpty() || endFilm != null) {
                item(key = "films-title") { SectionLabel(stringResource(R.string.guest_trip_films)) }
                endFilm?.let { film ->
                    item(key = "film-end") {
                        GuestFilmRow(stringResource(R.string.guest_trip_end_film, film.authorName)) {
                            playing = TripEndFilms.path(tripId, film.authorId)
                        }
                    }
                }
                films.sortedBy { it.day }.forEach { film ->
                    item(key = "film-${film.id}") {
                        GuestFilmRow(stringResource(R.string.guest_trip_film_day, frenchDate(film.day, "EEEE d MMMM"), film.authorName)) {
                            playing = TripFilms.path(tripId, film.authorId, film.id)
                        }
                    }
                }
            }
            if (canComment || comments.isNotEmpty()) {
                item(key = "comments-title") { SectionLabel(stringResource(R.string.guest_trip_comments)) }
                comments.forEach { comment ->
                    item(key = "comment-${comment.id}") {
                        Column(Modifier.fillMaxWidth().creamGlass(16.dp).padding(12.dp)) {
                            Text(comment.author, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(comment.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            if (canComment) {
                item(key = "write") {
                    var text by rememberSaveable { mutableStateOf("") }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it.take(500) },
                            label = { Text(stringResource(R.string.guest_trip_write)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FamButton(stringResource(R.string.guest_trip_send), onClick = { onSend(text.trim()); text = "" }, enabled = text.isNotBlank())
                    }
                }
            }
        }
    }
}

/** A film of the trip, a touch plays it (its file comes through the server, as the photos). */
@Composable
private fun GuestFilmRow(label: String, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(FamRadius.CardShape).creamGlass(16.dp)
            .clickable(onClickLabel = stringResource(R.string.video_play), role = Role.Button, onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}
