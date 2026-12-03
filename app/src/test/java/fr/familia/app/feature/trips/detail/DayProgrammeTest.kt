package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.model.TripWord
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private val stay = TripStep("s1", StepType.Lodging, "Port-Joie", LocalDate.of(2027, 9, 2), null, LocalDate.of(2027, 9, 4), null, null)
    private val word = TripWord("s1", "Très beau port.", emptyList(), "m1", "Gaspard")

    @Test
    fun `who goes writes a word once the step has started, not before`() {
        val goes = TimelineActions(onOpenWord = {}, onAddPlace = { _, _, _ -> }, today = LocalDate.of(2027, 9, 2))
        assertEquals(WordAccess.Write, wordAccess(stay, goes))
        assertNull(wordAccess(stay, TimelineActions(onOpenWord = {}, onAddPlace = { _, _, _ -> }, today = LocalDate.of(2027, 9, 1))))
    }

    @Test
    fun `a word written is read by all, a follower never writes`() {
        val follows = TimelineActions(onOpenWord = {}, today = LocalDate.of(2027, 9, 3))
        assertNull(wordAccess(stay, follows))
        assertEquals(WordAccess.Read("Gaspard"), wordAccess(stay, TimelineActions(onOpenWord = {}, words = mapOf("s1" to word))))
        assertEquals(WordAccess.Read("Gaspard"), wordAccess(stay, TimelineActions(onOpenWord = {}, onAddPlace = { _, _, _ -> }, words = mapOf("s1" to word), today = LocalDate.of(2027, 9, 1))))
        // No page of the word: no line.
        assertNull(wordAccess(stay, TimelineActions(words = mapOf("s1" to word))))
    }
}
