package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.TripPlaceKind
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ajouter-pastilles D (02/12): the date on the thread and the pastilles of a gap. */
class DayProgrammeTest {

    @Test
    fun `one destination offers Resto and Spot, two destinations add Héberg`() {
        assertEquals(listOf(TripPlaceKind.Restaurant, TripPlaceKind.Spot), gapKinds(multi = false))
        assertEquals(listOf(TripPlaceKind.Restaurant, TripPlaceKind.Spot, TripPlaceKind.Lodging), gapKinds(multi = true))
    }

    @Test
    fun `the date on the thread is short and in small letters`() {
        assertEquals("lun. 12", railDate(LocalDate.of(2027, 4, 12)))
        assertEquals("sam. 1er", railDate(LocalDate.of(2027, 5, 1)))
    }
}
