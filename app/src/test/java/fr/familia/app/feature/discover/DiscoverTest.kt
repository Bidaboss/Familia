package fr.familia.app.feature.discover

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DiscoverTest {

    private fun day(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test
    fun `nothing before Monday 30 November, then the sondages all that week`() {
        assertNull(Discover.moduleOfTheWeek(day(11, 29)))
        assertEquals(DiscoverModule.Polls, Discover.moduleOfTheWeek(day(11, 30)))
        assertEquals(DiscoverModule.Polls, Discover.moduleOfTheWeek(day(12, 6)))
        assertEquals(DiscoverModule.Recipes, Discover.moduleOfTheWeek(day(12, 7)))
    }

    @Test
    fun `Entraide and the question of the week are gone (récit 129 bis, 30 novembre)`() {
        assertTrue(DiscoverModule.entries.none { it.key == "helpRequests" || it.key == "weeklyQuestion" })
        assertEquals(emptySet<DiscoverModule>(), Discover.IN_TUTORIAL)
        assertEquals(DiscoverModule.Genealogy, Discover.moduleOfTheWeek(day(12, 28)))
        assertNull(Discover.moduleOfTheWeek(day(1, 4, 2027)))
    }

    @Test
    fun `a module of the tutorial is left out and the next one moves up`() {
        val tutorial = setOf(DiscoverModule.Polls)
        assertEquals(DiscoverModule.Recipes, Discover.moduleOfTheWeek(day(11, 30), inTutorial = tutorial))
        assertEquals(DiscoverModule.Trips, Discover.moduleOfTheWeek(day(12, 7), inTutorial = tutorial))
    }

    @Test
    fun `opened or put off, the card stays away`() {
        assertNull(Discover.moduleOfTheWeek(day(11, 30), dismissed = setOf("polls")))
        assertEquals(
            DiscoverModule.Recipes,
            Discover.moduleOfTheWeek(day(11, 30), dismissed = setOf("polls"), order = listOf(DiscoverModule.Recipes)),
        )
    }

    @Test
    fun `the order of the admin comes first, unknown keys are skipped, the rest follows`() {
        val order = Discover.order(listOf("recipes", "nope", "polls", "recipes"))
        assertEquals(listOf(DiscoverModule.Recipes, DiscoverModule.Polls), order.take(2))
        assertEquals(DiscoverModule.entries.toSet(), order.toSet())
        assertEquals(DiscoverModule.entries.size, order.size)
        assertEquals(DiscoverModule.entries.toList(), Discover.order(emptyList()))
        assertEquals(DiscoverModule.Recipes, Discover.moduleOfTheWeek(day(11, 30), order = order))
    }

    @Test
    fun `each module of the order gets its Monday, except those of the tutorial`() {
        // « helpRequests » and « weeklyQuestion », left in config/app from before, are skipped.
        val order = Discover.order(listOf("helpRequests", "weeklyQuestion", "polls", "recipes"))
        val mondays = Discover.mondays(order, inTutorial = setOf(DiscoverModule.Polls))
        assertNull(mondays[DiscoverModule.Polls])
        assertEquals(day(11, 30), mondays[DiscoverModule.Recipes])
        assertEquals(day(12, 7), mondays[order[2]])
    }

    @Test
    fun `a child reads its own words for the trips, the same elsewhere`() {
        val trips = DiscoverHome(DiscoverModule.Trips, onTry = {}, onLater = null, forChild = true)
        assertEquals(fr.familia.app.R.string.discover_trips_title_child, trips.titleRes)
        assertEquals(fr.familia.app.R.string.discover_trips_body_child, trips.bodyRes)
        assertEquals(DiscoverModule.Recipes.bodyRes, DiscoverHome(DiscoverModule.Recipes, {}, null, forChild = true).bodyRes)
        assertEquals(DiscoverModule.Trips.bodyRes, DiscoverHome(DiscoverModule.Trips, {}, null).bodyRes)
    }
}
