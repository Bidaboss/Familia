package fr.familia.app.feature.trips.edit

import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** « Type de voyage » (demande de l'admin du 29/11): classic, cruise or road trip. */
class TripKindTest {
    @Test
    fun `the kind is read from its key, and an unknown or missing one is classic`() {
        assertEquals(TripKind.Cruise, TripKind.of("croisiere"))
        assertEquals(TripKind.RoadTrip, TripKind.of("roadtrip"))
        assertEquals(TripKind.Classic, TripKind.of(null))
        assertEquals(TripKind.Classic, TripKind.of("fusée"))
    }

    @Test
    fun `the form keeps the kind of the trip it edits, and a new trip is classic`() {
        val trip = Trip("t1", "Méditerranée", LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 9), listOf("a"), listOf("a"), "a", "A", kind = TripKind.Cruise)
        assertEquals(TripKind.Cruise, TripForm.from(trip).kind)
        assertEquals(TripKind.Classic, TripForm().kind)
    }

    @Test
    fun `each kind has its own name in the form`() {
        assertEquals(TripKind.entries.size, TripKind.entries.map(::tripKindLabel).toSet().size)
        assertEquals(TripKind.entries.size, TripKind.entries.map(::tripKindEmoji).toSet().size)
    }
}
