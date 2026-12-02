package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.TripPlaceKind
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ajouter-pastilles, décision finale (02/12): the date on the thread and the pastilles under a day. */
class DayProgrammeTest {

    @Test
    fun `the pastilles under a day are Resto and Spot only, road trips too`() {
        assertEquals(listOf(TripPlaceKind.Restaurant, TripPlaceKind.Spot), DAY_CHIP_KINDS)
    }

    @Test
    fun `the pastilles carry the emojis of the maquette`() {
        assertEquals("🍽️", chipEmoji(TripPlaceKind.Restaurant))
        assertEquals("📍", chipEmoji(TripPlaceKind.Spot))
    }

    @Test
    fun `the date on the thread is short and in small letters`() {
        assertEquals("lun. 12", railDate(LocalDate.of(2027, 4, 12)))
        assertEquals("sam. 1er", railDate(LocalDate.of(2027, 5, 1)))
    }
}
