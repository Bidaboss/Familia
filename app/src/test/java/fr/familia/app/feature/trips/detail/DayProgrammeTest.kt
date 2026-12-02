package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.TripPlace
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
    fun `a cruise adds Excursion to the pastilles of a day`() {
        assertEquals(listOf(TripPlaceKind.Restaurant, TripPlaceKind.Spot), dayChipKinds(cruise = false))
        assertEquals(listOf(TripPlaceKind.Restaurant, TripPlaceKind.Spot, TripPlaceKind.Excursion), dayChipKinds(cruise = true))
        assertEquals("🧭", chipEmoji(TripPlaceKind.Excursion))
    }

    @Test
    fun `an excursion says its length and its price after its kind`() {
        val excursion = TripPlace("e1", "s1", TripPlaceKind.Excursion, "Le fjord", null, null, null, null, null, cost = 79.0, durationMinutes = 180, byShip = true)
        assertEquals("Excursion · 3 h · 79 €", placeLineDetail(excursion, "Excursion", "€"))
        assertEquals("Excursion", placeLineDetail(excursion.copy(cost = null, durationMinutes = null), "Excursion", "€"))
        // A spot keeps its kind alone, even with a cost.
        assertEquals("Spot", placeLineDetail(excursion.copy(kind = TripPlaceKind.Spot), "Spot", "€"))
    }

    @Test
    fun `the date on the thread is short and in small letters`() {
        assertEquals("lun. 12", railDate(LocalDate.of(2027, 4, 12)))
        assertEquals("sam. 1er", railDate(LocalDate.of(2027, 5, 1)))
    }
}
