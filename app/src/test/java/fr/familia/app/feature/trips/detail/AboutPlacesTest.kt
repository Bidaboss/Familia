package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.TripStep
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pastille « À savoir » (03/12): the destination of today comes first in the sheet. */
class AboutPlacesTest {
    private fun day(d: Int) = LocalDate.of(2027, 8, d)
    private fun stay(id: String, from: Int, to: Int, number: Int) =
        TimelineRow.Destination(TripStep(id, StepType.Lodging, id, day(from), null, day(to), null, null), number, day(from), day(to))

    private val first = stay("Port-Joie", 1, 3, 1)
    private val second = stay("Clairval", 3, 5, 2)
    private val third = stay("Val-de-Brume", 5, 7, 3)
    private val all = listOf(first, second, third)

    @Test
    fun `the destination of today first, then the others in their order`() {
        assertEquals(listOf(second, first, third), aboutPlacesOrder(all, second))
        assertEquals(all, aboutPlacesOrder(all, first))
    }

    @Test
    fun `before or after the trip, the order of the trip`() {
        assertEquals(all, aboutPlacesOrder(all, null))
        assertEquals(all, aboutPlacesOrder(all, stay("Bourg-Clair", 9, 10, 4)))
    }
}
