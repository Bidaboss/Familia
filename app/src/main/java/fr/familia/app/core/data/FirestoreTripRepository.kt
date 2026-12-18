package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripKind
import fr.familia.app.core.model.MAX_SHIP_NAME
import fr.familia.app.core.model.TripLandscape
import fr.familia.app.core.model.TripArrival
import fr.familia.app.core.model.TripItem
import fr.familia.app.core.model.TripStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

/**
 * Trips live in `trips/{tripId}` and their steps in `trips/{tripId}/steps/{stepId}`. See
 * docs/data-model.md for the fields and the rights.
 */
class FirestoreTripRepository(private val db: FamilyRoot) : TripRepository {

    override suspend fun followedTripsFromServer(memberId: String): List<Trip> =
        db.collection(TRIPS).whereArrayContains("readerIds", memberId).get(Source.SERVER).metered("FirestoreTripRepository:36").await().documents.mapNotNull { it.toTrip() }

    /** One listener for the whole app (AUDIT-13): Accueil, Voyages and the trip screens share it. */
    override fun observeFollowedTrips(memberId: String): Flow<List<Trip>> {
        val familyId = db.familyId
        return sharedFollowed.getOrPut(familyId to memberId) {
            listenFollowedTrips(FamilyRoot(db.db, fixed = familyId), memberId).sharedWhileUsed(scope)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sharedFollowed = ConcurrentHashMap<Pair<String, String>, Flow<List<Trip>>>()

    private fun listenFollowedTrips(root: FamilyRoot, memberId: String): Flow<List<Trip>> = callbackFlow {
        // The rules only let a member read the trips they follow, so the query must say so.
        val registration = root.collection(TRIPS)
            .whereArrayContains("readerIds", memberId)
            .meteredListener("FirestoreTripRepository:42") { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.toTrip() }.sortedWith(tripOrder))
                }
            }
        awaitClose { registration.remove() }
    }

    override fun observeGuestTrips(uid: String): Flow<List<fr.familia.app.core.model.GuestTrip>> = callbackFlow {
        // Every family at once (a collection group): the rules let a guest read only the trips naming them.
        val registration = db.collectionGroup(TRIPS)
            .whereArrayContains("guestUids", uid)
            .meteredListener("FirestoreTripRepository:guests") { snapshot, error ->
                when {
                    error != null -> {
                        trySend(emptyList())
                        close()
                    }
                    snapshot != null -> trySend(
                        snapshot.documents.mapNotNull { d ->
                            val trip = d.toTrip() ?: return@mapNotNull null
                            fr.familia.app.core.model.GuestTrip(familyOfPath(d.reference.path), trip)
                        }.sortedBy { it.trip.startDate },
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    override fun observeTripsWithGuest(uid: String): Flow<List<Trip>> = callbackFlow {
        // One family only (never a collection group): the admin principal reads every trip of a family they are in.
        val registration = db.collection(TRIPS)
            .whereArrayContains("guestUids", uid)
            .meteredListener("FirestoreTripRepository:withGuest") { snapshot, error ->
                when {
                    error != null -> {
                        trySend(emptyList())
                        close()
                    }
                    snapshot != null -> trySend(snapshot.documents.mapNotNull { it.toTrip() }.sortedWith(tripOrder))
                }
            }
        awaitClose { registration.remove() }
    }

    override fun observeTrip(id: String): Flow<Trip?> = callbackFlow {
        val registration = db.collection(TRIPS).document(id).meteredListener("FirestoreTripRepository:53") { snapshot, error ->
            when {
                // Unticked from the followers meanwhile: for this member, the trip is gone.
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    trySend(null)
                    close()
                }
                error != null -> close(error)
                snapshot != null -> trySend(snapshot.takeIf { it.exists() }?.toTrip())
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeSteps(tripId: String): Flow<List<TripStep>> = callbackFlow {
        val registration = steps(tripId).meteredListener("FirestoreTripRepository:68") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    trySend(emptyList())
                    close()
                }
                error != null -> close(error)
                snapshot != null -> trySend(snapshot.documents.mapNotNull { it.toStep() }.sortedWith(stepOrder))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun getTrip(id: String): Trip? {
        val trip = db.collection(TRIPS).document(id).get().metered("FirestoreTripRepository:82").await().takeIf { it.exists() }?.toTrip()
            ?: return null
        if (trip.guests.isEmpty()) return trip
        // Audit F1: the names and families of the guests are read by those who manage the trip only.
        val details = try {
            guests(id).get().metered("FirestoreTripRepository:guests").await().documents.associateBy { it.id }
        } catch (e: FirebaseFirestoreException) {
            emptyMap()
        }
        return trip.copy(
            guests = trip.guests.map { g ->
                val d = details[g.uid] ?: return@map g
                g.copy(name = d.getString("name") ?: g.name, familyId = d.getString("familyId") ?: g.familyId)
            },
        )
    }

    private fun guests(tripId: String) = db.collection(TRIPS).document(tripId).collection(GUESTS)

    override suspend fun pendingGuests(tripId: String): List<fr.familia.app.core.model.TripGuest> = try {
        guests(tripId).get().metered("FirestoreTripRepository:pendingGuests").await().documents
            .filter { it.id.startsWith(fr.familia.app.core.model.PENDING_GUEST_PREFIX) }
            .map { fr.familia.app.core.model.TripGuest(it.id, it.getString("name").orEmpty(), it.getString("familyId").orEmpty()) }
    } catch (e: FirebaseFirestoreException) {
        emptyList()
    }

    override suspend fun getStep(tripId: String, stepId: String): TripStep? =
        steps(tripId).document(stepId).get().metered("FirestoreTripRepository:85").await().takeIf { it.exists() }?.toStep()

    override fun newTripId(): String = db.collection(TRIPS).document().id

    override fun newStepId(tripId: String): String = steps(tripId).document().id

    override suspend fun saveTrip(trip: Trip, isNew: Boolean) {
        val ref = db.collection(TRIPS).document(trip.id)
        // Récit 125: a ship only for a cruise, at most MAX_SHIP_NAME characters (the rules refuse the rest).
        val ship = trip.shipName?.trim()?.take(MAX_SHIP_NAME)?.takeIf { it.isNotEmpty() && trip.kind == TripKind.Cruise }
        val fields = mapOf(
            "title" to trip.title,
            "startDate" to trip.startDate.toString(),
            "endDate" to trip.endDate.toString(),
            "participantIds" to trip.participantIds,
            "readerIds" to trip.readerIds,
            "landscape" to trip.landscape.key,
        ) + guestFields(trip, isNew) + mapOf(
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        // Audit F1: the guests' names and families go in trips/{t}/guests/{uid}, in the same batch.
        val kept = trip.guests.distinctBy { it.uid }.take(MAX_GUESTS)
        val gone = if (isNew) emptyList() else try {
            guests(trip.id).get().metered("FirestoreTripRepository:guests").await().documents.map { it.id }.filter { id -> kept.none { it.uid == id } }
        } catch (e: FirebaseFirestoreException) {
            emptyList()
        }
        val batch = db.batch()
        if (isNew) {
            batch.set(
                ref,
                fields + (if (trip.kind == TripKind.Classic) emptyMap() else mapOf("kind" to trip.kind.key)) +
                    (ship?.let { mapOf("shipName" to it) } ?: emptyMap()) + mapOf(
                    "creatorId" to trip.creatorId,
                    "creatorName" to trip.creatorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
        } else {
            batch.update(
                ref,
                fields + ("kind" to if (trip.kind == TripKind.Classic) FieldValue.delete() else trip.kind.key) +
                    ("shipName" to (ship ?: FieldValue.delete())),
            )
        }
        kept.forEach { g -> batch.set(guests(trip.id).document(g.uid), mapOf("name" to g.name.take(40), "familyId" to g.familyId)) }
        gone.forEach { batch.delete(guests(trip.id).document(it)) }
        batch.commit().await()
    }

    override suspend fun setCurrency(tripId: String, code: String?) {
        db.collection(TRIPS).document(tripId).update(
            mapOf(
                "currency" to (code?.takeIf { it.matches(CURRENCY_CODE) && it != "EUR" } ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun deleteTrip(id: String) {
        db.collection(TRIPS).document(id).delete().await()
    }

    override suspend fun moveSteps(tripId: String, moved: List<TripStep>, remindAts: Map<String, Instant?>) {
        if (moved.isEmpty()) return
        // One batch: the line never shows half of the trip moved.
        val batch = db.batch()
        moved.forEach { step -> batch.update(steps(tripId).document(step.id), stepFields(step, remindAts[step.id])) }
        batch.commit().await()
    }

    override suspend fun saveStep(tripId: String, step: TripStep, isNew: Boolean, remindAt: Instant?) {
        val ref = steps(tripId).document(step.id)
        val fields = stepFields(step, remindAt)
        if (isNew) {
            ref.set(fields + mapOf("arrivedAt" to null, "arrivedBy" to null, "arrivedByName" to null)).await()
        } else {
            ref.update(fields).await()
        }
    }

    private fun stepFields(step: TripStep, remindAt: Instant?): Map<String, Any?> =
        mapOf(
            "type" to step.type.firestoreValue,
            "place" to step.place,
            "departDate" to step.departDate.toString(),
            "departTime" to step.departTime?.hhmm(),
            "arriveDate" to step.arriveDate?.toString(),
            "arriveTime" to step.arriveTime?.hhmm(),
            "note" to step.note,
            "lat" to step.lat,
            "lng" to step.lng,
            "remindAt" to remindAt?.let { Timestamp(Date.from(it)) },
            "updatedAt" to FieldValue.serverTimestamp(),
        )

    override suspend fun deleteStep(tripId: String, stepId: String) {
        steps(tripId).document(stepId).delete().await()
    }

    override suspend fun markArrived(tripId: String, stepId: String, me: Member) {
        steps(tripId).document(stepId).update(
            mapOf(
                "arrivedAt" to FieldValue.serverTimestamp(),
                "arrivedBy" to me.id,
                "arrivedByName" to me.firstName,
                "remindAt" to null,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override fun observeOwnCover(tripId: String): Flow<fr.familia.app.core.place.PlacePhoto?> = callbackFlow {
        val registration = db.collection(TRIPS).document(tripId).collection(COVERS).document(OWN_COVER).meteredListener("FirestoreTripRepository:184") { snapshot, error ->
            when {
                // No longer followed, or rules not yet published: the drawn landscape.
                error != null -> {
                    trySend(null)
                    close()
                }
                snapshot != null -> trySend(
                    // Récit 124 b: a file of Storage, by its path.
                    snapshot.getString("photo")?.let { base ->
                        fr.familia.app.core.place.PlacePhoto(fr.familia.app.core.photo.SinglePhoto.photoPath(base), snapshot.getString("credit").orEmpty())
                    },
                )
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun ownCoverSenderId(tripId: String): String? = try {
        db.collection(TRIPS).document(tripId).collection(COVERS).document(OWN_COVER).get().metered("FirestoreTripRepository:203").await().getString("byId")
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    override suspend fun chooseOwnCover(tripId: String, base: String, me: Member) {
        db.collection(TRIPS).document(tripId).collection(COVERS).document(OWN_COVER).set(
            mapOf(
                "photo" to base,
                "credit" to "Photo de ${me.firstName}",
                "byId" to me.id,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun removeOwnCover(tripId: String) {
        db.collection(TRIPS).document(tripId).collection(COVERS).document(OWN_COVER).delete().await()
    }

    override fun observeStepCovers(tripId: String): Flow<Map<String, fr.familia.app.core.place.PlacePhoto>> = callbackFlow {
        val registration = db.collection(TRIPS).document(tripId).collection(COVERS).meteredListener("FirestoreTripRepository:226") { snapshot, error ->
            when {
                // No longer followed, or rules not yet published: the photos found.
                error != null -> {
                    trySend(emptyMap())
                    close()
                }
                snapshot != null -> trySend(
                    snapshot.documents.filter { it.id != OWN_COVER }.mapNotNull { doc ->
                        // Older photos chosen with « Autre photo » have no `photo`: they are left out.
                        doc.getString("photo")?.let { base ->
                            doc.id to fr.familia.app.core.place.PlacePhoto(fr.familia.app.core.photo.SinglePhoto.photoPath(base), doc.getString("credit").orEmpty())
                        }
                    }.toMap(),
                )
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun chooseStepCover(tripId: String, stepId: String, base: String, me: Member) {
        db.collection(TRIPS).document(tripId).collection(COVERS).document(stepId).set(
            mapOf(
                "photo" to base,
                "credit" to "Photo de ${me.firstName}",
                "byId" to me.id,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun removeStepCover(tripId: String, stepId: String) {
        db.collection(TRIPS).document(tripId).collection(COVERS).document(stepId).delete().await()
    }

    override suspend fun clearArrival(tripId: String, stepId: String) {
        steps(tripId).document(stepId).update(
            mapOf(
                "arrivedAt" to null,
                "arrivedBy" to null,
                "arrivedByName" to null,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override fun observeItems(tripId: String): Flow<List<TripItem>> = callbackFlow {
        val registration = items(tripId).meteredListener("FirestoreTripRepository:273") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    trySend(emptyList())
                    close()
                }
                error != null -> close(error)
                snapshot != null -> trySend(snapshot.documents.mapNotNull { it.toItem() }.sortedWith(itemOrder))
            }
        }
        awaitClose { registration.remove() }
    }

    override fun newItemId(tripId: String): String = items(tripId).document().id

    override suspend fun saveItem(tripId: String, item: TripItem, isNew: Boolean) {
        val fields = mapOf(
            "label" to item.label,
            "assigneeId" to item.assigneeId,
            "assigneeName" to item.assigneeName,
            "done" to item.done,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val ref = items(tripId).document(item.id)
        // An edit never sends « done »: a tick made meanwhile by someone else stays.
        if (isNew) ref.set(fields).await() else ref.update(fields - "done").await()
    }

    override suspend fun setItemAssignee(tripId: String, itemId: String, expectedId: String?, assignee: Member?): Boolean {
        val ref = items(tripId).document(itemId)
        return db.runTransaction { tx ->
            val line = tx.get(ref)
            if (!line.exists() || line.getString("assigneeId") != expectedId) return@runTransaction false
            tx.update(ref, mapOf("assigneeId" to assignee?.id, "assigneeName" to assignee?.firstName, "updatedAt" to FieldValue.serverTimestamp()))
            true
        }.await()
    }

    override suspend fun setItemDone(tripId: String, itemId: String, done: Boolean) {
        items(tripId).document(itemId).update(mapOf("done" to done, "updatedAt" to FieldValue.serverTimestamp())).await()
    }

    override suspend fun deleteItem(tripId: String, itemId: String) {
        items(tripId).document(itemId).delete().await()
    }

    private fun steps(tripId: String) = db.collection(TRIPS).document(tripId).collection(STEPS)

    private fun items(tripId: String) = db.collection(TRIPS).document(tripId).collection(ITEMS)

    private fun DocumentSnapshot.toItem(): TripItem? {
        val label = getString("label") ?: return null
        return TripItem(
            id = id,
            label = label,
            assigneeId = getString("assigneeId"),
            assigneeName = getString("assigneeName"),
            done = getBoolean("done") == true,
        )
    }

    /** Null for a document that does not have the expected shape (never shown rather than crash). */
    private fun DocumentSnapshot.toTrip(): Trip? {
        val start = getString("startDate")?.toDay() ?: return null
        val end = getString("endDate")?.toDay() ?: return null
        return Trip(
            id = id,
            title = getString("title").orEmpty(),
            startDate = start,
            endDate = end,
            participantIds = stringList("participantIds"),
            readerIds = stringList("readerIds"),
            creatorId = getString("creatorId").orEmpty(),
            creatorName = getString("creatorName").orEmpty(),
            landscape = TripLandscape.of(getString("landscape")),
            currency = getString("currency")?.takeIf { it.matches(CURRENCY_CODE) },
            kind = TripKind.of(getString("kind")),
            shipName = getString("shipName")?.takeIf { it.isNotBlank() },
            guests = guestsOf(this),
        )
    }

    private fun DocumentSnapshot.toStep(): TripStep? {
        val type = StepType.fromFirestore(getString("type")) ?: return null
        val depart = getString("departDate")?.toDay() ?: return null
        val arrivedBy = getString("arrivedBy")
        return TripStep(
            id = id,
            type = type,
            place = getString("place").orEmpty(),
            departDate = depart,
            departTime = getString("departTime")?.toTime(),
            arriveDate = getString("arriveDate")?.toDay(),
            arriveTime = getString("arriveTime")?.toTime(),
            note = getString("note"),
            lat = getDouble("lat"),
            lng = getDouble("lng"),
            // A « bien arrivé » tapped offline has no server time yet: the estimate shows it at once.
            arrival = arrivedBy?.let {
                TripArrival(
                    at = getTimestamp("arrivedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.toInstant(),
                    memberId = it,
                    name = getString("arrivedByName").orEmpty(),
                )
            },
        )
    }

    private fun DocumentSnapshot.stringList(field: String): List<String> =
        (get(field) as? List<*>)?.filterIsInstance<String>().orEmpty()

    private fun String.toDay(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

    private fun String.toTime(): LocalTime? = runCatching { LocalTime.parse(this) }.getOrNull()

    // Always HH:mm, as the rules expect (LocalTime.toString adds seconds when they are not zero).
    private fun LocalTime.hhmm(): String = LocalTime.of(hour, minute).toString()

    private companion object {
        const val TRIPS = "trips"
        const val STEPS = "steps"
        const val ITEMS = "items"
        const val COVERS = "covers"
        /** The photo of their own for the cover of a trip (récit 124 b). */
        const val OWN_COVER = "_own"
        private val CURRENCY_CODE = Regex("[A-Z]{3}")
    }
}

/** Plusieurs familles (DEV-9): « trips/t1 » is in the family of today, « families/f2/trips/t1 » in f2. */
internal fun familyOfPath(path: String): String {
    val parts = path.split('/')
    return if (parts.size >= 4 && parts[0] == fr.familia.app.core.family.FamilyRoot.FAMILIES) parts[1] else fr.familia.app.core.family.FamilyRoot.ROOT_FAMILY
}

/** At most 40 followers of other families (the rules). */
internal const val MAX_GUESTS = 40

/** The subcollection of the names and families of the guests (audit F1). */
internal const val GUESTS = "guests"

/**
 * The guests on the trip itself: their accounts only (guestUids). Their names and families live in
 * trips/{t}/guests/{uid}, read by those who manage the trip only (audit F1): a member of one family
 * never learns there that a relative is elsewhere. The old fields of an earlier version go.
 */
internal fun guestFields(trip: Trip, isNew: Boolean): Map<String, Any> {
    val old = if (isNew) emptyMap() else mapOf("guestNames" to FieldValue.delete(), "guestFamilies" to FieldValue.delete())
    // Members without the app yet only have their waiting line in trips/{t}/guests (07/12).
    val accounts = trip.guests.filterNot { it.isPending }.distinctBy { it.uid }
    return if (accounts.isEmpty()) {
        if (isNew) emptyMap() else old + ("guestUids" to FieldValue.delete())
    } else {
        old + ("guestUids" to accounts.take(MAX_GUESTS).map { it.uid })
    }
}

private fun guestsOf(d: DocumentSnapshot): List<fr.familia.app.core.model.TripGuest> {
    val uids = (d.get("guestUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
    val names = d.get("guestNames") as? Map<*, *> ?: emptyMap<String, String>()
    val families = d.get("guestFamilies") as? Map<*, *> ?: emptyMap<String, String>()
    return uids.map { uid -> fr.familia.app.core.model.TripGuest(uid, names[uid] as? String ?: "", families[uid] as? String ?: "") }
}
