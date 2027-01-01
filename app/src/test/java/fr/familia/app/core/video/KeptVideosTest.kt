package fr.familia.app.core.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeptVideosTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val kept by lazy { KeptVideos(temp.root) }

    private fun upload(name: String = "v1") = VideoUpload(
        localVideo = temp.newFile("$name.mp4").path,
        localThumbnail = temp.newFile("$name-thumb.jpg").path,
        videoPath = "gazettePosts/m1/p1/$name.mp4",
        thumbnailPath = "gazettePosts/m1/p1/$name-thumb.jpg",
        documentPath = "gazettePosts/p1",
    )

    @Test
    fun `a video to send is found again until it has arrived`() {
        val video = upload()
        kept.keep(video)
        assertEquals(video, kept.find(video.videoPath))
        assertNull(kept.find("gazettePosts/m1/p1/other.mp4"))

        kept.forget(video.videoPath)
        assertNull(kept.find(video.videoPath))
    }

    @Test
    fun `without its file, a video cannot be sent again`() {
        val video = upload()
        kept.keep(video)
        File(video.localVideo).delete()
        assertNull(kept.find(video.videoPath))
    }

    @Test
    fun `after a month, what nobody sent leaves the phone`() {
        val day = 24L * 60 * 60 * 1000
        val video = upload()
        kept.keep(video)
        val now = File(video.localVideo).lastModified()
        kept.sweep(now + 29 * day)
        assertEquals(video, kept.find(video.videoPath))
        kept.sweep(now + 32 * day)
        assertEquals(0, temp.root.listFiles().orEmpty().size)
    }

    @Test
    fun `a video given up is never said on its way`() {
        assertEquals(VideoAbsence.Failed, videoAbsence(VideoUploadState.Failed, kept = true))
        assertEquals(VideoAbsence.Lost, videoAbsence(VideoUploadState.Failed, kept = false))
        // WorkManager forgot the work, the phone still has the file.
        assertEquals(VideoAbsence.Failed, videoAbsence(null, kept = true))
        assertEquals(VideoAbsence.Elsewhere, videoAbsence(null, kept = false))
        assertEquals(VideoAbsence.Waiting, videoAbsence(VideoUploadState.Waiting, kept = false))
        assertEquals(VideoAbsence.Sending, videoAbsence(VideoUploadState.Sending(0.5f), kept = true))
    }

    @Test
    fun `one refusal is not enough to give up`() {
        assertFalse(stopsAfter(0, refused = true))
        assertTrue(stopsAfter(3, refused = true))
        assertFalse(stopsAfter(3, refused = false))
        assertTrue(stopsAfter(20, refused = false))
    }

    @Test
    fun `the report says why, without the words of the error`() {
        val report = videoNotSentReport(IOException("/data/secret/name.mp4"), attempts = 21, bytes = 2_048)
        assertEquals(
            "fr.familia.app.core.video.VideoNotSent\n\tErreur : java.io.IOException\n\tEssais : 21\n\tTaille : 2 Ko",
            report.trace,
        )
        assertEquals("video", report.screen)
    }
}
