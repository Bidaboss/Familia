package fr.familia.app.feature.trips.place

import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.place.FoundPlace
import java.time.LocalDate
import java.time.LocalTime

/**
 * Where a place is, as chosen in a search (règle 20) or as saved: its name then, its address and
 * its point. It stays true only while the typed name is still [name].
 */
data class PlacePick(val name: String, val address: String? = null, val lat: Double? = null, val lng: Double? = null)

/** What is being typed on the page of a place (récit 103, règle 21): its name, the hour, a note, a cost. */
data class PlaceForm(
    val name: String = "",
    val arriveTime: LocalTime? = null,
    val note: String = "",
    /** As typed: « 80 », « 12,50 »; empty for none. */
    val cost: String = "",
    /** The place chosen in the search, or the saved one; null when the name was only typed. */
    val pick: PlacePick? = null,
    /** Récit 122: the day of a restaurant or a spot, null for « À caser ». */
    val day: LocalDate? = null,
    /** Récit 122: the nights of an accommodation, both null for the whole stay. */
    val checkIn: LocalDate? = null,
    val checkOut: LocalDate? = null,
    /** Récit 138, an excursion: its length as typed (« 3 », « 2 h 30 », « 45 min »), empty for none. */
    val duration: String = "",
    /** Récit 138, an excursion: « ⚓ Du bateau » (the default) or « 🏠 À notre façon ». */
    val byShip: Boolean = true,
    /** Récit 138, an excursion: where to meet, what it is, the number of the booking. */
    val meetingPoint: String = "",
    val presentation: String = "",
    val bookingNumber: String = "",
) {
    /** The place to save under [stepId], with the address and the point of [pick] when its name is still the one typed. */
    fun toPlace(id: String, stepId: String, kind: TripPlaceKind): TripPlace {
        // A new name is another place: its old address and point would lie.
        val where = pick?.takeIf { it.name == name.trim() }
        return TripPlace(
            id = id,
            stepId = stepId,
            kind = kind,
            name = name.trim(),
            address = where?.address,
            lat = where?.lat?.takeIf { where.lng != null },
            lng = where?.lng?.takeIf { where.lat != null },
            arriveTime = arriveTime,
            note = note.trim().ifEmpty { null },
            cost = parseCost(cost),
            day = day.takeIf { kind != TripPlaceKind.Lodging },
            checkIn = checkIn.takeIf { kind == TripPlaceKind.Lodging && checkOut != null && checkIn != null && checkIn < checkOut },
            checkOut = checkOut.takeIf { kind == TripPlaceKind.Lodging && checkIn != null && checkOut != null && checkIn < checkOut },
            durationMinutes = parseDuration(duration).takeIf { kind == TripPlaceKind.Excursion },
            byShip = byShip.takeIf { kind == TripPlaceKind.Excursion },
            meetingPoint = meetingPoint.trim().ifEmpty { null }.takeIf { kind == TripPlaceKind.Excursion },
            presentation = presentation.trim().ifEmpty { null }.takeIf { kind == TripPlaceKind.Excursion },
            bookingNumber = bookingNumber.trim().ifEmpty { null }.takeIf { kind == TripPlaceKind.Excursion },
        )
    }

    /** [found] in place of the name and the location; the hour, the note and the cost stay. */
    fun choose(found: FoundPlace): PlaceForm = copy(
        name = found.name.take(MAX_PLACE_NAME),
        pick = PlacePick(found.name.take(MAX_PLACE_NAME), found.address, found.lat, found.lng),
    )

    companion object {
        fun from(place: TripPlace) = PlaceForm(
            name = place.name,
            arriveTime = place.arriveTime,
            note = place.note.orEmpty(),
            cost = place.cost?.let(::costText).orEmpty(),
            pick = PlacePick(place.name, place.address, place.lat, place.lng),
            day = place.day,
            checkIn = place.checkIn,
            checkOut = place.checkOut,
            duration = place.durationMinutes?.let(::durationText).orEmpty(),
            byShip = place.byShip ?: true,
            meetingPoint = place.meetingPoint.orEmpty(),
            presentation = place.presentation.orEmpty(),
            bookingNumber = place.bookingNumber.orEmpty(),
        )
    }
}

enum class PlaceFormError { NameMissing, NameTooLong, NoteTooLong, CostInvalid, DurationInvalid, MeetingPointTooLong, PresentationTooLong, BookingTooLong }

/** Same limits as the security rules. */
const val MAX_PLACE_NAME = 120
const val MAX_PLACE_NOTE = 600
const val MAX_PLACE_COST = 1_000_000.0
/** Récit 138: the limits of the texts of an excursion, as the security rules. */
const val MAX_EXCURSION_MEETING = 200
const val MAX_EXCURSION_PRESENTATION = 600
const val MAX_EXCURSION_BOOKING = 60
/** An excursion lasts at most a day. */
const val MAX_EXCURSION_MINUTES = 24 * 60

fun validate(form: PlaceForm): Set<PlaceFormError> = buildSet {
    val name = form.name.trim()
    if (name.isEmpty()) add(PlaceFormError.NameMissing)
    if (name.length > MAX_PLACE_NAME) add(PlaceFormError.NameTooLong)
    if (form.note.trim().length > MAX_PLACE_NOTE) add(PlaceFormError.NoteTooLong)
    if (form.cost.isNotBlank() && parseCost(form.cost) == null) add(PlaceFormError.CostInvalid)
    if (form.duration.isNotBlank() && parseDuration(form.duration) == null) add(PlaceFormError.DurationInvalid)
    if (form.meetingPoint.trim().length > MAX_EXCURSION_MEETING) add(PlaceFormError.MeetingPointTooLong)
    if (form.presentation.trim().length > MAX_EXCURSION_PRESENTATION) add(PlaceFormError.PresentationTooLong)
    if (form.bookingNumber.trim().length > MAX_EXCURSION_BOOKING) add(PlaceFormError.BookingTooLong)
}

/**
 * The length of an excursion in minutes (récit 138): « 3 » or « 3 h » is three hours, « 2 h 30 »,
 * « 2h30 » or « 2,5 » two and a half, « 45 min » three quarters of an hour; null when blank, nought,
 * longer than a day or not understood.
 */
fun parseDuration(text: String): Int? {
    val clean = text.trim().lowercase().replace(Regex("[\\s\\u00A0]+"), "") // The field starts from durationText, with its U+00A0.
    if (clean.isEmpty()) return null
    val minutes = Regex("^(\\d{1,4})(min|mn|m)$").find(clean)?.let { it.groupValues[1].toInt() }
        ?: Regex("^(\\d{1,2})h(\\d{1,2})?(min|mn)?$").find(clean)?.let { m ->
            val extra = m.groupValues[2].ifEmpty { "0" }.toInt()
            if (extra >= 60) null else m.groupValues[1].toInt() * 60 + extra
        }
        ?: Regex("^(\\d{1,2})([.,](\\d{1,2}))?$").find(clean)?.let { m ->
            val hours = (m.groupValues[1] + "." + m.groupValues[3].ifEmpty { "0" }).toDouble()
            Math.round(hours * 60).toInt()
        }
    return minutes?.takeIf { it in 1..MAX_EXCURSION_MINUTES }
}

/** « 3 h », « 2 h 30 », « 45 min »: the length of an excursion, as said in French. */
fun durationText(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60}\u00A0h"
    else -> "${minutes / 60}\u00A0h\u00A0${"%02d".format(java.util.Locale.ROOT, minutes % 60)}"
}

/** « 12,50 », « 12.5 » or « 1 200 » as a number of at most two decimals; null when blank, negative, too big or not a number. */
fun parseCost(text: String): Double? {
    val clean = text.replace(Regex("[\\s\\u00A0\\u202F€$£]"), "").replace(',', '.')
    if (clean.isEmpty() || !clean.matches(Regex("^\\d+(\\.\\d{1,2})?$"))) return null
    return clean.toDoubleOrNull()?.takeIf { it in 0.0..MAX_PLACE_COST }
}

/** « 80 » or « 12,50 », as a French phone shows a price. */
fun costText(cost: Double): String =
    if (cost % 1.0 == 0.0) cost.toLong().toString() else String.format(java.util.Locale.FRANCE, "%.2f", cost)
