package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyStorage
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import android.net.Uri
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import fr.familia.app.core.model.Member
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant

/**
 * Le film du voyage (récit 142, règle 10): made once the trip is over with all its stories, the
 * creator of the trip publishes it in the gazette in one gesture. One film a trip, at
 * trips/{tripId}/tripFilm/voyage; its file at trips/{tripId}/tripfilm/{authorId}/voyage.mp4.
 */
data class TripEndFilm(
    val authorId: String,
    val authorName: String,
    val seconds: Int,
    val storyCount: Int,
    val createdAt: Instant?,
)

object TripEndFilms {
    /** The one film of a trip. */
    const val ID = "voyage"

    /** As the rules allow (firestore.rules and storage.rules): 1 min 40 at about 1,5 Mbit/s is under 20 Mo. */
    const val MAX_BYTES = 20L * 1024 * 1024
    const val MAX_SECONDS = 120
    const val MAX_STORIES = 100

    fun path(tripId: String, authorId: String): String = "trips/$tripId/tripfilm/$authorId/$ID.mp4"

    /** The gazette thread of its J'aime and comments: a film of the trip, as the films of a day. */
    fun threadKey(tripId: String): String = "film:$tripId:$ID"
}

interface TripEndFilmRepository {
    /** The film of the trip once published, live; null before, or when it cannot be read. */
    fun observe(tripId: String): Flow<TripEndFilm?>

    /** Sends the file, then the record; someone first (or a refusal) leaves nothing behind. */
    suspend fun publish(tripId: String, me: Member, file: File, seconds: Int, storyCount: Int): FilmPublication

    /** Where the phone plays it from; null when it is gone. */
    suspend fun playUrl(tripId: String, film: TripEndFilm): String?
}

class FirestoreTripEndFilmRepository(
    private val db: FamilyRoot,
    private val storage: FamilyStorage,
) : TripEndFilmRepository {

    private fun ref(tripId: String) = db.collection("trips").document(tripId).collection("tripFilm").document(TripEndFilms.ID)

    override fun observe(tripId: String): Flow<TripEndFilm?> = callbackFlow {
        val registration = ref(tripId).meteredListener("TripEndFilmRepository:71") { doc, error ->
            if (error != null) {
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    trySend(null)
                    close()
                } else {
                    close(error)
                }
                return@meteredListener
            }
            val film = doc?.takeIf { it.exists() }?.let {
                TripEndFilm(
                    authorId = it.getString("authorId") ?: return@let null,
                    authorName = it.getString("authorName").orEmpty(),
                    seconds = it.getLong("seconds")?.toInt() ?: return@let null,
                    storyCount = it.getLong("storyCount")?.toInt() ?: return@let null,
                    createdAt = it.getTimestamp("createdAt")?.toDate()?.toInstant(),
                )
            }
            trySend(film)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun publish(tripId: String, me: Member, file: File, seconds: Int, storyCount: Int): FilmPublication {
        require(file.length() in 1..TripEndFilms.MAX_BYTES && seconds in 1..TripEndFilms.MAX_SECONDS && storyCount in 1..TripEndFilms.MAX_STORIES)
        val ref = ref(tripId)
        if (ref.get().metered("TripEndFilmRepository:98").await().exists()) return FilmPublication.AlreadyThere
        val fileRef = storage.reference.child(TripEndFilms.path(tripId, me.id))
        // A file of ours left by an earlier try cut off before its record: Storage refuses to replace it.
        deleteQuietly(fileRef)
        val metadata = StorageMetadata.Builder().setContentType(TripFilms.CONTENT_TYPE).build()
        fileRef.putFile(Uri.fromFile(file), metadata).await()
        try {
            ref.set(
                mapOf(
                    "authorId" to me.id,
                    "authorName" to me.firstName,
                    "seconds" to seconds.toLong(),
                    "storyCount" to storyCount.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            withContext(NonCancellable) { deleteQuietly(fileRef) }
            if (e is CancellationException) throw e
            if (runCatching { ref.get().metered("TripEndFilmRepository:117").await().exists() }.getOrDefault(false)) return FilmPublication.AlreadyThere
            throw e
        }
        return FilmPublication.Published
    }

    override suspend fun playUrl(tripId: String, film: TripEndFilm): String? = try {
        storage.reference.child(TripEndFilms.path(tripId, film.authorId)).downloadUrl.await().toString()
    } catch (e: StorageException) {
        null
    }

    private suspend fun deleteQuietly(fileRef: StorageReference) {
        try {
            fileRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not there, or no network: the next try says so.
        }
    }
}
