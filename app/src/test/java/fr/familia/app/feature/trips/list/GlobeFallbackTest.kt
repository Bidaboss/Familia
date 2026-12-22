package fr.familia.app.feature.trips.list

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.mapbox.maps.Style
import fr.familia.app.core.place.PlacePhoto
import fr.familia.app.core.place.photoRefusalLine
import fr.familia.app.core.place.refusal
import fr.familia.app.feature.trips.coverErrorLine
import fr.familia.app.feature.trips.map.ESRI_SOURCE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Retour du 24/11 soir: a black globe and no photo, silently. */
class GlobeFallbackTest {
    @Test
    fun `a satellite globe whose imagery never came takes the drawn Earth, once`() {
        assertTrue(globeFallsBack(imageryCame = false, styleReady = true, fellBack = false))
        assertFalse(globeFallsBack(imageryCame = true, styleReady = true, fellBack = false))
        assertFalse(globeFallsBack(imageryCame = false, styleReady = false, fellBack = false))
        assertFalse(globeFallsBack(imageryCame = false, styleReady = true, fellBack = true))
    }

    @Test
    fun `missing images say where they were asked, and nothing when the network is missing`() {
        assertEquals("globe : imagerie Esri absente 8 s, Terre dessinée", missingImageryLine(setOf(ESRI_SOURCE), online = true, networkLost = false))
        assertEquals("globe : imagerie Mapbox absente 8 s, Terre dessinée", missingImageryLine(setOf("mapbox://mapbox.satellite"), online = true, networkLost = false))
        assertNull(missingImageryLine(setOf(ESRI_SOURCE), online = false, networkLost = false))
        assertNull(missingImageryLine(setOf(ESRI_SOURCE), online = true, networkLost = true))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the time away from the screen does not count`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val owner = object : LifecycleOwner {
                val registry = LifecycleRegistry.createUnsafe(this)
                override val lifecycle: Lifecycle get() = registry
            }
            owner.registry.currentState = Lifecycle.State.STARTED
            var checks = 0
            val wait = launch { owner.registry.onceSeenFor(8_000L) { checks++ } }
            advanceTimeBy(3_000L)
            owner.registry.currentState = Lifecycle.State.CREATED
            advanceTimeBy(60_000L)
            assertEquals(0, checks)
            owner.registry.currentState = Lifecycle.State.STARTED
            advanceTimeBy(7_000L)
            assertEquals(0, checks)
            advanceTimeBy(1_500L)
            assertEquals(1, checks)
            wait.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `only the styles of imagery wait for it`() {
        assertTrue(globeNeedsImagery(Style.SATELLITE))
        assertTrue(globeNeedsImagery(Style.SATELLITE_STREETS))
        assertFalse(globeNeedsImagery(Style.STANDARD))
    }

    @Test
    fun `a refused photo says the code and the site, never the place`() {
        assertEquals("refusé 403 fr.wikipedia.org", photoRefusalLine(403, "fr.wikipedia.org"))
        assertEquals("délai dépassé", refusal(null))
        assertEquals("IOException", refusal(Result.failure(IOException("réseau"))))
        assertNull(refusal(Result.success<PlacePhoto?>(null)))
    }

    @Test
    fun `the error of an image is short and without its address`() {
        val line = coverErrorLine(IllegalStateException("HTTP 403 https://upload.wikimedia.org/x.jpg"))
        assertEquals("IllegalStateException: HTTP 403", line)
    }
}
