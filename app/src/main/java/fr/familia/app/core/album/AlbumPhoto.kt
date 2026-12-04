package fr.familia.app.core.album

import fr.familia.app.core.model.Member
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.Instant

/**
 * A photo of an album: the photos of a trip (récit 15), and later of an event (récit 41). The
 * album lives in [folder], for example `trips/{tripId}`: its records are in Firestore at
 * `{folder}/photos/{authorId}_{slot}` and its files in Storage at [photoPath] and [thumbnailPath].
 * Each member has [MAX_PER_MEMBER] numbered places in an album; [slot] is one of them, so the
 * security rules cap the photos per person without counting them.
 */
data class AlbumPhoto(
    val folder: String,
    val authorId: String,
    /** Kept so the photo stays signed once its author has left. */
    val authorName: String,
    val slot: Int,
    /** Null just after this phone sent it, until the server time arrives. */
    val createdAt: Instant?,
    /** When it was taken, from the EXIF of the file sent; null for older photos or without EXIF. */
    val takenAt: Instant? = null,
    /** The step of a trip it was added from (récit 104, règle 31); null for older photos and other albums. */
    val stepId: String? = null,
    /** A video (places 31 and 32): its length; null for a photo. */
    val videoMs: Long? = null,
) {
    val id: String get() = photoId(authorId, slot)
    val photoPath: String get() = "$folder/$authorId/$slot.jpg"
    val thumbnailPath: String get() = "$folder/$authorId/$slot-thumb.jpg"
    val isVideo: Boolean get() = slot in VIDEO_SLOTS
    /** The MP4 of a video, reduced on the phone (récit 120). */
    val videoPath: String get() = "$folder/$authorId/$slot.mp4"

    companion object {
        /** As the security rules allow (firestore.rules and storage.rules). */
        const val MAX_PER_MEMBER = 30

        /** The two videos of each member in an album of an event or a trip: places 31 and 32 (firestore.rules). */
        val VIDEO_SLOTS: IntRange = 31..32
        const val MAX_VIDEOS_PER_MEMBER = 2

        fun photoId(authorId: String, slot: Int): String = "${authorId}_$slot"

        /** The free places of a member, smallest first, given the places already [taken], out of [max]. */
        fun freeSlots(taken: Collection<Int>, max: Int = MAX_PER_MEMBER): List<Int> = (1..max).filterNot { it in taken }
    }
}

/** The day it was taken, else the day it was added (récit 36). */
val AlbumPhoto.shotAt: Instant? get() = takenAt ?: createdAt

/** Newest first; a photo just sent from this phone, with no server time yet, comes first. */
val albumPhotoOrder: Comparator<AlbumPhoto> =
    compareByDescending<AlbumPhoto> { it.createdAt ?: Instant.MAX }.thenBy { it.id }

/** The photo records of the albums. The files are sent and removed through PhotoStorage. */
interface AlbumPhotoRepository {
    /** The photos of the album in [folder], in [albumPhotoOrder], updated live. */
    fun observePhotos(folder: String): Flow<List<AlbumPhoto>>

    /**
     * The videos of the album in [folder] (places 31 and 32), in [albumPhotoOrder], updated live.
     * [observePhotos] never gives them, so the films, the slideshows and the books stay made of photos.
     */
    fun observeVideos(folder: String): Flow<List<AlbumPhoto>> = flowOf(emptyList())

    /**
     * Records the video of [slot] (31 or 32), [durationMs] long, signed by [me]: written before its
     * files, which follow in the background (récit 120), so its place is taken at once.
     */
    suspend fun addVideo(folder: String, slot: Int, me: Member, durationMs: Long): Unit = throw UnsupportedOperationException()

    /** Records a photo whose files are already in Storage, signed by [me]. */
    suspend fun addPhoto(folder: String, slot: Int, me: Member)

    /** The same, with the moment it was taken when the file said so. */
    suspend fun addPhoto(folder: String, slot: Int, me: Member, takenAt: Instant?) = addPhoto(folder, slot, me)

    /** The same, added from the step [stepId] of a trip (récit 104); only a trip album has steps. */
    suspend fun addPhoto(folder: String, slot: Int, me: Member, takenAt: Instant?, stepId: String?) = addPhoto(folder, slot, me, takenAt)

    /** Removes the record of a photo. The caller removes its two files from Storage first. */
    suspend fun deletePhoto(photo: AlbumPhoto)
}
