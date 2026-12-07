package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

/** Answers live in `events/{eventId}/rsvps/{memberId}`. See docs/data-model.md for the rights. */
class FirestoreRsvpRepository(private val db: FamilyRoot) : RsvpRepository {

    /** With the metadata, so an answer waiting for the network shows « en attente », then not. */
    override fun observeRsvps(eventId: String): Flow<List<Rsvp>> = callbackFlow {
        val registration = db.collection("events").document(eventId).collection("rsvps")
            .meteredListener("FirestoreRsvpRepository:25", MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null) {
                    trySend(
                        snapshot.documents.mapNotNull { doc ->
                            val status = RsvpStatus.fromFirestore(doc.getString("status")) ?: return@mapNotNull null
                            Rsvp(doc.id, status, doc.getString("answeredBy").orEmpty(), pending = doc.metadata.hasPendingWrites())
                        },
                    )
                }
            }
        awaitClose { registration.remove() }
    }.distinctUntilChanged()

    override fun observeRsvpsOf(eventIds: List<String>): Flow<Map<String, List<Rsvp>>> {
        if (eventIds.isEmpty()) return flowOf(emptyMap())
        val one: List<Flow<Pair<String, List<Rsvp>>>> = eventIds.distinct().map { eventId ->
            callbackFlow<Pair<String, List<Rsvp>>> {
                val registration = db.collection("events").document(eventId).collection("rsvps")
                    .meteredListener("FirestoreRsvpRepository:45") { snapshot, error ->
                        if (error != null) {
                            close(error)
                        } else if (snapshot != null) {
                            trySend(
                                eventId to snapshot.documents.mapNotNull { doc ->
                                    val status = RsvpStatus.fromFirestore(doc.getString("status")) ?: return@mapNotNull null
                                    Rsvp(doc.id, status, doc.getString("answeredBy").orEmpty())
                                },
                            )
                        }
                    }
                awaitClose { registration.remove() }
            }
                // One event whose answers cannot be read shows without counters, the others still do.
                .catch { e -> if (e is CancellationException) throw e else emit(eventId to emptyList()) }
        }
        return combine(one) { pairs -> pairs.filter { it.second.isNotEmpty() }.toMap() }
    }

    override fun observeAnswersOf(memberId: String, eventIds: List<String>): Flow<Map<String, List<Rsvp>>> {
        if (eventIds.isEmpty()) return flowOf(emptyMap())
        // Per event: null when there is no answer, an empty list when it cannot be read.
        val one: List<Flow<Pair<String, List<Rsvp>?>>> = eventIds.distinct().map { eventId ->
            callbackFlow<Pair<String, List<Rsvp>?>> {
                val registration = db.collection("events").document(eventId).collection("rsvps").document(memberId)
                    .meteredListener("FirestoreRsvpRepository:71") { doc, error ->
                        if (error != null) {
                            close(error)
                        } else {
                            val status = doc?.takeIf { it.exists() }?.let { RsvpStatus.fromFirestore(it.getString("status")) }
                            trySend(eventId to status?.let { listOf(Rsvp(memberId, it, doc?.getString("answeredBy").orEmpty())) })
                        }
                    }
                awaitClose { registration.remove() }
            }
                // One answer that cannot be read stays unknown, the others still show (note C de #317).
                .catch { e -> if (e is CancellationException) throw e else emit(eventId to emptyList()) }
        }
        return combine(one) { pairs -> pairs.mapNotNull { (id, answers) -> answers?.let { id to it } }.toMap() }
    }

    override suspend fun setRsvp(eventId: String, memberId: String, status: RsvpStatus, answeredBy: String) {
        db.collection("events").document(eventId).collection("rsvps").document(memberId)
            .set(
                mapOf(
                    "status" to status.firestoreValue,
                    "answeredBy" to answeredBy,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
    }
}
