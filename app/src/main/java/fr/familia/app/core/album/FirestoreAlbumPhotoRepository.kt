package fr.familia.app.core.album

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.data.sharedWhileUsed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** Photo records in `{folder}/photos/{authorId}_{slot}` (docs/data-model.md). */
class FirestoreAlbumPhotoRepository(private val db: FamilyRoot) : AlbumPhotoRepository {

    override fun observePhotos(folder: String): Flow<List<AlbumPhoto>> = observeAll(folder).map { all -> all.filterNot { it.isVideo } }

    override fun observeVideos(folder: String): Flow<List<AlbumPhoto>> = observeAll(folder).map { all -> all.filter { it.isVideo } }

    override suspend fun addVideo(folder: String, slot: Int, me: Member, durationMs: Long) {
        require(slot in AlbumPhoto.VIDEO_SLOTS)
        val record = mapOf(
            "authorId" to me.id,
            "authorName" to me.firstName,
            "slot" to slot,
            "videoMs" to durationMs.coerceIn(1, 90_000),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        try {
            photos(folder).document(AlbumPhoto.photoId(me.id, slot)).set(record).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw PhotoRefusedException(e)
            throw e
        }
    }

    /**
     * Photos and videos together, one listener per album for the whole app (AUDIT-13): the album,
     * its grid and the gazette share it, and it stops a minute after the last screen left.
     */
    private fun observeAll(folder: String): Flow<List<AlbumPhoto>> {
        val familyId = db.familyId
        return shared.getOrPut(familyId to folder) {
            listenAll(FamilyRoot(db.db, fixed = familyId), folder).sharedWhileUsed(scope)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val shared = ConcurrentHashMap<Pair<String, String>, Flow<List<AlbumPhoto>>>()

    private fun listenAll(root: FamilyRoot, folder: String): Flow<List<AlbumPhoto>> = callbackFlow {
        val registration = root.document(folder).collection(PHOTOS).meteredListener("FirestoreAlbumPhotoRepository:44") { snapshot, error ->
            when {
                // No longer allowed to see the album (unticked from a trip): no photos.
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    trySend(emptyList())
                    close()
                }
                error != null -> close(error)
                snapshot != null -> trySend(snapshot.documents.mapNotNull { it.toPhoto(folder) }.sortedWith(albumPhotoOrder))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun addPhoto(folder: String, slot: Int, me: Member) = addPhoto(folder, slot, me, null)

    override suspend fun addPhoto(folder: String, slot: Int, me: Member, takenAt: Instant?) = addPhoto(folder, slot, me, takenAt, null)

    override suspend fun addPhoto(folder: String, slot: Int, me: Member, takenAt: Instant?, stepId: String?) {
        val record = buildMap<String, Any> {
            put("authorId", me.id)
            put("authorName", me.firstName)
            put("slot", slot)
            put("createdAt", FieldValue.serverTimestamp())
            takenAt?.let { put("takenAt", Timestamp(it.epochSecond, 0)) }
            stepId?.let { put("stepId", it) }
        }
        try {
            photos(folder).document(AlbumPhoto.photoId(me.id, slot)).set(record).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw PhotoRefusedException(e)
            throw e
        }
    }

    override suspend fun deletePhoto(photo: AlbumPhoto) {
        photos(photo.folder).document(photo.id).delete().await()
    }

    private fun photos(folder: String) = db.document(folder).collection(PHOTOS)

    private fun DocumentSnapshot.toPhoto(folder: String): AlbumPhoto? {
        val authorId = getString("authorId") ?: return null
        val slot = getLong("slot")?.toInt() ?: return null
        return AlbumPhoto(
            folder = folder,
            authorId = authorId,
            authorName = getString("authorName").orEmpty(),
            slot = slot,
            createdAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
            takenAt = getTimestamp("takenAt")?.toDate()?.toInstant(),
            stepId = getString("stepId"),
            videoMs = getLong("videoMs"),
        )
    }

    private companion object {
        const val PHOTOS = "photos"
    }
}
