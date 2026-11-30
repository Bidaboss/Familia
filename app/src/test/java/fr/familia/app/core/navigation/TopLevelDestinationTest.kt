package fr.familia.app.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelDestinationTest {

    @Test
    fun `tabs are listed accueil, planning, gifts, entraide, voyages and family in that order`() {
        assertEquals(
            listOf(TopLevelDestination.Home, TopLevelDestination.Planning, TopLevelDestination.Gifts, TopLevelDestination.HelpRequests, TopLevelDestination.Trips, TopLevelDestination.Members),
            TopLevelDestination.entries.toList(),
        )
    }

    @Test
    fun `app opens on the accueil`() {
        assertEquals(TopLevelDestination.Home, TopLevelDestination.START)
    }

    @Test
    fun `each tab has its own route`() {
        val routes = TopLevelDestination.entries.map { it.route }
        assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun `the bar holds 4 tabs around Tout Familia, Voyages in place of Entraide, the planning being a page`() {
        val bar = listOf(TopLevelDestination.Home, TopLevelDestination.Gifts, TopLevelDestination.Trips, TopLevelDestination.Members)
        assertEquals(bar, TopLevelDestination.TABS)
    }

    @Test
    fun `Planning and Entraide are pages of the Accueil, out of the bar`() {
        assertTrue(TopLevelDestination.isPage(TopLevelDestination.HelpRequests))
        assertTrue(TopLevelDestination.isPage(TopLevelDestination.Planning))
        assertFalse(TopLevelDestination.isPage(TopLevelDestination.Trips))
        assertFalse(TopLevelDestination.isPage(TopLevelDestination.Home))
    }
}
