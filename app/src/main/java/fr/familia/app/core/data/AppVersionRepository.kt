package fr.familia.app.core.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant

/** The version of Familia a member last opened, as their phone wrote it (appVersions/{memberId}). */
data class AppVersionSeen(val memberId: String, val versionCode: Long, val versionName: String, val seenAt: Instant?)

/**
 * « Qui a quelle version » (l'admin, 20/12, mise à jour sans Drive): each phone of the family's app
 * writes the version it runs when it opens; only the admin principal reads the list, in
 * Administration, « Suivi ». One small document per member, replaced each time.
 */
interface AppVersionRepository {
    suspend fun report(memberId: String, versionCode: Long, versionName: String)

    /** Every member's last version, for the admin principal (the rules refuse anyone else). */
    fun observeAll(): Flow<List<AppVersionSeen>>
}

class FirestoreAppVersionRepository(db: FamilyRoot) : AppVersionRepository {

    private val all = db.collection("appVersions")

    override suspend fun report(memberId: String, versionCode: Long, versionName: String) {
        all.document(memberId).set(
            mapOf(
                "versionCode" to versionCode,
                "versionName" to versionName.take(40),
                "seenAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override fun observeAll(): Flow<List<AppVersionSeen>> = callbackFlow {
        val registration = all.meteredListener("AppVersionRepository:44") { snapshot, error ->
            if (error != null) {
                close(error)
            } else {
                trySend(snapshot?.documents.orEmpty().mapNotNull(::toSeen))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun toSeen(doc: DocumentSnapshot): AppVersionSeen? {
        val code = doc.getLong("versionCode") ?: return null
        return AppVersionSeen(doc.id, code, doc.getString("versionName").orEmpty(), doc.getTimestamp("seenAt")?.toInstant())
    }
}

/** Where a phone writes its version: one family's list, and who the member is in that family. */
data class VersionTarget(val repository: AppVersionRepository, val memberId: String)

/**
 * Writes the version in every family of the member (lead test, 20/12): a member of several families
 * appears in each admin's list, not only in the family open on their phone. A family that refuses
 * (offline, rules) does not stop the others. Returns how many families took it.
 */
suspend fun reportEverywhere(targets: List<VersionTarget>, versionCode: Long, versionName: String): Int =
    targets.count { target ->
        try {
            target.repository.report(target.memberId, versionCode, versionName)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }
