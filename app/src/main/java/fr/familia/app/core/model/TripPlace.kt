package fr.familia.app.core.model

import java.time.LocalDate
import java.time.LocalTime

/**
 * The kinds of place a destination programmes (récit 103, règles 18 to 21), [key] as stored in
 * Firestore; an excursion of a cruise (récit 138) is one more kind: a version without it skips it.
 */
enum class TripPlaceKind(val key: String) {
    Lodging("lodging"),
    Restaurant("restaurant"),
    Spot("spot"),
    Excursion("excursion"),
    ;

    companion object {
        fun of(key: String?): TripPlaceKind? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A place programmed under a destination of a trip (récit 103): where to sleep, where to eat, what
 * to see. [stepId] is the destination (a step of the trip). [arriveTime] and [note] are what the
 * page of the place asks (règle 21); [cost] is optional, in the currency of the trip (règle 40).
 * Kept in `trips/{tripId}/places/{placeId}`: read by the followers, written by the participants,
 * as the steps.
 *
 * Récit 122 (DESIGN-GAZETTE-1 A): a restaurant or a spot has its [day] in the stay, null when it
 * has none yet (« À caser »); an accommodation has its nights, from [checkIn] to the morning of
 * [checkOut], null for the whole stay. A day outside the stay (the stay was made shorter) is read as
 * « À caser », never rewritten.
 */
data class TripPlace(
    val id: String,
    val stepId: String,
    val kind: TripPlaceKind,
    val name: String,
    val address: String?,
    val lat: Double?,
    val lng: Double?,
    val arriveTime: LocalTime?,
    val note: String?,
    val cost: Double? = null,
    val day: LocalDate? = null,
    val checkIn: LocalDate? = null,
    val checkOut: LocalDate? = null,
    /** Récit 138, an excursion: how long it lasts in minutes, null when not said. */
    val durationMinutes: Int? = null,
    /** Récit 138, an excursion: « ⚓ Du bateau » (true) or « 🏠 À notre façon » (false); null for the other kinds. */
    val byShip: Boolean? = null,
    /** Récit 138, an excursion: where to meet (« Quai 3, devant le bateau »), null for none. */
    val meetingPoint: String? = null,
    /** Récit 138, an excursion: what it is, in two or three lines, null for none. */
    val presentation: String? = null,
    /** Récit 138, an excursion: the number of its booking (« 4521 »), never guessed, null for none. */
    val bookingNumber: String? = null,
) {
    val hasPosition: Boolean get() = lat != null && lng != null
}
