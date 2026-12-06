package fr.familia.app.feature.trips.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapSaturationTest {
    @Test fun aTileRefusedForItsRateIsSeen() {
        assertTrue(isRateLimited("Failed to load tile: HTTP status code 429"))
        assertFalse(isRateLimited("Failed to load tile: HTTP status code 404"))
        assertFalse(isRateLimited("Failed to load tile: 14290 bytes"))
    }

    @Test fun onlyTheSatelliteImageryCountsForTheFallback() {
        assertTrue(isSatelliteSource("mapbox-satellite"))
        assertFalse(isSatelliteSource("composite"))
        assertFalse(isSatelliteSource(null))
    }

    @Test fun threeDStaysGentleEnoughForTheImagery() {
        assertTrue(TILT_3D in 30.0..50.0)
        assertTrue(SATURATED_TILES in 2..20)
    }

    @Test
    fun `Mapbox refusals before Esri takes over do not count once it is there`() {
        assertTrue(countsTowardSaturation("mapbox-satellite", limited = true, esriShown = false))
        assertFalse(countsTowardSaturation("mapbox-satellite", limited = true, esriShown = true))
        assertTrue(countsTowardSaturation("esri-imagery", limited = true, esriShown = true))
        assertFalse(countsTowardSaturation("esri-imagery", limited = false, esriShown = true))
        assertFalse(countsTowardSaturation("composite", limited = true, esriShown = false))
    }
}
