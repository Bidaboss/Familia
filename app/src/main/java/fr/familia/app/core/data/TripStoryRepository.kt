package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import fr.familia.app.core.model.Member
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate

/*
 * La story du jour (récit 142): ONE story a day for the whole trip, at trips/{tripId}/stories/{day}.
 * The first participant who shares it creates it with the caption of the day; the next ones of that
 * day add their photos and videos to it, never a second story. 10 elements at most, 2 videos among
 * them. Each removes their own; the creator changes the caption and removes the whole story. The
 * photos are those of the album of the trip, by id, and stay in it; the files of a video are at
 * trips/{tripId}/stories/{memberId}/{id}.mp4 and {id}-thumb.jpg (storage.rules).
 */

/** A video of a story: its id, when it was taken, how long it lasts. */
data class StoryVideo(val id: String, val takenAt: Instant?, val seconds: Int)

/** What one member put in a story. */
data class StoryEntry(val name: String, val photoIds: List<String>, val videos: List<StoryVideo>) {
    val size: Int get() = photoIds.size + videos.size
}

data class TripStory(
    val day: LocalDate,
    val authorId: String,
    val authorName: String,
    val caption: String,
    /** By member id, in the order they were written. */
    val entries: Map<String, StoryEntry>,
    val createdAt: Instant?,
) {
    val photoCount: Int get() = entries.values.sumOf { it.photoIds.size }
    val videoCount: Int get() = entries.values.sumOf { it.videos.size }
    val size: Int get() = photoCount + videoCount
}

object TripStories {
    /** As the rules allow (firestore.rules and storage.rules). */
    const val MAX_ELEMENTS = 10
    const val MAX_VIDEOS = 2
    const val MAX_CAPTION = 280
    const val MAX_VIDEO_SECONDS = 90
    const val MAX_VIDEO_BYTES = 20L * 1024 * 1024

    fun videoPath(tripId: String, memberId: String, videoId: String): String = "trips/$tripId/stories/$memberId/$videoId.mp4"

    fun thumbnailPath(tripId: String, memberId: String, videoId: String): String = "trips/$tripId/stories/$memberId/$videoId-thumb.jpg"

    /** The gazette thread of its J'aime and comments. */
    fun threadId(tripId: String, day: LocalDate): String = "story:$tripId:$day"

    /**
     * The entries once [memberId] adds [photoIds] and [videos] to their own, each once: null when
     * the story would hold more than 10 elements or 2 videos, or nothing new is added.
     */
    fun withAdded(entries: Map<String, StoryEntry>, memberId: String, name: String, photoIds: List<String>, videos: List<StoryVideo>): Map<String, StoryEntry>? {
        val own = entries[memberId] ?: StoryEntry(name, emptyList(), emptyList())
        val newPhotos = photoIds.distinct().filter { it !in own.photoIds }
        val newVideos = videos.distinctBy { it.id }.filter { v -> own.videos.none { it.id == v.id } }
        if (newPhotos.isEmpty() && newVideos.isEmpty()) return null
        val next = entries + (memberId to StoryEntry(name, own.photoIds + newPhotos, own.videos + newVideos))
        val total = next.values.sumOf { it.size }
        val videoTotal = next.values.sumOf { it.videos.size }
        return if (total > MAX_ELEMENTS || videoTotal > MAX_VIDEOS) null else next
    }

    /** The entries once [memberId] loses [photoIds] and [videoIds]; an entry left empty goes. */
    fun withRemoved(entries: Map<String, StoryEntry>, memberId: String, photoIds: Set<String>, videoIds: Set<String>): Map<String, StoryEntry> {
        val own = entries[memberId] ?: return entries
        val left = own.copy(photoIds = own.photoIds.filter { it !in photoIds }, videos = own.videos.filter { it.id !in videoIds })
        return if (left.size == 0) entries - memberId else entries + (memberId to left)
    }

    /** How many elements may still be added to [story] (null: no story yet). */
    fun room(story: TripStory?): Int = MAX_ELEMENTS - (story?.size ?: 0)

    internal fun encode(entries: Map<String, StoryEntry>): Map<String, Any> = entries.mapValues { (_, e) ->
        mapOf(
            "name" to e.name,
            "photos" to e.photoIds,
            "videos" to e.videos.map { v ->
                mapOf(
                    "id" to v.id,
                    "takenAt" to v.takenAt?.let { Timestamp(it.epochSecond, it.nano) },
                    "seconds" to v.seconds.toLong(),
                )
            },
        )
    }

    @Suppress("UNCHECKED_CAST")
    internal fun decode(items: Any?): Map<String, StoryEntry> {
        val map = items as? Map<String, Any?> ?: return emptyMap()
        return map.mapNotNull { (memberId, raw) ->
            val entry = raw as? Map<String, Any?> ?: return@mapNotNull null
            val photos = (entry["photos"] as? List<*>).orEmpty().filterIsInstance<String>()
            val videos = (entry["videos"] as? List<*>).orEmpty().mapNotNull { v ->
                val video = v as? Map<String, Any?> ?: return@mapNotNull null
                StoryVideo(
                    id = video["id"] as? String ?: return@mapNotNull null,
                    takenAt = (video["takenAt"] as? Timestamp)?.toDate()?.toInstant(),
                    seconds = (video["seconds"] as? Number)?.toInt() ?: return@mapNotNull null,
                )
            }
            memberId to StoryEntry((entry["name"] as? String).orEmpty(), photos, videos)
        }.toMap()
    }
}

/** How sharing ended. */
enum class StoryShare {
    /** The story of the day did not exist: ours is it, with its caption. */
    Created,

    /** Someone shared the day first: our photos and videos were added to their story. */
    Added,

    /** Nothing could be added: the story is full (10 elements, 2 videos), or it held them already. */
    Full,
}

interface TripStoryRepository {
    /** The stories of the trip, live, the most recent day first; none when they cannot be read. */
    fun observe(tripId: String): Flow<List<TripStory>>

    /**
     * Shares [photoIds] and [videos] of [me] for [day]: creates the story with [caption] when there
     * is none, adds to it otherwise (the caption of the creator stays). The files of the videos are
     * sent apart (VideoUploads), they may arrive after.
     */
    suspend fun share(tripId: String, me: Member, day: LocalDate, caption: String, photoIds: List<String>, videos: List<StoryVideo>): StoryShare

    /** Takes out of the entry of [memberId] what is named: mine, or a child's, or anyone's for the admin. */
    suspend fun remove(tripId: String, day: LocalDate, memberId: String, photoIds: Set<String>, videoIds: Set<String>)

    /** The creator changes the caption of the day. */
    suspend fun setCaption(tripId: String, day: LocalDate, caption: String)

    /** The creator (or the admin principal) removes the whole story; its photos stay in the album. */
    suspend fun delete(tripId: String, day: LocalDate)
}

class FirestoreTripStoryRepository(private val db: FamilyRoot) : TripStoryRepository {

    private fun stories(tripId: String) = db.collection("trips").document(tripId).collection("stories")

    override fun observe(tripId: String): Flow<List<TripStory>> = callbackFlow {
        val registration = stories(tripId).meteredListener("TripStoryRepository:158") { snapshot, error ->
            if (error != null) {
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    trySend(emptyList())
                    close()
                } else {
                    close(error)
                }
                return@meteredListener
            }
            trySend(
                snapshot?.documents.orEmpty().mapNotNull { doc ->
                    TripStory(
                        day = runCatching { LocalDate.parse(doc.id) }.getOrNull() ?: return@mapNotNull null,
                        authorId = doc.getString("authorId") ?: return@mapNotNull null,
                        authorName = doc.getString("authorName").orEmpty(),
                        caption = doc.getString("caption").orEmpty(),
                        entries = TripStories.decode(doc.get("items")),
                        createdAt = doc.getTimestamp("createdAt")?.toDate()?.toInstant(),
                    )
                }.sortedByDescending { it.day },
            )
        }
        awaitClose { registration.remove() }
    }

    override suspend fun share(tripId: String, me: Member, day: LocalDate, caption: String, photoIds: List<String>, videos: List<StoryVideo>): StoryShare {
        require(caption.length <= TripStories.MAX_CAPTION)
        val ref = stories(tripId).document(day.toString())
        // A transaction: two participants of the same day never make two stories, nor lose a photo.
        return db.runTransaction<StoryShare> { tx ->
            val doc = tx.get(ref)
            val before = if (doc.exists()) TripStories.decode(doc.get("items")) else emptyMap()
            val after = TripStories.withAdded(before, me.id, me.firstName, photoIds, videos) ?: return@runTransaction StoryShare.Full
            val counts = mapOf(
                "items" to TripStories.encode(after),
                "photoCount" to after.values.sumOf { it.photoIds.size }.toLong(),
                "videoCount" to after.values.sumOf { it.videos.size }.toLong(),
                "changedFor" to me.id,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (doc.exists()) {
                tx.update(ref, counts)
                StoryShare.Added
            } else {
                tx.set(
                    ref,
                    counts + mapOf(
                        "authorId" to me.id,
                        "authorName" to me.firstName,
                        "caption" to caption.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                StoryShare.Created
            }
        }.await()
    }

    override suspend fun remove(tripId: String, day: LocalDate, memberId: String, photoIds: Set<String>, videoIds: Set<String>) {
        val ref = stories(tripId).document(day.toString())
        db.runTransaction<Unit> { tx ->
            val doc = tx.get(ref)
            if (!doc.exists()) return@runTransaction
            val after = TripStories.withRemoved(TripStories.decode(doc.get("items")), memberId, photoIds, videoIds)
            tx.update(
                ref,
                mapOf(
                    "items" to TripStories.encode(after),
                    "photoCount" to after.values.sumOf { it.photoIds.size }.toLong(),
                    "videoCount" to after.values.sumOf { it.videos.size }.toLong(),
                    "changedFor" to memberId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()
    }

    override suspend fun setCaption(tripId: String, day: LocalDate, caption: String) {
        require(caption.length <= TripStories.MAX_CAPTION)
        stories(tripId).document(day.toString())
            .update(mapOf("caption" to caption.trim(), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun delete(tripId: String, day: LocalDate) {
        stories(tripId).document(day.toString()).delete().await()
    }
}
