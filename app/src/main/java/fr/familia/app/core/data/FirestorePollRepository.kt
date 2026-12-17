package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.HelpAsk
import fr.familia.app.core.model.PlaceKind
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestorePollRepository(private val db: FamilyRoot) : PollRepository {

    private val polls get() = db.collection("polls")

    override fun observeMine(memberId: String): Flow<List<Poll>> = callbackFlow {
        val registration = polls.whereArrayContains("viewerIds", memberId)
            .meteredListener("FirestorePollRepository:28") { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null) {
                    // Sorted here: ordering in the query would need a composite index.
                    trySend(snapshot.documents.mapNotNull { it.toPoll() }.sortedByDescending { it.createdAt ?: Instant.MAX })
                }
            }
        awaitClose { registration.remove() }
    }

    override fun observePoll(id: String): Flow<Poll?> = callbackFlow {
        val registration = polls.document(id).meteredListener("FirestorePollRepository:40") { snapshot, error ->
            if (error != null) trySend(null) else if (snapshot != null) trySend(snapshot.takeIf { it.exists() }?.toPoll())
        }
        awaitClose { registration.remove() }
    }

    override fun observeVotes(pollId: String): Flow<List<PollVote>> = callbackFlow {
        val registration = polls.document(pollId).collection("votes").meteredListener("FirestorePollRepository:47") { snapshot, error ->
            if (error != null) trySend(emptyList()) else if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toVote() })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun create(
        kind: Poll.Kind,
        question: String,
        options: List<String>,
        multiple: Boolean,
        askedIds: List<String>,
        viewerIds: List<String>,
        closesAt: Instant?,
        authorId: String,
        authorName: String,
        eventId: String?,
        help: HelpAsk?,
    ): String {
        val ref = polls.document()
        ref.set(
            helpFields(kind, help) + mapOf(
                "kind" to kind.key,
                "question" to question,
                "options" to options,
                "multiple" to (kind == Poll.Kind.Choice && multiple),
                "askedIds" to askedIds,
                "viewerIds" to viewerIds,
                "eventId" to eventId,
                "closesAt" to closesAt?.let { Timestamp(it.epochSecond, it.nano) },
                "closed" to false,
                "chosen" to null,
                "createdEventId" to null,
                "authorId" to authorId,
                "authorName" to authorName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        return ref.id
    }

    override suspend fun vote(pollId: String, vote: PollVote) {
        val poll = polls.document(pollId).get().metered("FirestorePollRepository:90").await().toPoll() ?: return
        val data = mutableMapOf<String, Any>(
            "memberId" to vote.memberId,
            "votedBy" to vote.votedBy,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        when {
            // « Pas concerné »: no answer at all, the rules check it is a child.
            vote.out -> data["out"] = true
            poll.kind == Poll.Kind.Choice -> data["choices"] = vote.choices
            else -> data["answers"] = vote.answers.map { it?.key }
        }
        polls.document(pollId).collection("votes").document(vote.memberId).set(data).await()
    }

    override suspend fun close(pollId: String) {
        polls.document(pollId).update(mapOf("closed" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
    }

    override suspend fun chooseDate(pollId: String, index: Int, eventId: String) {
        polls.document(pollId).update(
            mapOf("closed" to true, "chosen" to index, "createdEventId" to eventId, "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
    }

    override suspend fun modify(pollId: String, question: String, options: List<String>, closesAt: Instant?) {
        polls.document(pollId).update(
            mapOf(
                "question" to question,
                "options" to options,
                "closesAt" to closesAt?.let { Timestamp(it.epochSecond, it.nano) },
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun delete(pollId: String) {
        polls.document(pollId).delete().await()
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toPoll(): Poll? {
        val kind = Poll.Kind.entries.firstOrNull { it.key == getString("kind") } ?: return null
        val question = getString("question") ?: return null
        return Poll(
            id = id,
            kind = kind,
            question = question,
            options = (get("options") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            multiple = getBoolean("multiple") == true,
            askedIds = (get("askedIds") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            viewerIds = (get("viewerIds") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            eventId = getString("eventId"),
            closesAt = getTimestamp("closesAt")?.toInstant(),
            closed = getBoolean("closed") == true,
            chosen = getLong("chosen")?.toInt(),
            createdEventId = getString("createdEventId"),
            authorId = getString("authorId") ?: return null,
            authorName = getString("authorName").orEmpty(),
            createdAt = getTimestamp("createdAt")?.toInstant(),
            help = if (kind == Poll.Kind.Help) readHelp() else null,
        )
    }

    /** The « help » map of a « coup de main » (récit 129 bis); nothing for the other kinds. */
    private fun helpFields(kind: Poll.Kind, help: HelpAsk?): Map<String, Any?> {
        if (kind != Poll.Kind.Help || help == null) return emptyMap()
        val household = help.placeHouseholdId.takeIf { help.placeKind == PlaceKind.Household }
        return mapOf(
            "help" to mapOf(
                "wanted" to help.wanted,
                "details" to help.details,
                "endTime" to help.endTime?.let { LocalTime.of(it.hour, it.minute).toString() },
                "place" to help.place,
                "placeKind" to help.placeKind.firestoreValue,
                "placeHouseholdId" to household,
            ),
        )
    }

    private fun DocumentSnapshot.readHelp(): HelpAsk? {
        val map = get("help") as? Map<*, *> ?: return null
        val kind = PlaceKind.from(map["placeKind"] as? String)
        val household = map["placeHouseholdId"] as? String
        return HelpAsk(
            wanted = (map["wanted"] as? Number)?.toInt() ?: 1,
            details = map["details"] as? String,
            endTime = (map["endTime"] as? String)?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
            place = map["place"] as? String,
            placeKind = if (kind == PlaceKind.Household && household == null) PlaceKind.Other else kind,
            placeHouseholdId = household.takeIf { kind == PlaceKind.Household },
        )
    }

    private fun DocumentSnapshot.toVote(): PollVote? = PollVote(
        memberId = getString("memberId") ?: id,
        // Kept in place: a date added since the vote has no answer yet (null), récit 127.
        answers = (get("answers") as? List<*>)?.map { a -> DateAnswer.entries.firstOrNull { it.key == a } }.orEmpty(),
        choices = (get("choices") as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty(),
        votedBy = getString("votedBy").orEmpty(),
        out = getBoolean("out") == true,
    )
}
