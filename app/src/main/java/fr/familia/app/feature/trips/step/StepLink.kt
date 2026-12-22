package fr.familia.app.feature.trips.step

import fr.familia.app.feature.trips.TripDetailDestination

/**
 * The transport of a « rappel du départ » (AUDIT-31): the trip to open, then [stepId] read over it.
 * Carried in the same door as a trip (« tripId#stepId »), as [fr.familia.app.feature.trips.trace.traceLink]:
 * an id has no « # ».
 */
fun stepLink(tripId: String, stepId: String): String = "$tripId#$stepId"

/** The trip and the step of [link] (see [stepLink]), else null: a plain trip. */
fun stepLinkOf(link: String): TripDetailDestination? {
    val parts = link.split('#')
    return if (parts.size == 2 && parts.all { it.isNotBlank() }) TripDetailDestination(parts[0], readStep = parts[1]) else null
}
