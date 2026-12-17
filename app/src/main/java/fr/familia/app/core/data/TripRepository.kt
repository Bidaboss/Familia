package fr.familia.app.core.data

import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripItem
import fr.familia.app.core.model.TripStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant

/** Access to the trips (PRD, V3). Screens never talk to Firestore directly. */
interface TripRepository {
    /** The trips [memberId] follows, past ones included, updated live (and from the offline cache). */
    fun observeFollowedTrips(memberId: String): Flow<List<Trip>>

    /** One trip, updated live; null once it is deleted or no longer followed. */
    /** The same trips, read once from the server: the documents kept offline follow them (récit 137). */
    suspend fun followedTripsFromServer(memberId: String): List<Trip> = observeFollowedTrips(memberId).first()

    fun observeTrip(id: String): Flow<Trip?>

    /** Plusieurs familles (DEV-9): the trips of other families that the account [uid] follows as a guest. */
    fun observeGuestTrips(uid: String): Flow<List<fr.familia.app.core.model.GuestTrip>> = kotlinx.coroutines.flow.flowOf(emptyList())

    /**
     * « Voir comme » (retour d'essai du 17/12): the trips of this family that the account [uid]
     * follows as a guest, read by the admin principal (who reads every trip of a family they are in).
     * Empty when they cannot be read.
     */
    fun observeTripsWithGuest(uid: String): Flow<List<Trip>> = kotlinx.coroutines.flow.flowOf(emptyList())

    /** The steps of a trip, in [stepOrder], updated live. */
    fun observeSteps(tripId: String): Flow<List<TripStep>>

    suspend fun getTrip(id: String): Trip?

    /**
     * The members of another family ticked as followers of the trip [tripId] before they have the
     * app: they follow it at their first sign-in. Read by those who manage the trip only.
     */
    suspend fun pendingGuests(tripId: String): List<fr.familia.app.core.model.TripGuest> = emptyList()

    suspend fun getStep(tripId: String, stepId: String): TripStep?

    fun newTripId(): String

    fun newStepId(tripId: String): String

    /** Creates the trip, or updates it when [isNew] is false (creator and creation time never change). */
    suspend fun saveTrip(trip: Trip, isNew: Boolean)

    /**
     * « Monnaie » (récit 105, règle 42): the currency of the trip, an ISO code; null or « EUR » is
     * the euro. Only the creator or the admin principal (the rules). Touches nothing else.
     */
    suspend fun setCurrency(tripId: String, code: String?)

    /** Deletes the trip; its steps are deleted on the server. */
    suspend fun deleteTrip(id: String)

    /**
     * Creates or updates a step. [remindAt] is when the participants are reminded to say « bien
     * arrivé » (null for no reminder). The arrival is never changed here.
     */
    suspend fun saveStep(tripId: String, step: TripStep, isNew: Boolean, remindAt: Instant?)

    /**
     * Existing steps whose dates moved together (« Le trajet », one night more or less, règle 16),
     * each with its new reminder. Written at once where the store allows it.
     */
    suspend fun moveSteps(tripId: String, moved: List<TripStep>, remindAts: Map<String, Instant?>) {
        moved.forEach { saveStep(tripId, it, isNew = false, remindAt = remindAts[it.id]) }
    }

    suspend fun deleteStep(tripId: String, stepId: String)

    /** « Bien arrivé » by [me], for everyone of the trip. The reminder is cancelled. */
    suspend fun markArrived(tripId: String, stepId: String, me: Member)

    /** Takes back a « bien arrivé » tapped by mistake. */
    suspend fun clearArrival(tripId: String, stepId: String)

    /** The photo added by hand for the cover of the trip (récit 124 b), by its path in Storage; null: none. */
    fun observeOwnCover(tripId: String): Flow<fr.familia.app.core.place.PlacePhoto?> = kotlinx.coroutines.flow.flowOf(null)

    /** Who sent the photo of the cover (byId), for carte EXPERT-2 when the trip is shared; null: none, or not readable. */
    suspend fun ownCoverSenderId(tripId: String): String? = null

    /**
     * [me] puts their own photo, sent beforehand to Storage at [base] (récit 124 b), on the cover of
     * the trip, credited « Photo de » and their first name ([observeOwnCover]).
     */
    suspend fun chooseOwnCover(tripId: String, base: String, me: Member) = Unit

    /** Takes the photo of their own off the cover: the photo found comes back. */
    suspend fun removeOwnCover(tripId: String) = Unit

    /**
     * Récit 140: the photo chosen for each step, by step id (trips/{tripId}/covers/{stepId}), by its
     * path in Storage; a step without one keeps the photo found automatically.
     */
    fun observeStepCovers(tripId: String): Flow<Map<String, fr.familia.app.core.place.PlacePhoto>> = kotlinx.coroutines.flow.flowOf(emptyMap())

    /**
     * [me] puts on [stepId] the photo at [base]: one sent beforehand to Storage ([stepCoverBase]) or
     * one of the album of the trip ([albumCoverBase]), credited « Photo de » and their first name.
     */
    suspend fun chooseStepCover(tripId: String, stepId: String, base: String, me: Member) = Unit

    /** « Remettre la photo automatique »: the photo found comes back. */
    suspend fun removeStepCover(tripId: String, stepId: String) = Unit

    /** The checklist of a trip (récit 13), in [itemOrder], updated live. */
    fun observeItems(tripId: String): Flow<List<TripItem>>

    fun newItemId(tripId: String): String

    /** Creates a line of the checklist, or updates its label and who is in charge (never whether it is done). */
    suspend fun saveItem(tripId: String, item: TripItem, isNew: Boolean)

    /**
     * « Je m'en charge » / « Je ne peux plus » (récit 62): sets who is in charge of the line, only
     * when it is still [expectedId] (null: free). Touches nothing else. False when someone was faster.
     */
    suspend fun setItemAssignee(tripId: String, itemId: String, expectedId: String?, assignee: Member?): Boolean

    /** Ticks or unticks a line, without touching the rest. */
    suspend fun setItemDone(tripId: String, itemId: String, done: Boolean)

    suspend fun deleteItem(tripId: String, itemId: String)
}

/** What is left to do first, then by label. */
val itemOrder: Comparator<TripItem> = compareBy<TripItem>({ it.done }, { it.label.lowercase() })

/** Steps by departure: day, then steps without a time first, then time, then place. */
val stepOrder: Comparator<TripStep> =
    compareBy<TripStep>({ it.departDate }, { it.departTime != null }, { it.departTime }, { it.place.lowercase() })

/** Trips by start date, then title. */
val tripOrder: Comparator<Trip> = compareBy<Trip>({ it.startDate }, { it.endDate }, { it.title.lowercase() })
