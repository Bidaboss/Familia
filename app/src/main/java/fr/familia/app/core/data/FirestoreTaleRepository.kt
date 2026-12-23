package fr.familia.app.core.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleLine
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleResult
import fr.familia.app.core.model.TaleBallotEnd
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.TaleVoice
import fr.familia.app.core.usage.meteredListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** `tales/{id}` and `tales/{id}/mine/{memberId}` of the open family, the function « tale » for every action. */
class FirestoreTaleRepository(private val db: FamilyRoot, private val functions: FirebaseFunctions) : TaleRepository {

    private fun tale(id: String) = db.collection(TALES).document(id)

    override fun observeLatest(count: Int): Flow<List<Tale>> = callbackFlow {
        val registration = db.collection(TALES).orderBy("startedAt", Query.Direction.DESCENDING).limit(count.toLong())
            .meteredListener("FirestoreTaleRepository:25") { snapshot, error ->
                if (error != null) close(error) else if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toTale() })
            }
        awaitClose { registration.remove() }
    }

    override fun observeSouvenirs(since: java.time.Instant): Flow<List<Tale>> = callbackFlow {
        val registration = db.collection(TALES).whereGreaterThanOrEqualTo("souvenirAt", com.google.firebase.Timestamp(java.util.Date.from(since)))
            .orderBy("souvenirAt", Query.Direction.DESCENDING)
            .meteredListener("FirestoreTaleRepository:34") { snapshot, error ->
                if (error != null) close(error) else if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toTale() })
            }
        awaitClose { registration.remove() }
    }

    override fun observeTale(id: String): Flow<Tale?> = callbackFlow {
        val registration = tale(id).meteredListener("FirestoreTaleRepository:41") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                error != null -> close(error)
                else -> trySend(snapshot?.takeIf { it.exists() }?.toTale())
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeMine(taleId: String, memberId: String): Flow<TaleMine?> = callbackFlow {
        val registration = tale(taleId).collection(MINE).document(memberId).meteredListener("FirestoreTaleRepository:52") { snapshot, error ->
            when {
                // « Voir comme »: the admin reads with their own account, never someone else's part.
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                error != null -> close(error)
                else -> trySend(snapshot?.takeIf { it.exists() }?.let { doc -> taleMineOf(doc.data.orEmpty()) })
            }
        }
        awaitClose { registration.remove() }
    }

    private suspend fun call(action: String, vararg args: Pair<String, Any?>): TaleResult {
        val input = mapOf("familyId" to db.familyId, "action" to action) + args.filter { it.second != null }
        val result = functions.getHttpsCallable(FUNCTION).call(input).await()
        @Suppress("UNCHECKED_CAST")
        return taleResultOf(result.getData() as? Map<String, Any?>)
    }

    override suspend fun start(text: String) = call("start", "text" to text)

    override suspend fun write(taleId: String, text: String, seen: Int, forId: String?) =
        call("write", "taleId" to taleId, "text" to text, "seen" to seen, "forId" to forId)

    override suspend fun writeEnd(taleId: String, text: String, forId: String?) =
        call("writeEnd", "taleId" to taleId, "text" to text, "forId" to forId)

    override suspend fun vote(taleId: String, key: String, forId: String?) =
        call("vote", "taleId" to taleId, "key" to key, "forId" to forId)

    override suspend fun skipToEnd(taleId: String) = call("skipToEnd", "taleId" to taleId)

    override suspend fun skip(taleId: String) = call("skip", "taleId" to taleId)

    override suspend fun bringBack(taleId: String) = call("bringBack", "taleId" to taleId)

    override suspend fun hide(taleId: String, index: Int) = call("hide", "taleId" to taleId, "index" to index)

    private companion object {
        const val TALES = "tales"
        const val MINE = "mine"
        const val FUNCTION = "tale"
    }
}

/** A story as the rules let a member read it. Pure enough to test with a fake snapshot. */
internal fun DocumentSnapshot.toTale(): Tale? {
    val status = TaleStatus.of(getString("status")) ?: return null
    @Suppress("UNCHECKED_CAST")
    val lines = (get("lines") as? List<Map<String, Any?>>).orEmpty().map { taleLineOf(it) }
    return Tale(
        id = id,
        revealed = status == TaleStatus.Revealed,
        count = getLong("count")?.toInt() ?: lines.size,
        last = getString("last").orEmpty(),
        startedAt = getTimestamp("startedAt")?.toInstant(),
        revealAt = getTimestamp("revealAt")?.toInstant(),
        revealedAt = getTimestamp("revealedAt")?.toInstant(),
        lines = lines,
        starterId = getString("starterId"),
        starterName = getString("starterName").orEmpty(),
        authorCount = getLong("authorCount")?.toInt() ?: 0,
        souvenirAt = getTimestamp("souvenirAt")?.toInstant(),
        souvenirById = getString("souvenirById"),
        souvenirByName = getString("souvenirByName").orEmpty(),
        recent = (get("recent") as? List<*>).orEmpty().filterIsInstance<String>(),
        status = status,
        endingAt = getTimestamp("endingAt")?.toInstant(),
        votingAt = getTimestamp("votingAt")?.toInstant(),
        warned = getBoolean("warned") == true,
        endsCount = getLong("endsCount")?.toInt() ?: 0,
        ends = taleBallotOf(get("ends")),
        end = (get("end") as? Map<*, *>)?.let { taleEndOf(it) },
        otherEnds = (get("otherEnds") as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.let(::taleEndOf) },
        updatedAt = getTimestamp("updatedAt")?.toInstant(),
    )
}

/** `ends` while the family votes: `[{ key, text }]`. */
fun taleBallotOf(value: Any?): List<TaleBallotEnd> = (value as? List<*>).orEmpty().mapNotNull { e ->
    val m = e as? Map<*, *> ?: return@mapNotNull null
    val key = m["key"] as? String ?: return@mapNotNull null
    TaleBallotEnd(key, m["text"] as? String ?: "")
}

/** An end once revealed (`end`, `otherEnds`): the shape of a sentence, never hidden. */
fun taleEndOf(m: Map<*, *>): TaleLine? {
    val text = (m["text"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return TaleLine(
        text = text,
        authorId = m["authorId"] as? String ?: "",
        authorName = m["authorName"] as? String ?: "",
        byId = (m["byId"] as? String)?.takeIf { it.isNotEmpty() },
        byName = m["byName"] as? String ?: "",
    )
}

/** `tales/{id}/mine/{memberId}`, pure. */
fun taleMineOf(m: Map<String, Any?>): TaleMine {
    fun voiceOf(v: Map<*, *>) = TaleVoice(v["end"] as? String, v["endKey"] as? String, v["vote"] as? String)
    return TaleMine(
        started = m["started"] == true,
        lastAt = (m["lastAt"] as? Number)?.toInt(),
        skipped = m["skipped"] == true,
        skippedEnd = m["skippedEnd"] == true,
        skippedVote = m["skippedVote"] == true,
        end = m["end"] as? String,
        endKey = m["endKey"] as? String,
        vote = m["vote"] as? String,
        kids = (m["kids"] as? Map<*, *>).orEmpty().mapNotNull { (id, v) -> if (id is String && v is Map<*, *>) id to voiceOf(v) else null }.toMap(),
    )
}

/** One sentence of `lines`. */
fun taleLineOf(m: Map<String, Any?>): TaleLine = TaleLine(
    text = m["text"] as? String ?: "",
    authorId = m["authorId"] as? String ?: "",
    authorName = m["authorName"] as? String ?: "",
    byId = (m["byId"] as? String)?.takeIf { it.isNotEmpty() },
    byName = m["byName"] as? String ?: "",
    hidden = m["hidden"] == true,
)
