package fr.familia.app.core.album

import org.junit.Assert.assertEquals
import org.junit.Test

/** Bug 20/12 « les vidéos n'apparaissent pas dans les albums »: a video of the gazette is known by its .mp4. */
class IndexedPhotoTest {

    private fun line(path: String, videoMs: Long? = null) =
        IndexedPhoto("k", "moments:2026-12", path, path.substringBeforeLast('.') + "-thumb.jpg", "a", "Camille", null, "post:p1", PhotoSource.Post, videoMs = videoMs)

    @Test
    fun aVideoOfTheGazetteIsAVideoWithoutLength() {
        assertEquals(true, line("gazettePosts/a/p1/v1.mp4").isVideo)
        assertEquals(null, line("gazettePosts/a/p1/v1.mp4").videoMs)
    }

    @Test
    fun aVideoOfAnAlbumKeepsItsLengthAndAPhotoIsNoVideo() {
        assertEquals(true, line("events/e1/a/31.mp4", 42_000).isVideo)
        assertEquals(false, line("gazettePosts/a/p1/a1.jpg").isVideo)
    }
}
