package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.feature.trips.place.PlanDay
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** AUDIT-18: empty days in a row are one line. */
class EmptyDayRunsTest {
    private val start = LocalDate.of(2027, 3, 13)
    private val spot = TripPlace("p", "s", TripPlaceKind.Spot, "Le pont", null, null, null, null, null)

    private fun days(count: Int, busy: Set<Int> = emptySet()) =
        (1..count).map { n -> PlanDay(start.plusDays(n - 1L), n, if (n in busy) listOf(spot) else emptyList()) }

    @Test
    fun `six empty days between arrival and departure make one line`() {
        val d = days(8)
        val runs = dayRuns(d, d.last().date)
        // Arrival alone, days 2 to 7 together, departure alone.
        assertEquals(listOf(1, 6, 1), runs.map { it.size })
        assertEquals(2, runs[1].first().number)
        assertEquals(7, runs[1].last().number)
    }

    @Test
    fun `a planned day cuts the run and a lone empty day stays a card`() {
        val d = days(7, busy = setOf(4))
        val runs = dayRuns(d, d.last().date)
        // 1 | 2-3 | 4 | 5-6 | 7
        assertEquals(listOf(1, 2, 1, 2, 1), runs.map { it.size })
        val e = days(5, busy = setOf(3))
        assertEquals(listOf(1, 1, 1, 1, 1), dayRuns(e, e.last().date).map { it.size })
    }

    @Test
    fun `the dates of a run say the month once`() {
        assertEquals("15" to "19\u00A0mars", emptyRunDates(LocalDate.of(2027, 3, 15), LocalDate.of(2027, 3, 19)))
        assertEquals("30\u00A0mars" to "2\u00A0avril", emptyRunDates(LocalDate.of(2027, 3, 30), LocalDate.of(2027, 4, 2)))
    }
}
