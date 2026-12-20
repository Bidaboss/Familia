package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.BringList
import java.time.LocalDate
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

    override suspend fun add(eventId: String, label: String, authorId: String, authorName: String, take: Boolean, recipeId: String?, many: Boolean) {
        lines(eventId).document().set(
            // recipeId only when a recipe is joined, many and takerIds only on a line « plusieurs
            // possibles »: a plain line keeps its 6 fields.
            recipeField(recipeId) + manyFields(many, take, authorId) + mapOf(
                "label" to label,
                "authorId" to authorId,
                "takerId" to if (take && !many) authorId else null,
                "takerName" to if (take && !many) authorName else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    private fun manyFields(many: Boolean, take: Boolean, authorId: String): Map<String, Any?> =
        if (many) mapOf("many" to true, "takerIds" to if (take) listOf(authorId) else emptyList()) else emptyMap()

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

    override suspend fun join(eventId: String, itemId: String, memberId: String) {
        lines(eventId).document(itemId)
            .update(mapOf("takerIds" to FieldValue.arrayUnion(memberId), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun leave(eventId: String, itemId: String, memberId: String) {
        lines(eventId).document(itemId)
            .update(mapOf("takerIds" to FieldValue.arrayRemove(memberId), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    private fun outs(eventId: String) = db.collection("events").document(eventId).collection("bringOut")

    override fun observeOut(eventId: String): Flow<Set<String>> = callbackFlow {
        val registration = outs(eventId).meteredListener("FirestoreBringRepository:out") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot.documents.map { it.id }.toSet())
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setOut(eventId: String, memberId: String, saidBy: String, out: Boolean) {
        val ref = outs(eventId).document(memberId)
        if (out) {
            ref.set(mapOf("saidBy" to saidBy, "updatedAt" to FieldValue.serverTimestamp())).await()
        } else {
            ref.delete().await()
        }
    }

    override fun observeLists(from: LocalDate): Flow<List<BringList>> = callbackFlow {
        val registration = db.collection("bringLists").whereGreaterThanOrEqualTo("date", from.toString())
            .meteredListener("FirestoreBringRepository:lists") { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.toList() })
                }
            }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toList(): BringList? {
        val date = getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val firstAt = getTimestamp("firstAt")?.toDate()?.toInstant() ?: return null
        val back = getTimestamp("resurfacedAt")?.toDate()?.toInstant()
        return BringList(id, date, getLong("lines")?.toInt() ?: 0, getLong("taken")?.toInt() ?: 0, firstAt, back)
    }

    override suspend fun delete(eventId: String, itemId: String) {
        lines(eventId).document(itemId).delete().await()
    }

    private fun DocumentSnapshot.toItem(): BringItem? {
        val label = getString("label") ?: return null
        val authorId = getString("authorId") ?: return null
        val many = getBoolean("many") == true
        val takerIds = (get("takerIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
        return BringItem(
            id = id, label = label, authorId = authorId, takerId = getString("takerId"), takerName = getString("takerName"),
            recipeId = getString("recipeId"), many = many, takerIds = if (many) takerIds else emptyList(),
        )
    }
}
