package fr.familia.app.feature.trips.guest

import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Voyage partagé (DEV-9 suite): the guest's photos come from the server, asked together, kept. */
class GuestTripPhotoStorageTest {

    @Test
    fun `the photos of a screen are asked in one call, and kept`() = runTest {
        val calls = mutableListOf<List<String>>()
        val storage = GuestTripPhotoStorage(ask = { paths -> calls += paths; paths.associateWith { "https://link/$it" } }, scope = backgroundScope)
        val paths = listOf("trips/t1/m1/1-thumb.jpg", "trips/t1/m1/2-thumb.jpg", "trips/t1/m2/1-thumb.jpg")
        val links = paths.map { async { storage.downloadUrl(it) } }.awaitAll()
        assertEquals(paths.map { "https://link/$it" }, links)
        assertEquals(listOf(paths), calls)
        assertEquals("https://link/trips/t1/m1/1-thumb.jpg", storage.downloadUrl("trips/t1/m1/1-thumb.jpg"))
        assertEquals("https://link/trips/t1/m1/2-thumb.jpg", storage.knownUrl("trips/t1/m1/2-thumb.jpg"))
        assertEquals(1, calls.size)
    }

    @Test
    fun `a file the server does not give is missing, never another one`() = runTest {
        val storage = GuestTripPhotoStorage(ask = { emptyMap() }, scope = backgroundScope)
        try {
            storage.downloadUrl("trips/t1/stories/m1/v1.mp4")
            fail("a story is never given to a guest")
        } catch (e: FileNotFoundException) {
            assertNull(storage.knownUrl("trips/t1/stories/m1/v1.mp4"))
        }
    }

    @Test
    fun `offline, the photo is missing now and asked again later`() = runTest {
        var offline = true
        val storage = GuestTripPhotoStorage(
            ask = { paths -> if (offline) throw IOException("offline") else paths.associateWith { "https://link/$it" } },
            scope = backgroundScope,
        )
        try {
            storage.downloadUrl("trips/t1/m1/1.jpg")
            fail("offline")
        } catch (e: IOException) {
            assertTrue(e.message == "offline")
        }
        offline = false
        assertEquals("https://link/trips/t1/m1/1.jpg", storage.downloadUrl("trips/t1/m1/1.jpg"))
    }

    @Test
    fun `more than the function allows goes in several calls`() = runTest {
        val sizes = mutableListOf<Int>()
        val storage = GuestTripPhotoStorage(ask = { paths -> sizes += paths.size; paths.associateWith { "u" } }, scope = backgroundScope)
        (1..(GuestTripPhotoStorage.MAX_PATHS + 5)).map { async { storage.downloadUrl("trips/t1/m$it/1.jpg") } }.awaitAll()
        assertEquals(listOf(GuestTripPhotoStorage.MAX_PATHS, 5), sizes)
    }
}
