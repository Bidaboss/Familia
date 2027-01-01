package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.model.WhoIsItVerdicts
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.util.Date

/**
 * `whoIsIt/{postId}`, with `answer/main` and `guesses/{memberId}` that the rules open at the reveal
 * (the answer to its author too, one's own guess at any time): a refusal there means « not yet »,
 * never an error.
 */
class FirestoreWhoIsItRepository(private val db: FamilyRoot) : WhoIsItRepository {

    private fun post(id: String) = db.collection(WHO_IS_IT).document(id)

    override fun observeLatest(count: Int): Flow<List<WhoIsItPost>> = callbackFlow {
        val registration = db.collection(WHO_IS_IT).orderBy("createdAt", Query.Direction.DESCENDING).limit(count.toLong())
            .meteredListener("FirestoreWhoIsItRepository:31") { snapshot, error ->
                if (error != null) close(error) else if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toPost() })
            }
        awaitClose { registration.remove() }
    }

    override fun observeRevealSince(since: Instant): Flow<List<WhoIsItPost>> = callbackFlow {
        val registration = db.collection(WHO_IS_IT).whereGreaterThanOrEqualTo("revealAt", Timestamp(Date.from(since)))
            .orderBy("revealAt", Query.Direction.DESCENDING)
            .meteredListener("FirestoreWhoIsItRepository:revealSince") { snapshot, error ->
                if (error != null) close(error) else if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toPost() })
            }
        awaitClose { registration.remove() }
    }

    override fun observePost(id: String): Flow<WhoIsItPost?> = callbackFlow {
        val registration = post(id).meteredListener("FirestoreWhoIsItRepository:38") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                error != null -> close(error)
                else -> trySend(snapshot?.takeIf { it.exists() }?.toPost())
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeAnswer(id: String): Flow<WhoIsItAnswer?> = callbackFlow {
        val registration = post(id).collection(ANSWER).document(MAIN).meteredListener("FirestoreWhoIsItRepository:49") { snapshot, error ->
            when {
                // Not revealed yet: the answer stays hidden. The reveal reopens the listener.
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                error != null -> close(error)
                else -> trySend(snapshot?.takeIf { it.exists() }?.let { doc ->
                    WhoIsItAnswer(doc.getString("who").orEmpty(), doc.getLong("year")?.toInt(), doc.getString("personId"), doc.toNames())
                })
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeVerdicts(id: String): Flow<WhoIsItVerdicts> = callbackFlow {
        val registration = post(id).collection(ANSWER).document(VERDICTS).meteredListener("FirestoreWhoIsItRepository:verdicts") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(emptyMap())
                error != null -> close(error)
                else -> trySend(snapshot?.toVerdicts().orEmpty())
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeGuesses(id: String): Flow<List<WhoIsItGuess>> = callbackFlow {
        val registration = post(id).collection(GUESSES).meteredListener("FirestoreWhoIsItRepository:63") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(emptyList())
                error != null -> close(error)
                snapshot != null -> trySend(snapshot.documents.map { it.toGuess() }.sortedBy { it.name.lowercase() })
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeMyGuess(id: String, memberId: String): Flow<WhoIsItGuess?> = callbackFlow {
        val registration = post(id).collection(GUESSES).document(memberId).meteredListener("FirestoreWhoIsItRepository:74") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                error != null -> close(error)
                else -> trySend(snapshot?.takeIf { it.exists() }?.toGuess())
            }
        }
        awaitClose { registration.remove() }
    }

    override fun newPostId(): String = db.collection(WHO_IS_IT).document().id

    override suspend fun publish(post: WhoIsItPost, answer: WhoIsItAnswer) {
        val batch = db.batch()
        batch.set(
            post(post.id),
            buildMap {
                put("authorId", post.authorId)
                put("authorName", post.authorName)
                put("hint", post.hint)
                put("createdAt", FieldValue.serverTimestamp())
                post.revealAt?.let {
                    put("revealAt", Timestamp(Date.from(it)))
                    put("revealEarly", post.revealEarly)
                }
                if (post.faces.isNotEmpty()) put("faces", post.faces.map { mapOf("x" to it.x, "y" to it.y) })
            },
        )
        batch.set(post(post.id).collection(ANSWER).document(MAIN), answer.toMap())
        batch.commit().await()
    }

    override suspend fun correct(id: String, hint: String?, answer: WhoIsItAnswer?, verdicts: WhoIsItVerdicts?) {
        val batch = db.batch()
        hint?.let { batch.update(post(id), "hint", it) }
        answer?.let { batch.set(post(id).collection(ANSWER).document(MAIN), it.toMap()) }
        verdicts?.let { judged ->
            batch.set(post(id).collection(ANSWER).document(VERDICTS), mapOf(VERDICTS to judged.filterValues { it.isNotEmpty() }.mapKeys { it.key.toString() }))
        }
        batch.commit().await()
    }

    override suspend fun guess(id: String, guess: WhoIsItGuess) {
        post(id).collection(GUESSES).document(guess.memberId).set(
            mapOf("who" to guess.who, "year" to guess.year?.toLong(), "name" to guess.name, "createdAt" to FieldValue.serverTimestamp()) + guess.names.toMap(),
        ).await()
    }

    override suspend fun setRevealAt(id: String, at: Instant?) {
        post(id).update("revealAt", at?.let { Timestamp(Date.from(it)) } ?: FieldValue.serverTimestamp()).await()
    }

    override suspend fun setRevealEarly(id: String, early: Boolean) {
        post(id).update("revealEarly", early).await()
    }

    override suspend fun delete(id: String) {
        post(id).delete().await()
    }

    private fun WhoIsItAnswer.toMap(): Map<String, Any?> = buildMap {
        put("who", who)
        put("year", year?.toLong())
        personId?.let { put("personId", it) }
        putAll(names.toMap())
    }

    /** [names] and [people] go together, in the order of the faces; neither without a face. */
    private fun List<WhoIsItName>.toMap(): Map<String, Any?> =
        if (isEmpty()) emptyMap() else mapOf("names" to map { it.name }, "people" to map { it.personId.orEmpty() })

    private fun DocumentSnapshot.toNames(): List<WhoIsItName> {
        val people = (get("people") as? List<*>).orEmpty()
        return (get("names") as? List<*>).orEmpty().mapIndexed { i, name ->
            WhoIsItName((name as? String).orEmpty().take(WhoIsItPost.MAX_WHO), (people.getOrNull(i) as? String)?.takeIf { it.isNotEmpty() })
        }
    }

    private fun DocumentSnapshot.toVerdicts(): WhoIsItVerdicts = (get(VERDICTS) as? Map<*, *>).orEmpty().entries.mapNotNull { (face, judged) ->
        val index = (face as? String)?.toIntOrNull() ?: return@mapNotNull null
        index to (judged as? Map<*, *>).orEmpty().entries.mapNotNull { (key, right) -> if (key is String && right is Boolean) key to right else null }.toMap()
    }.toMap()

    /** The rules only count the faces: a place that is not one goes to the middle, inside the photo. */
    private fun DocumentSnapshot.toFaces(): List<WhoIsItFace> = (get("faces") as? List<*>).orEmpty().map { face ->
        fun at(axis: String): Double =
            ((face as? Map<*, *>)?.get(axis) as? Number)?.toDouble()?.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.5
        WhoIsItFace(at("x"), at("y"))
    }

    private fun DocumentSnapshot.toPost(): WhoIsItPost? {
        val authorId = getString("authorId") ?: return null
        return WhoIsItPost(
            id,
            authorId,
            getString("authorName").orEmpty(),
            getString("hint").orEmpty(),
            getTimestamp("createdAt")?.toDate()?.toInstant(),
            revealAt = getTimestamp("revealAt")?.toDate()?.toInstant(),
            revealEarly = getBoolean("revealEarly") ?: true,
            guessers = (get("guessers") as? List<*>).orEmpty().filterIsInstance<String>(),
            faces = toFaces(),
        )
    }

    private fun DocumentSnapshot.toGuess(): WhoIsItGuess =
        WhoIsItGuess(id, getString("name").orEmpty(), getString("who").orEmpty(), getLong("year")?.toInt(), toNames())

    private companion object {
        const val WHO_IS_IT = "whoIsIt"
        const val ANSWER = "answer"
        const val MAIN = "main"
        const val VERDICTS = "verdicts"
        const val GUESSES = "guesses"
    }
}
