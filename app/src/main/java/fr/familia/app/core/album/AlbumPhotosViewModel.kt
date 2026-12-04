package fr.familia.app.core.album

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.caresFor
import fr.familia.app.core.photo.BackgroundPhotoSender
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.photo.PhotoSendFinish
import fr.familia.app.core.photo.PhotoStorage
import fr.familia.app.core.photo.PhotoToSend
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.photo.UnreadablePhotoException
import fr.familia.app.core.photo.follow
import fr.familia.app.core.video.VideoNotReadableException
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooBigException
import fr.familia.app.core.video.VideoTooLongException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What the module of the album lets the current member do: a participant of the trip, or a
 * member who said « je viens », adds photos; [canManage] removes any (the admin principal, or who
 * manages a recipe). [caredForIds] are the children whose photos [me] removes too, as one of their
 * responsible adults or a chef de famille of their household (récit 121, [caresFor]); never the
 * photo of another adult. [me] is null when the member is unknown, or the album is gone.
 */
data class AlbumRights(
    val me: Member?,
    val canAdd: Boolean,
    val canManage: Boolean,
    val caredForIds: Set<String> = emptySet(),
)

/** The children of [family] whose album photos [me] removes (récit 121), as the rules check. */
fun albumCaredForIds(family: Family, me: Member): Set<String> =
    family.members.filter { caresFor(me, it) }.mapTo(mutableSetOf()) { it.id }

/** What went wrong with the last photos, said under the photos until the next try. */
enum class PhotoProblem {
    /** A photo could not be sent (network): the others went on. */
    SendFailed,

    /** The chosen file is not a picture the phone can read. */
    Unreadable,

    /** The server refused the photo: retrying will not help, someone must look. */
    Refused,

    /** More photos were chosen than places left: only the first ones were kept. */
    TooMany,
    RemoveFailed,

    /** A video over 1 min 30 (récit 120): it was not sent. */
    VideoTooLong,

    /** A video still over 20 Mo once reduced: it was not sent. */
    VideoTooBig,

    /** More videos were chosen than the 2 places of videos: only the first ones were kept. */
    TooManyVideos,
}

data class AlbumPhotosUiState(
    val photos: List<AlbumPhoto> = emptyList(),
    val currentMemberId: String = "",
    /** Adds photos of their own. */
    val canAdd: Boolean = false,
    /** Removes any photo of the album. */
    val canManage: Boolean = false,
    /** The children whose photos this member removes too (récit 121). */
    val caredForIds: Set<String> = emptySet(),
    /** Photos of this phone still being sent. */
    val sending: Int = 0,
    val problem: PhotoProblem? = null,
    /** Places of each member in this album: 30 for a trip or an event, 3 for a recipe. */
    val maxPerMember: Int = AlbumPhoto.MAX_PER_MEMBER,
    /** Photos of this send already gone, out of [sent] + [sending]: the bar of progress. */
    val sent: Int = 0,
    /** The videos of the album (places 31 and 32), newest first; never in [photos]. */
    val videos: List<AlbumPhoto> = emptyList(),
    /** This member may add videos here (an album of an event or a trip, outside « Voir comme »). */
    val canAddVideos: Boolean = false,
    /** A video being reduced on this phone, from 0 to 1; null when none. */
    val videoProgress: Float? = null,
    /** Places of videos taken by videos still being reduced. */
    val videosPreparing: Int = 0,
) {
    /** Photos and videos together, newest first: the grid of the album. */
    val items: List<AlbumPhoto>
        get() = if (videos.isEmpty()) photos else (photos + videos).sortedWith(albumPhotoOrder)

    /** Places of videos left to this member, out of 2. */
    val videoPlacesLeft: Int
        get() = if (!canAddVideos) 0 else (AlbumPhoto.MAX_VIDEOS_PER_MEMBER - videos.count { it.authorId == currentMemberId } - videosPreparing).coerceAtLeast(0)

    /** From 0 to 1, for the bar of progress. */
    val sendProgress: Float
        get() = if (sending == 0) 0f else sent.toFloat() / (sent + sending)

    /** Places left to this member, the photos being sent included. */
    val placesLeft: Int
        get() = (maxPerMember - photos.count { it.authorId == currentMemberId } - sending).coerceAtLeast(0)

    /** Its author, a responsible adult of the child who added it, or who manages the album (récit 121). */
    fun canRemove(photo: AlbumPhoto): Boolean =
        photo.authorId == currentMemberId || canManage || photo.authorId in caredForIds
}

/**
 * The photos of one album. A member who may add photos adds up to 30 of their own; each is
 * reduced on the phone (about 300 KB, and a 30 KB thumbnail) and sent to Storage before its
 * record is written, so the family never sees an empty photo.
 */
class AlbumPhotosViewModel(
    private val photos: AlbumPhotoRepository?,
    rights: Flow<AlbumRights>?,
    private val uploader: PhotoUploader?,
    private val storage: PhotoStorage?,
    private val currentMemberId: String,
    private val folder: String,
    private val writeTimeoutMillis: Long = 4_000,
    private val maxPerMember: Int = AlbumPhoto.MAX_PER_MEMBER,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    /** [AlbumSends.shared] in the app, so leaving the screen never stops a send; else this screen's own. */
    sends: AlbumSends? = null,
    /** Reduces and sends the videos (récit 120); null where an album takes none (recipes, « Voir comme »). */
    private val videos: VideoPublisher? = null,
    /** Sends each photo and writes its record in the background, even once the app is closed (AUDIT-8). */
    private val background: BackgroundPhotoSender? = null,
) : ViewModel() {

    private val sends: AlbumSends = sends ?: AlbumSends(viewModelScope)

    private val queueKey = "album_queue_$folder"

    /**
     * Photos chosen and not sent yet, kept with the screen: Android may stop the app while the
     * gallery is open, or while a long list of photos goes. They leave once sent, or refused.
     */
    private var queue: List<String>
        get() = savedState.get<ArrayList<String>>(queueKey).orEmpty()
        set(value) {
            savedState[queueKey] = ArrayList(value)
        }

    /** The step each photo of [queue] was chosen from, in a trip (récit 104), kept with the queue. */
    private var queueSteps: Map<String, String>
        get() = savedState.get<HashMap<String, String>>("album_steps_$folder").orEmpty()
        set(value) {
            savedState["album_steps_$folder"] = HashMap(value)
        }

    /** Photos of [queue] that wait for the album to be read (the app has just been reopened). */
    private var waiting: List<String> = queue

    private var me: Member? = null

    /** Places still held by sends in the background, those started before the app was closed included. */
    private var pendingSlots: Set<Int> = emptySet()
    private val empty = AlbumPhotosUiState(currentMemberId = currentMemberId, maxPerMember = maxPerMember)

    val uiState: StateFlow<AlbumPhotosUiState> =
        if (photos == null || rights == null) {
            MutableStateFlow(empty) // Firebase not configured (previews).
        } else {
            combine(
                photos.observePhotos(folder),
                photos.observeVideos(folder),
                rights,
                this.sends.progress(folder),
                background?.pendingAlbumSlots(folder, currentMemberId) ?: flowOf(emptySet()),
            ) { list, videoList, r, progress, pending ->
                pendingSlots = pending
                me = r.me
                if (r.me != null && r.canAdd && waiting.isNotEmpty()) {
                    val ready = waiting
                    waiting = emptyList()
                    send(ready, list, r.me)
                }
                if (r.me == null) {
                    empty
                } else {
                    AlbumPhotosUiState(
                        photos = list,
                        currentMemberId = currentMemberId,
                        canAdd = r.canAdd,
                        canManage = r.canManage,
                        caredForIds = r.caredForIds,
                        sending = progress.slots.size,
                        problem = progress.problem,
                        maxPerMember = maxPerMember,
                        sent = progress.done,
                        videos = videoList,
                        canAddVideos = videos != null && r.canAdd,
                        videoProgress = progress.videoProgress,
                        videosPreparing = progress.videoSlots.size,
                    )
                }
            }
                // The screen of the module says when it cannot be read; here, simply no photos.
                .catch { e -> if (e is CancellationException) throw e else emit(empty) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), empty)
        }

    /**
     * Sends the photos chosen on the phone ([sources] are content URIs), one after the other, each
     * in a free place of this member. Beyond the places left, the extra photos are not sent.
     */
    fun addPhotos(sources: List<String>) = addPhotos(sources, null)

    /** The same, from the step [stepId] of a trip: the photos are filed under it (récit 104, règle 31). */
    fun addPhotos(sources: List<String>, stepId: String?) {
        if (photos == null || uploader == null || sources.isEmpty()) return
        if (stepId != null) queueSteps = queueSteps + sources.associateWith { stepId }
        val member = me
        if (member == null) {
            // The album is not read yet (the app has just been reopened on the gallery's answer).
            queue = (queue + sources).distinct()
            waiting = (waiting + sources).distinct()
            return
        }
        val state = uiState.value
        if (!state.canAdd) return
        send(sources, state.photos, member)
    }

    private fun send(sources: List<String>, album: List<AlbumPhoto>, member: Member) {
        val repo = photos ?: return
        val upload = uploader ?: return
        val taken = album.filter { it.authorId == member.id }.map { it.slot }.toSet() + sends.current(folder).slots + pendingSlots
        val chosen = sources.zip(AlbumPhoto.freeSlots(taken, maxPerMember))
        queue = (queue + chosen.map { it.first }).distinct() - sources.drop(chosen.size).toSet()
        queueSteps = queueSteps - sources.drop(chosen.size).toSet()
        if (chosen.isEmpty()) {
            sends.setProblem(folder, PhotoProblem.TooMany)
            return
        }
        sends.start(folder, chosen.map { it.second })
        sends.setProblem(folder, if (chosen.size < sources.size) PhotoProblem.TooMany else null)
        // Not on the screen's scope: leaving the album never stops the photos (the evening of a party).
        sends.launch {
            // Three photos at a time: while one is sent, the next ones are reduced (l'envoi un par un
            // laissait le réseau et le processeur à tour de rôle au repos).
            val atOnce = Semaphore(PHOTOS_AT_ONCE)
            if (background != null) {
                for ((source, slot) in chosen) launch { sendInBackground(background, atOnce, source, slot, member) }
                return@launch
            }
            for ((source, slot) in chosen) launch { atOnce.withPermit {
                val photo = AlbumPhoto(folder, member.id, member.firstName, slot, createdAt = null)
                try {
                    val takenAt = upload.takenAt(source)
                    upload.upload(source, photo.photoPath, photo.thumbnailPath)
                    // The files are there: the record may wait offline, Firestore sends it later.
                    val stepId = queueSteps[source]
                    withTimeoutOrNull(writeTimeoutMillis) {
                        if (stepId == null) repo.addPhoto(folder, slot, member, takenAt) else repo.addPhoto(folder, slot, member, takenAt, stepId)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    sends.setProblem(folder, problemOf(e))
                } finally {
                    queue = queue - source
                    queueSteps = queueSteps - source
                    sends.finish(folder, slot)
                }
            } }
        }
    }

    /**
     * One photo handed to a work of WorkManager (AUDIT-8): reduced here, three at a time, then sent
     * and written by the work even once the app is closed. Its place stays held while it goes.
     */
    private suspend fun sendInBackground(sender: BackgroundPhotoSender, atOnce: Semaphore, source: String, slot: Int, member: Member) {
        val upload = uploader ?: return
        val photo = AlbumPhoto(folder, member.id, member.firstName, slot, createdAt = null)
        try {
            val sendId = atOnce.withPermit {
                val finish = PhotoSendFinish.AlbumPhoto(folder, slot, member.id, member.firstName, upload.takenAt(source), queueSteps[source])
                sender.start(listOf(PhotoToSend(source, photo.photoPath, photo.thumbnailPath)), finish)
            }
            // Kept on the phone from here: a new start of the app does not choose it again.
            queue = queue - source
            when ((sender.follow(sendId) as? BackgroundSendState.Failed)?.reason) {
                BackgroundSendFailure.Refused -> sends.setProblem(folder, PhotoProblem.Refused)
                BackgroundSendFailure.Failed -> sends.setProblem(folder, PhotoProblem.SendFailed)
                null -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            sends.setProblem(folder, problemOf(e))
        } finally {
            queue = queue - source
            queueSteps = queueSteps - source
            sends.finish(folder, slot)
        }
    }

    private fun problemOf(e: Exception): PhotoProblem = when (e) {
        is UnreadablePhotoException -> PhotoProblem.Unreadable
        is PhotoRefusedException -> PhotoProblem.Refused
        else -> PhotoProblem.SendFailed
    }

    /**
     * Adds the videos chosen on the phone ([sources] are content URIs), in the 2 places of videos of
     * this member: each is reduced here (720p, 1 min 30 and 20 Mo at most), then its record is
     * written and its files go in the background, even once the app is closed (VideoUploads). Until
     * they arrive, the album shows « La vidéo arrive ».
     */
    fun addVideos(sources: List<String>) {
        val repo = photos ?: return
        val publisher = videos ?: return
        val member = me ?: return
        val state = uiState.value
        if (!state.canAddVideos || sources.isEmpty()) return
        val taken = state.videos.filter { it.authorId == member.id }.map { it.slot }.toSet() + sends.current(folder).videoSlots
        val free = AlbumPhoto.VIDEO_SLOTS.filterNot { it in taken }
        val chosen = sources.zip(free)
        sends.setProblem(folder, if (chosen.size < sources.size) PhotoProblem.TooManyVideos else null)
        if (chosen.isEmpty()) return
        sends.startVideos(folder, chosen.map { it.second })
        // Not on the screen's scope: leaving the album never stops a video being reduced.
        sends.launch {
            // One at a time: reducing a video takes the whole processor of the phone.
            for ((source, slot) in chosen) {
                try {
                    val prepared = publisher.prepare(source) { sends.videoProgress(folder, it) }
                    val video = AlbumPhoto(folder, member.id, member.firstName, slot, createdAt = null, videoMs = prepared.durationMs)
                    // The record first, then the files (as in the gazette): offline it waits in the queue.
                    withTimeoutOrNull(writeTimeoutMillis) { repo.addVideo(folder, slot, member, prepared.durationMs) }
                    publisher.send(prepared, video.videoPath, video.thumbnailPath, "$folder/photos/${video.id}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    sends.setProblem(
                        folder,
                        when (e) {
                            is VideoTooLongException -> PhotoProblem.VideoTooLong
                            is VideoTooBigException -> PhotoProblem.VideoTooBig
                            is VideoNotReadableException -> PhotoProblem.Unreadable
                            is PhotoRefusedException -> PhotoProblem.Refused
                            else -> PhotoProblem.SendFailed
                        },
                    )
                } finally {
                    sends.finishVideo(folder, slot)
                }
            }
        }
    }

    /**
     * Removes a photo: its two files first, then its record, so nobody sees a broken photo. A
     * responsible adult removing the photo of a child removes the record only: Storage cannot check
     * who looks after a child, so the server removes the files after the record (récit 121,
     * onEventPhotoDeleted and onTripPhotoDeleted, which run for every photo of those albums).
     */
    fun removePhoto(photo: AlbumPhoto) {
        val repo = photos ?: return
        val state = uiState.value
        if (!state.canRemove(photo)) return
        sends.setProblem(folder, null)
        viewModelScope.launch {
            try {
                storage?.takeIf { photo.authorId == currentMemberId || state.canManage }?.let { files ->
                    for (path in listOf(if (photo.isVideo) photo.videoPath else photo.photoPath, photo.thumbnailPath)) {
                        // Already gone (a send cut in the middle): nothing to remove.
                        runCatching { files.delete(path) }.onFailure { if (it is CancellationException) throw it }
                    }
                }
                withTimeoutOrNull(writeTimeoutMillis) { repo.deletePhoto(photo) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sends.setProblem(folder, PhotoProblem.RemoveFailed)
            }
        }
    }

    fun dismissProblem() {
        sends.setProblem(folder, null)
    }
}

/** The actions of the photo views for [viewModel], given once per ViewModel. */
@Composable
fun rememberPhotoActions(viewModel: AlbumPhotosViewModel, onSeeAll: () -> Unit = {}): PhotoActions =
    remember(viewModel, onSeeAll) {
        PhotoActions(
            onAdd = viewModel::addPhotos,
            onAddVideos = viewModel::addVideos,
            onRemove = viewModel::removePhoto,
            onSeeAll = onSeeAll,
            onDismissProblem = viewModel::dismissProblem,
        )
    }

/** How many photos of one choice are reduced and sent together. */
private const val PHOTOS_AT_ONCE = 3
