package fr.familia.app.core.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The thumbnail shown at once under a big photo of the viewer (audit design, 03/12). */
class ThumbnailOfTest {

    @Test
    fun `a photo has its thumbnail next to it`() {
        assertEquals("events/e1/m1/3-thumb.jpg", thumbnailOf("events/e1/m1/3.jpg"))
        assertEquals("gazettePosts/m1/p1/abc-thumb.jpg", thumbnailOf("gazettePosts/m1/p1/abc.jpg"))
    }

    @Test
    fun `a thumbnail or another file has none`() {
        assertNull(thumbnailOf("events/e1/m1/3-thumb.jpg"))
        assertNull(thumbnailOf("trips/t1/stories/m1/v1.mp4"))
    }
}
