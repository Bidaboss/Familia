package fr.familia.app.feature.trips.detail

import fr.familia.app.core.album.AlbumPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Récit 140: the photo chosen for a step, sent from the phone or taken in the album of the trip. */
class StepCoverTest {

    @Test
    fun `a photo of the phone goes to the folder of its sender under the step`() {
        assertEquals("trips/t1/stepcover/s1/m1/abc", StepCover.uploadBase("t1", "s1", "m1", "abc"))
    }

    @Test
    fun `a photo of the album is named as it is in the album`() {
        val photo = AlbumPhoto(folder = "trips/t1", authorId = "m2", authorName = "Lou", slot = 7, createdAt = null)
        assertEquals("trips/t1/m2/7", StepCover.albumBase(photo))
    }

    @Test
    fun `only a file sent for this step is removed when the photo changes, never a photo of the album`() {
        assertTrue(StepCover.isUpload("trips/t1/stepcover/s1/m1/abc", "t1", "s1"))
        assertFalse(StepCover.isUpload("trips/t1/m2/7", "t1", "s1"))
        assertFalse(StepCover.isUpload("trips/t1/stepcover/s2/m1/abc", "t1", "s1"))
        assertFalse(StepCover.isUpload(null, "t1", "s1"))
    }
}
