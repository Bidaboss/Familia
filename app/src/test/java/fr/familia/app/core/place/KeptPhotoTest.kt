package fr.familia.app.core.place

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The photos of the steps kept on the phone between launches (retour du 03/12). */
class KeptPhotoTest {
    private val photo = PlacePhoto("https://upload.wikimedia.org/a/ab/Port-Joie.jpg", "Photo : Sam, CC BY-SA 4.0, Wikimedia Commons")
    private val day = 24L * 3_600_000

    @Test
    fun `a photo and a none read back as they were written`() {
        assertEquals(KeptPhoto(photo, 1_000L), KeptPhoto.decode(KeptPhoto(photo, 1_000L).encode()))
        assertEquals(KeptPhoto(null, 2_000L), KeptPhoto.decode(KeptPhoto(null, 2_000L).encode()))
    }

    @Test
    fun `something unreadable or from elsewhere is not kept`() {
        assertNull(KeptPhoto.decode(""))
        assertNull(KeptPhoto.decode("abc"))
        assertNull(KeptPhoto.decode("1000\nhttps://example.org/x.jpg\ncredit"))
    }

    @Test
    fun `a photo stays 60 days, a none only 3`() {
        assertTrue(KeptPhoto(photo, 0).isFresh(59 * day))
        assertFalse(KeptPhoto(photo, 0).isFresh(61 * day))
        assertTrue(KeptPhoto(null, 0).isFresh(2 * day))
        assertFalse(KeptPhoto(null, 0).isFresh(4 * day))
        // A clock set back: asked again.
        assertFalse(KeptPhoto(photo, 10 * day).isFresh(0))
    }
}
