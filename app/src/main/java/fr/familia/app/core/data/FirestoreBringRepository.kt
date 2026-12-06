package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import fr.familia.app.core.model.BringItem
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreBringRepository(private val db: FamilyRoot) : BringRepository {

    private fun lines(eventId: String) = db.collection("events").document(eventId).collection("bring")

    override fun observe(eventId: String): Flow<List<BringItem>> = callbackFlow {
        val registration = lines(eventId).meteredListener("FirestoreBringRepository:19") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                // A line just added offline has no server time yet: it goes last.
                val sorted = snapshot.documents.sortedWith(compareBy(nullsLast<Timestamp>()) { it.getTimestamp("createdAt") })
                trySend(sorted.mapNotNull { it.toItem() })
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun add(eventId: String, label: String, authorId: String, authorName: String, take: Boolean, recipeId: String?) {
        lines(eventId).document().set(
            // recipeId only when a recipe is joined: a line without one keeps its 6 fields.
            recipeField(recipeId) + mapOf(
                "label" to label,
                "authorId" to authorId,
                "takerId" to if (take) authorId else null,
                "takerName" to if (take) authorName else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    private fun recipeField(recipeId: String?): Map<String, Any?> = if (recipeId != null) mapOf("recipeId" to recipeId) else emptyMap()

    override suspend fun take(eventId: String, itemId: String, memberId: String, firstName: String) {
        lines(eventId).document(itemId)
            .update(mapOf("takerId" to memberId, "takerName" to firstName, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun release(eventId: String, itemId: String) {
        lines(eventId).document(itemId)
            .update(mapOf("takerId" to null, "takerName" to null, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun delete(eventId: String, itemId: String) {
        lines(eventId).document(itemId).delete().await()
    }

    private fun DocumentSnapshot.toItem(): BringItem? {
        val label = getString("label") ?: return null
        val authorId = getString("authorId") ?: return null
        return BringItem(id = id, label = label, authorId = authorId, takerId = getString("takerId"), takerName = getString("takerName"), recipeId = getString("recipeId"))
    }
}
