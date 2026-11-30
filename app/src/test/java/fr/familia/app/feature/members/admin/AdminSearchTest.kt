package fr.familia.app.feature.members.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** « Chercher un réglage » (spec Administration v2 § 3). */
class AdminSearchTest {

    @Test
    fun `accents and capitals do not matter`() {
        assertEquals("defi du mois", searchKey("  Défi du MOIS "))
        assertTrue(matchesAdminQuery("defi", "Défi du mois", "Défis", emptyList()))
        assertTrue(matchesAdminQuery("DÉFI", "Défi du mois", "Défis", emptyList()))
    }

    @Test
    fun `a theme word finds a line that does not carry it in its name`() {
        assertTrue(matchesAdminQuery("budget", "Consommation Firebase", "Suivi et coûts", listOf("cout", "budget")))
        assertTrue(matchesAdminQuery("cout", "Budget Firebase", "Suivi et coûts", emptyList()))
    }

    @Test
    fun `every word must be found`() {
        assertTrue(matchesAdminQuery("budget firebase", "Budget Firebase", "Suivi et coûts", emptyList()))
        assertFalse(matchesAdminQuery("budget foyer", "Budget Firebase", "Suivi et coûts", emptyList()))
    }

    @Test
    fun `an empty search finds nothing`() {
        assertFalse(matchesAdminQuery("   ", "Foyers", "Famille", emptyList()))
    }
}
