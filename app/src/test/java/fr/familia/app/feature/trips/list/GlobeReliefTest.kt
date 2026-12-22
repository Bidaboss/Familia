package fr.familia.app.feature.trips.list

import fr.familia.app.feature.trips.map.GlobeLook
import fr.familia.app.feature.trips.map.ESRI_SOURCE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Retours du 25/11 matin: zoom to look around the world; only image tiles count as imagery. */
class GlobeReliefTest {
    @Test
    fun `zoomed in to look around, the globe holds still`() {
        assertTrue(globeTurnsAt(zoom = 1.1, globeZoom = 1.1))
        assertTrue(globeTurnsAt(zoom = 2.0, globeZoom = 1.1))
        assertFalse(globeTurnsAt(zoom = 2.2, globeZoom = 1.1))
        assertFalse(globeTurnsAt(zoom = 9.0, globeZoom = 1.1))
    }

    @Test
    fun `the fingers zoom from a small globe down to a valley`() {
        assertTrue(GLOBE_MIN_ZOOM < GlobeLook.Standard.listZoom)
        assertTrue(GLOBE_MAX_ZOOM >= 12.0)
    }

    @Test
    fun `on arrival the globe is zoomed out as far as the fingers can`() {
        assertEquals(GLOBE_MIN_ZOOM, GLOBE_ARRIVAL_ZOOM, 0.0)
        assertEquals(GLOBE_ARRIVAL_ZOOM, globeFrame(400.0, 860.0, 860.0 * 0.22, GLOBE_ARRIVAL_ZOOM), 1e-9)
        // Zoomed out, it still turns by itself.
        assertTrue(globeTurnsAt(zoom = GLOBE_ARRIVAL_ZOOM, globeZoom = GLOBE_ARRIVAL_ZOOM))
    }

    @Test
    fun `only image tiles count as imagery, not the elevation nor the vector map`() {
        val images = imagerySources(
            listOf("mapbox://mapbox.satellite" to "raster", "composite" to "vector", "globe-dem" to "raster-dem", "trips" to "geojson"),
        )
        assertEquals(setOf("mapbox://mapbox.satellite"), images)
        assertFalse("globe-dem" in images)
    }

    // TileError du 22/12: the Mapbox imagery hidden under Esri never comes, or came before it; it says nothing.
    @Test
    fun `with Esri in place, only its images count`() {
        val images = imagerySources(listOf("mapbox://mapbox.satellite" to "raster", "composite" to "vector", ESRI_SOURCE to "raster"))
        assertEquals(setOf(ESRI_SOURCE), images)
    }
}
