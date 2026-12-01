package fr.familia.app.feature.trips.safety

import fr.familia.app.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TripSafetyTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `France and unknown countries show no number`() {
        assertTrue(EmergencyNumbers.of("FR").isEmpty())
        assertTrue(EmergencyNumbers.of("fr").isEmpty())
        assertTrue(EmergencyNumbers.of(null).isEmpty())
        assertTrue(EmergencyNumbers.of("ZZ").isEmpty())
    }

    @Test
    fun `the countries of the table have their numbers, 112 first in Europe`() {
        assertEquals("112", EmergencyNumbers.of("ES").first().number)
        assertEquals("112", EmergencyNumbers.of("IT").first().number)
        assertEquals(listOf("911"), EmergencyNumbers.of("US").map { it.number })
        assertEquals("999", EmergencyNumbers.of("GB").first().number)
        assertTrue(EmergencyNumbers.of("DE").any { it.kind == EmergencyKind.Police && it.number == "110" })
    }

    @Test
    fun `abroad keeps the countries with numbers, in order, each once`() {
        assertEquals(listOf("ES", "IT"), EmergencyNumbers.abroad(listOf("es", "FR", "ZZ", "IT", "ES")))
    }

    @Test
    fun `the page of a step abroad shows the numbers of its country, nothing in France`() {
        assertEquals("ES", stepSafetyCountry("es"))
        assertEquals("JP", stepSafetyCountry("JP"))
        assertNull(stepSafetyCountry("FR"))
        assertNull(stepSafetyCountry(null))
        // A country without known numbers shows nothing rather than a number that may be wrong.
        assertNull(stepSafetyCountry("KH"))
    }
}
