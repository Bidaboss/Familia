package fr.familia.app.feature.trips.step

import fr.familia.app.feature.trips.TripDetailDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StepLinkTest {
    @Test
    fun `a rappel du depart opens the trip with its transport read over it`() {
        assertEquals(TripDetailDestination("t1", readStep = "s1"), stepLinkOf(stepLink("t1", "s1")))
    }

    @Test
    fun `a plain trip, a trace or a guest trip is no step`() {
        listOf("t1", "t1#", "#s1", "t1@2027-04-13", "f2/t1").forEach { assertNull(stepLinkOf(it)) }
    }
}
