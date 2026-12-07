package fr.familia.app.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * A trip (PRD, V3): a shared travel log. [participantIds] take part and fill in the steps;
 * [readerIds] follow it and are the only ones who can read it (récit 12). Participants always
 * follow it. [creatorName] keeps the trip readable once its creator has left the family.
 */
data class Trip(
    val id: String,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val participantIds: List<String>,
    val readerIds: List<String>,
    val creatorId: String,
    val creatorName: String,
    /** The decor of the path (récit 81, DESIGN-53); an older trip has none and stays in the dunes. */
    val landscape: TripLandscape = TripLandscape.Dunes,
    /** « Monnaie » (récit 105, règle 42): one currency per trip, its ISO code; null is the euro. */
    val currency: String? = null,
    /** « Type de voyage » (demande de l'admin du 29/11): a cruise, a road trip, or a classic trip. */
    val kind: TripKind = TripKind.Classic,
    /** A cruise (récit 125): the name of the ship, if given; null for any other trip. */
    val shipName: String? = null,
    /**
     * Plusieurs familles (DEV-9): its followers of another family, by their account. The trip stays
     * in its family; they read it and comment in its one thread, nothing else of this family.
     */
    val guests: List<TripGuest> = emptyList(),
)

/** A follower of a trip from another family (DEV-9): their account, first name and family. */
data class TripGuest(val uid: String, val name: String, val familyId: String) {
    /** A member of another family without the app yet: they follow once they sign in (07/12). */
    val isPending: Boolean get() = uid.startsWith(PENDING_GUEST_PREFIX)
}

/** The id of the waiting line of a member without the app (trips/{t}/guests/m-{memberId}). */
const val PENDING_GUEST_PREFIX = "m-"

fun pendingGuestId(memberId: String): String = PENDING_GUEST_PREFIX + memberId

/** A trip of another family that this account follows as a guest (DEV-9), and that family. */
data class GuestTrip(val familyId: String, val trip: Trip)

/** The longest name of a ship (récit 125). */
const val MAX_SHIP_NAME = 60

/** The kinds of trip, [key] as stored in Firestore; a classic trip stores none. */
enum class TripKind(val key: String) {
    Classic("classique"),
    Cruise("croisiere"),
    RoadTrip("roadtrip"),
    ;

    companion object {
        /** Classic for a trip without kind, or one this version does not know. */
        fun of(key: String?): TripKind = entries.firstOrNull { it.key == key } ?: Classic
    }
}

/** The six landscapes of a trip, [key] as stored in Firestore. */
enum class TripLandscape(val key: String) {
    Dunes("dunes"),
    Sea("mer"),
    Mountain("montagne"),
    Country("campagne"),
    City("ville"),
    Snow("neige"),
    ;

    companion object {
        /** Dunes for a trip without landscape, or one this version does not know. */
        fun of(key: String?): TripLandscape = entries.firstOrNull { it.key == key } ?: Dunes
    }
}

/** The kinds of step of récit 11, in the order of the form. */
enum class StepType(val firestoreValue: String) {
    Flight("flight"),
    Train("train"),
    /** « Bus » (récit 112, règle 46): reminded the day before and the morning, like a flight or a train. */
    Bus("bus"),
    Car("car"),
    /** « Bateau » (récit 125): the transport of a cruise. */
    Boat("boat"),
    Lodging("lodging"),
    Activity("activity"),
    ;

    companion object {
        fun fromFirestore(value: String?): StepType? = entries.firstOrNull { it.firestoreValue == value }
    }
}

/** « Bien arrivé », said once by one participant for everyone of the trip (récit 14). */
data class TripArrival(val at: Instant?, val memberId: String, val name: String)

/**
 * One step of a trip: where, when it leaves and when it should arrive. No position is ever stored:
 * the family only knows what the participants type and the « bien arrivé » they tap.
 */
data class TripStep(
    val id: String,
    val type: StepType,
    val place: String,
    val departDate: LocalDate,
    val departTime: LocalTime?,
    val arriveDate: LocalDate?,
    val arriveTime: LocalTime?,
    val note: String?,
    val arrival: TripArrival? = null,
    /**
     * Where the place is on the map of the trip (récit 87), found by the phone when the step is
     * saved; both null when the place was not found. Never typed by the member.
     */
    val lat: Double? = null,
    val lng: Double? = null,
) {
    /** True when the step has a point on the map. */
    val hasPosition: Boolean get() = lat != null && lng != null
}

/**
 * One line of the trip checklist (récit 13): something to bring or to book, maybe in someone's
 * charge, ticked once done. Only the participants change it; the followers read it.
 */
data class TripItem(
    val id: String,
    val label: String,
    /** A participant in charge, or null when nobody has taken it yet. */
    val assigneeId: String?,
    /** Kept so the line stays readable once that member has left the trip. */
    val assigneeName: String?,
    val done: Boolean,
)
