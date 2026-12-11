package fr.familia.app.feature.trips.trace

import fr.familia.app.core.data.SharedTrace
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SharedTracesTest {
    private val day = LocalDate.of(2027, 4, 13)
    private val line = listOf(45.7 to 1.0, 45.71 to 1.01)

    private fun trace(memberId: String, name: String, on: LocalDate = day, km: Double = 1.0, points: List<Pair<Double, Double>> = line) =
        SharedTrace(memberId, name, on, points, km, 540, 1100, emptyList())

    @Test
    fun `the traces of a day, one per person, by first name, never a line of one point`() {
        val all = listOf(
            trace("m2", "Noé"),
            trace("m1", "Lou"),
            trace("m1", "Lou"),
            trace("m3", "Inès", on = day.plusDays(1)),
            trace("m4", "Sam", points = line.take(1)),
        )
        assertEquals(listOf("Lou", "Noé"), SharedTraces.ofDay(all, day).map { it.name })
    }

    @Test
    fun `each person keeps their colour on every day`() {
        val colors = SharedTraces.colorIndex(listOf(trace("m2", "Noé"), trace("m1", "Lou"), trace("m2", "Noé", on = day.plusDays(1))))
        assertEquals(mapOf("m1" to 0, "m2" to 1), colors)
    }

    @Test
    fun `the whole route goes day by day, the km added per person`() {
        val all = listOf(
            trace("m2", "Noé", on = day.plusDays(1), km = 3.0),
            trace("m1", "Lou", km = 2.0),
            trace("m2", "Noé", km = 4.0),
        )
        assertEquals(listOf(day to "m1", day to "m2", day.plusDays(1) to "m2"), SharedTraces.route(all).map { it.day to it.memberId })
        assertEquals(listOf("m2" to 7.0, "m1" to 2.0), SharedTraces.kmByPerson(all).map { it.first.memberId to it.second })
    }
}
