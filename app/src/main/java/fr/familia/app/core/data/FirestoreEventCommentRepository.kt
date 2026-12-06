package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import fr.familia.app.core.model.EventComment
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.eventCommentOrder
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date

/**
 * The comments under a document of [parent]: an event (récit 28, kept 12 months), or a good news
 * (récit 67, [expires] false: they go with the news).
 */
class FirestoreEventCommentRepository(
    private val db: FamilyRoot,
    private val parent: String = "events",
    private val expires: Boolean = true,
    /** False for la gazette: no « ne plus être prévenu » there yet (its notices come with PR 7). */
    private val mutes: Boolean = true,
) : EventCommentRepository {

    private fun event(eventId: String) = db.collection(parent).document(eventId)
    private fun comments(eventId: String) = event(eventId).collection("comments")

    override fun observe(eventId: String, limit: Int): Flow<CommentPage> = callbackFlow {
        // One more than shown tells whether « Voir plus » has something to show.
        val registration = comments(eventId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit.toLong() + 1)
            .meteredListener("FirestoreEventCommentRepository:40") { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null) {
                    val all = snapshot.documents.mapNotNull { it.toComment() }.sortedWith(eventCommentOrder)
                    trySend(CommentPage(all.takeLast(limit), hasMore = all.size > limit))
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun add(eventId: String, text: String, me: Member, mentionIds: List<String>) {
        val fields = mutableMapOf<String, Any>(
            "text" to text,
            "authorId" to me.id,
            "authorName" to me.firstName,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (mentionIds.isNotEmpty()) fields["mentionIds"] = mentionIds.distinct()
        if (expires) fields["expireAt"] = Timestamp(Date.from(Instant.now().plus(EventComment.KEPT_DAYS, ChronoUnit.DAYS)))
        comments(eventId).document().set(fields).await()
    }

    override suspend fun edit(eventId: String, commentId: String, text: String, mentionIds: List<String>) {
        comments(eventId).document(commentId)
            .update(mapOf("text" to text, "mentionIds" to mentionIds.distinct(), "editedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun delete(eventId: String, commentId: String) {
        comments(eventId).document(commentId).delete().await()
    }

    // One aggregation read per 1 000 comments: the card never reads the whole conversation.
    override suspend fun count(eventId: String): Int? =
        comments(eventId).count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count.toInt()

    override fun observeMuted(eventId: String, memberId: String): Flow<Boolean> = if (!mutes) kotlinx.coroutines.flow.flowOf(false) else callbackFlow {
        val registration = event(eventId).collection("commentMutes").document(memberId).meteredListener("FirestoreEventCommentRepository:78") { snapshot, error ->
            if (error != null) close(error) else trySend(snapshot?.exists() == true)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setMuted(eventId: String, memberId: String, muted: Boolean) {
        if (!mutes) return
        val ref = event(eventId).collection("commentMutes").document(memberId)
        if (muted) ref.set(mapOf("mutedAt" to FieldValue.serverTimestamp())).await() else ref.delete().await()
    }

    private fun DocumentSnapshot.toComment(): EventComment? {
        val text = getString("text") ?: return null
        val authorId = getString("authorId") ?: return null
        return EventComment(
            id = id,
            text = text,
            authorId = authorId,
            authorName = getString("authorName").orEmpty(),
            // A comment just sent offline has no server time yet: the estimate keeps it last.
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.NONE)?.toDate()?.toInstant(),
            editedAt = getTimestamp("editedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.toInstant(),
            mentionIds = (get("mentionIds") as? List<*>).orEmpty().filterIsInstance<String>(),
        )
    }
}
