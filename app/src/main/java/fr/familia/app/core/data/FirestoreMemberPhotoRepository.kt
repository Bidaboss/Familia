package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

/**
 * Photos live in `memberPhotos/{memberId}` as `{ jpeg: bytes, updatedAt }` (docs/data-model.md),
 * those of the relatives of the tree in `kinPhotos/{kinId}`, the same way.
 * Firestore rather than Storage: 13 photos of 100 KB fit easily, they work offline like the rest of
 * the app, and the same security rules protect them.
 */
class FirestoreMemberPhotoRepository(private val db: FamilyRoot) : MemberPhotoRepository {

    /** Members' photos, and those of the relatives of the tree (récit 79): their ids never meet. */
    /** One pair of listeners for the whole app (AUDIT-13): every avatar on every screen shares it. */
    override fun observePhotos(): Flow<Map<String, MemberPhoto>> = shared.getOrPut(db.familyId) {
        val root = FamilyRoot(db.db, fixed = db.familyId)
        combine(listen(root, MEMBER_PHOTOS, required = true), listen(root, KIN_PHOTOS, required = false)) { members, kin -> kin + members }
            .sharedWhileUsed(scope)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val shared = ConcurrentHashMap<String, Flow<Map<String, MemberPhoto>>>()

    /**
     * One collection, live. A [required] one closes the flow on an error; the other just goes
     * empty, so a refused read of the relatives' photos never takes the members' ones away.
     */
    private fun listen(root: FamilyRoot, collection: String, required: Boolean): Flow<Map<String, MemberPhoto>> = callbackFlow {
        val registration = root.collection(collection).meteredListener("FirestoreMemberPhotoRepository:30") { snapshot, error ->
            if (error != null) {
                if (required) close(error) else trySend(emptyMap())
                return@meteredListener
            }
            val photos = snapshot?.documents.orEmpty().mapNotNull { doc ->
                val jpeg = doc.getBlob("jpeg")?.toBytes() ?: return@mapNotNull null
                // The server time is still pending right after our own write: the length tells
                // the new photo apart until it arrives.
                val version = doc.getTimestamp("updatedAt")?.toDate()?.time ?: -jpeg.size.toLong()
                MemberPhoto(doc.id, jpeg, version)
            }
            trySend(photos.associateBy { it.memberId })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun savePhoto(memberId: String, jpeg: ByteArray) {
        db.collection(MEMBER_PHOTOS).document(memberId)
            .set(mapOf("jpeg" to Blob.fromBytes(jpeg), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun removePhoto(memberId: String) {
        db.collection(MEMBER_PHOTOS).document(memberId).delete().await()
    }

    companion object {
        const val MEMBER_PHOTOS = "memberPhotos"

        /** kinPhotos/{kinId}, written with the relative by [FirestoreGenealogyRepository]. */
        const val KIN_PHOTOS = "kinPhotos"
    }
}
