package fr.familia.app.core.video

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoLimitsTest {

    @Test
    fun `a portrait video filmed upright is seen upright`() {
        assertEquals(1080 to 1920, displayedSize(1920, 1080, 90))
        assertEquals(1080 to 1920, displayedSize(1920, 1080, 270))
        assertEquals(1920 to 1080, displayedSize(1920, 1080, 0))
        assertEquals(1920 to 1080, displayedSize(1920, 1080, 180))
    }

    @Test
    fun `the short side comes down to 720, the shape kept, both sides even`() {
        assertEquals(1280 to 720, reducedSize(1920, 1080))
        assertEquals(720 to 1280, reducedSize(1080, 1920))
        assertEquals(1280 to 720, reducedSize(3840, 2160))
        // A square video of 1000 px, and an odd shape: always even.
        assertEquals(720 to 720, reducedSize(1000, 1000))
        assertEquals(0, reducedSize(1333, 999)!!.first % 2)
    }

    @Test
    fun `a video already small is never made bigger`() {
        assertNull(reducedSize(1280, 720))
        assertNull(reducedSize(640, 480))
        assertNull(reducedSize(0, 0))
    }

    @Test
    fun `a thumbnail is 480 on its long side at most`() {
        assertEquals(480 to 270, thumbnailSize(1280, 720))
        assertEquals(270 to 480, thumbnailSize(720, 1280))
        assertEquals(320 to 240, thumbnailSize(320, 240))
    }

    @Test
    fun `the best quality that fits in 64 Ko is kept`() {
        val asked = mutableListOf<Int>()
        val jpeg = firstJpegUnder(maxBytes = 1000, qualities = listOf(80, 60, 40)) { quality ->
            asked += quality
            ByteArray(if (quality > 60) 1500 else 900) { quality.toByte() }
        }
        assertEquals(listOf(80, 60), asked)
        assertArrayEquals(ByteArray(900) { 60.toByte() }, jpeg)
        assertNull(firstJpegUnder(maxBytes = 10, qualities = listOf(50)) { ByteArray(20) })
        assertNull(firstJpegUnder(maxBytes = 10, qualities = listOf(50)) { ByteArray(0) })
    }

    @Test
    fun `how long a video is, in words`() {
        assertEquals("45 s", videoDurationLabel(45_000))
        assertEquals("1 min 30", videoDurationLabel(90_000))
        assertEquals("1 min", videoDurationLabel(60_200))
        assertEquals("1 min 05", videoDurationLabel(64_700))
    }

    @Test
    fun `the limits of the rules`() {
        assertEquals(90_000L, VideoLimits.MAX_DURATION_MS)
        assertEquals(20L * 1024 * 1024, VideoLimits.MAX_BYTES)
        assertEquals(64 * 1024, VideoLimits.THUMBNAIL_MAX_BYTES)
    }

    @Test
    fun `a video goes in the folder of the family that sends it (audit F3)`() {
        org.junit.Assert.assertEquals(null, familyFolder(null))
        org.junit.Assert.assertEquals("", familyFolder(fr.familia.app.core.family.FamilyRoot.ROOT_FAMILY))
        org.junit.Assert.assertEquals("families/f2/", familyFolder("f2"))
    }

    @Test
    fun `a video the phone cannot reduce goes as it is only when it is a small MP4`() {
        assertEquals(true, canSendAsIs("video/mp4", 8L * 1024 * 1024))
        assertEquals(true, canSendAsIs("VIDEO/MP4", VideoLimits.MAX_BYTES))
        assertEquals(false, canSendAsIs("video/mp4", VideoLimits.MAX_BYTES + 1))
        assertEquals(false, canSendAsIs("video/mp4", -1L))
        assertEquals(false, canSendAsIs("video/quicktime", 1_000L))
        assertEquals(false, canSendAsIs(null, 1_000L))
    }
}
