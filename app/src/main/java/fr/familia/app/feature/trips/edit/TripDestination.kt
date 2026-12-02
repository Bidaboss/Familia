package fr.familia.app.feature.trips.edit

import fr.familia.app.core.place.Place
import fr.familia.app.feature.trips.carnet.countryName

/**
 * The name a trip takes from its destination (récit 95): the first part of the address, « La
 * Samoure » out of « La Samoure, Les Camilles, France », at most [MAX_TRIP_TITLE] characters. The
 * member can still change it.
 */
fun destinationName(place: Place): String {
    val text = place.title.orEmpty()
    val first = text.substringBefore(',').trim().ifEmpty { text.trim() }
    return first.take(MAX_TRIP_TITLE)
}

/**
 * The second line of a proposed place (vague 2, « Où allez-vous ? » and « Nouvelle destination »):
 * « Vestland · Norvège », its region then its country, each once and never the name again.
 */
fun placeSubtitle(name: String, region: String?, countryCode: String?): String {
    val country = countryCode?.trim()?.takeIf { it.length == 2 }?.let(::countryName)
    return listOfNotNull(region, country).map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals(name.trim(), ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .joinToString(" · ")
}

/** What the phone's geocoder gave for a search: the places, or a reason why there is none. */
sealed interface DestinationSearch {
    data object Idle : DestinationSearch
    data object Searching : DestinationSearch
    data class Found(val places: List<Place>) : DestinationSearch
    data object NothingFound : DestinationSearch
}

/** DESIGN-103 A: the places come while the member types, from this many letters. */
const val SUGGEST_MIN_CHARS = 3

/** Typing pauses this long before the phone's geocoder is asked: one question per pause, not per letter. */
const val SUGGEST_PAUSE_MS = 450L

/** What to ask the geocoder while the member types: the trimmed text, or null when it is too short or a place is chosen. */
fun suggestionQuery(typed: String, chosen: Place?): String? =
    typed.trim().takeIf { chosen == null && it.length >= SUGGEST_MIN_CHARS }
