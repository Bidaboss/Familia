package fr.familia.app.feature.trips.list

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripsSheetLoadingTest {
    @Test
    fun theSheetDoesNotWaitForTheTrips() {
        // AUDIT-16: the globe planned, the trips still loading: the sheet keeps its height (no state in the rule).
        assertTrue(tripsGlobeOn(token = "pk.x", allowed = true, failed = false, saving = false))
        // No globe: the list on the whole screen, as before.
        assertFalse(tripsGlobeOn(token = "", allowed = true, failed = false, saving = false))
        assertFalse(tripsGlobeOn(token = "pk.x", allowed = true, failed = true, saving = false))
        assertFalse(tripsGlobeOn(token = "pk.x", allowed = true, failed = false, saving = true))
        assertFalse(tripsGlobeOn(token = "pk.x", allowed = false, failed = false, saving = false))
    }
}
