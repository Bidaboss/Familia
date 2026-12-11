package fr.familia.app.feature.trips.trace

import fr.familia.app.feature.trips.TripTraceDestination

/**
 * « Voir le tracé » of a notification (récit 151, écrans D and E): the trip to open, then its trace of
 * [day]. Carried in the same door as a trip (« tripId@yyyy-MM-dd »): a trip id has no « @ ».
 */
fun traceLink(tripId: String, day: String): String = "$tripId@$day"

/** The trace of [link] (see [traceLink]), else null: a plain trip. */
fun traceLinkOf(link: String): TripTraceDestination? {
    val parts = link.split('@')
    return if (parts.size == 2 && parts.all { it.isNotBlank() }) TripTraceDestination(parts[0], parts[1]) else null
}
