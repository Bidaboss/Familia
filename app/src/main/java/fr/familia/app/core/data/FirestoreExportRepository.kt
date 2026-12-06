package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.metered
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/**
 * Reads the collections of docs/data-model.md from the server only: the offline cache may hold
 * part of the data, and a backup must be complete or not be made. Left out on purpose: the capsules the admin principal cannot read, the trips they do not follow (and the photos of trips), the answers of the question of the week before they show to everyone, memberEmails (rebuilt from the members), and each member's
 * phones and settings, and the other members' destinations of the carnet, which only they can read.
 */
class FirestoreExportRepository(private val db: FamilyRoot) : ExportRepository {

    override suspend fun loadFamilyData(memberId: String): FamilyData = try {
        load(memberId)
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) throw ExportOfflineException(e) else throw e
    }

    private suspend fun load(memberId: String): FamilyData = coroutineScope {
        val households = async { db.collection("households").get(Source.SERVER).metered("FirestoreExportRepository:28").await().documents.map(::toExport) }
        val members = async { db.collection("members").get(Source.SERVER).metered("FirestoreExportRepository:29").await().documents.map(::toExport) }
        val events = async { db.collection("events").get(Source.SERVER).metered("FirestoreExportRepository:30").await().documents.map(::toExport) }
        val answers = async {
            db.collectionGroup("rsvps").get(Source.SERVER).metered("FirestoreExportRepository:32").await().documents.mapNotNull { doc ->
                // Plusieurs familles (récit 145): the group spans every family; keep the open one.
                if (!doc.reference.path.startsWith(db.prefix) || (db.prefix.isEmpty() && doc.reference.path.startsWith("families/"))) return@mapNotNull null
                val eventId = doc.reference.parent.parent?.id ?: return@mapNotNull null
                ExportAnswer(eventId, doc.id, plain(doc.data.orEmpty()))
            }
        }
        val capsules = async { capsules(memberId) }
        val trips = async { trips(memberId) }
        // Carnet de baroudeur (récit 112): only the admin's own; the others' are private.
        val travelPlaces = async {
            db.collection("members").document(memberId).collection("travelPlaces").get(Source.SERVER).metered("FirestoreExportRepository:41").await().documents.map(::toExport)
        }
        val (tripDocs, tripSteps, tripItems) = trips.await()
        FamilyData(
            households.await(), members.await(), events.await(), answers.await(),
            // No coups de main nor question of the week any more (l'admin, 30/11): their data is gone.
            capsules = capsules.await(), trips = tripDocs, tripSteps = tripSteps, tripItems = tripItems, travelPlaces = travelPlaces.await(),
        )
    }

    /** The rules let one read only the capsules one wrote and those opened for one: two queries. */
    private suspend fun capsules(memberId: String): List<ExportDocument> = coroutineScope {
        val capsules = db.collection("capsules")
        val written = async { capsules.whereEqualTo("authorId", memberId).get(Source.SERVER).metered("FirestoreExportRepository:54").await().documents }
        val opened = async { capsules.whereArrayContains("openedFor", memberId).get(Source.SERVER).metered("FirestoreExportRepository:55").await().documents }
        (written.await() + opened.await()).distinctBy { it.id }.map(::toExport)
    }

    /**
     * The rules let one read a trip and its steps when one follows it, but its items (« À prévoir »,
     * récit 86) only when one takes part: a follower who stays home has none to export, and asking
     * would be refused, which would fail the whole export.
     */
    private suspend fun trips(memberId: String): Triple<List<ExportDocument>, List<ExportTripChild>, List<ExportTripChild>> =
        coroutineScope {
            val docs = db.collection("trips").whereArrayContains("readerIds", memberId).get(Source.SERVER).metered("FirestoreExportRepository:66").await().documents
            val children = docs.map { trip ->
                async {
                    val steps = trip.reference.collection("steps").get(Source.SERVER).metered("FirestoreExportRepository:69").await().documents
                    val participants = (trip.get("participantIds") as? List<*>).orEmpty()
                    val items = if (memberId in participants) {
                        trip.reference.collection("items").get(Source.SERVER).metered("FirestoreExportRepository:72").await().documents
                    } else {
                        emptyList()
                    }
                    steps.map { ExportTripChild(trip.id, it.id, plain(it.data.orEmpty())) } to
                        items.map { ExportTripChild(trip.id, it.id, plain(it.data.orEmpty())) }
                }
            }.awaitAll()
            Triple(docs.map(::toExport), children.flatMap { it.first }, children.flatMap { it.second })
        }

    private fun toExport(doc: DocumentSnapshot) = ExportDocument(doc.id, plain(doc.data.orEmpty()))

    private fun plain(fields: Map<String, Any?>): Map<String, Any?> = fields.mapValues { (_, v) -> plainValue(v) }

    private fun plainValue(value: Any?): Any? = when (value) {
        is Timestamp -> value.toInstant()
        is Map<*, *> -> value.entries.associate { (k, v) -> k.toString() to plainValue(v) }
        is List<*> -> value.map(::plainValue)
        else -> value
    }
}
