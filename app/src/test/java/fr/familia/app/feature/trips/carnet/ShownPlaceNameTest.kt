package fr.familia.app.feature.trips.carnet

import org.junit.Assert.assertEquals
import org.junit.Test

/** « carnet-presentation-voyage » (29/11): a place shows without the postal code the geocoder gave. */
class ShownPlaceNameTest {
    @Test
    fun `the postal code goes, before or after the name, the name stays`() {
        assertEquals("Samoure", shownPlaceName("Samoure 281 00"))
        assertEquals("Camilles", shownPlaceName("69001 Camilles"))
        assertEquals("Noé", shownPlaceName("Noé"))
        assertEquals("Clairval 2e", shownPlaceName("Clairval 2e"))
        assertEquals("1789", shownPlaceName("1789"))
    }
}
