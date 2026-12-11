package fr.familia.app.feature.trips.trace

import fr.familia.app.core.data.SharedTrace
import java.time.LocalDate

/**
 * The traces shared of a trip (récit 151, lot 3): what the story of the day (écran G), the card
 * « Aujourd'hui » and the whole route at the end show. Pure, so it is tested without a phone.
 */
object SharedTraces {
    /** The traces of [day], one per person, in the order of their first names. */
    fun ofDay(traces: List<SharedTrace>, day: LocalDate): List<SharedTrace> =
        traces.filter { it.day == day && it.line.size >= 2 }.distinctBy { it.memberId }.sortedWith(compareBy({ it.name }, { it.memberId }))

    /**
     * The colour of each person, the same on every day and every screen of the trip: by the order of
     * the ids of those who go (a trace is only shared by one of them).
     */
    fun colorsOf(participantIds: List<String>): Map<String, Int> =
        participantIds.distinct().sorted().withIndex().associate { (i, id) -> id to i }

    /** The whole route (DESIGN-2): every day shared, by day then person, each a line of its own. */
    fun route(traces: List<SharedTrace>): List<SharedTrace> =
        traces.filter { it.line.size >= 2 }.sortedWith(compareBy({ it.day }, { it.memberId }))

    /** The km of each person over the whole trip, the most first: the legend of the route. */
    fun kmByPerson(traces: List<SharedTrace>): List<Pair<SharedTrace, Double>> =
        traces.groupBy { it.memberId }.map { (_, mine) -> mine.maxBy { it.day } to mine.sumOf { it.km } }.sortedByDescending { it.second }
}
