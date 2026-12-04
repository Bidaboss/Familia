package fr.familia.app.core.album

import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PhotoStorage
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooLongException
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.trips.FakeTrips
import fr.familia.app.feature.trips.photos.tripAlbumRights
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/** Two videos per member in an album of an event or a trip (récit 120), places 31 and 32. */
@OptIn(ExperimentalCoroutinesApi::class)
class AlbumVideosViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** Photos and videos in one list, as in Firestore; each flow gives its own part. */
    private class FakeAlbum(initial: List<AlbumPhoto> = emptyList()) : AlbumPhotoRepository {
        val all = MutableStateFlow(initial)
        val videosAdded = mutableListOf<Triple<Int, String, Long>>()
        val deleted = mutableListOf<String>()
        override fun observePhotos(folder: String): Flow<List<AlbumPhoto>> = all.map { list -> list.filterNot { it.isVideo }.sortedWith(albumPhotoOrder) }
        override fun observeVideos(folder: String): Flow<List<AlbumPhoto>> = all.map { list -> list.filter { it.isVideo }.sortedWith(albumPhotoOrder) }
        override suspend fun addVideo(folder: String, slot: Int, me: Member, durationMs: Long) {
            videosAdded += Triple(slot, me.id, durationMs)
            all.value = all.value + AlbumPhoto(folder, me.id, me.firstName, slot, createdAt = null, videoMs = durationMs)
        }
        override suspend fun addPhoto(folder: String, slot: Int, me: Member) {
            all.value = all.value + AlbumPhoto(folder, me.id, me.firstName, slot, createdAt = null)
        }
        override suspend fun deletePhoto(photo: AlbumPhoto) {
            deleted += photo.id
            all.value = all.value.filterNot { it.id == photo.id }
        }
    }

    /** Reduces nothing: each source is 30 s long, except those in [tooLong]. */
    private class FakeVideos(private val tooLong: Set<String> = emptySet()) : VideoPublisher {
        val sent = mutableListOf<List<String>>()
        override suspend fun prepare(source: String, onProgress: (Float) -> Unit): PreparedVideo {
            if (source in tooLong) throw VideoTooLongException(120_000)
            onProgress(1f)
            return PreparedVideo("/files/$source.mp4", "/files/$source-thumb.jpg", 30_000)
        }
        override fun send(prepared: PreparedVideo, videoPath: String, thumbnailPath: String, documentPath: String) {
            sent += listOf(prepared.video, videoPath, thumbnailPath, documentPath)
        }
        override var wifiOnly: Boolean = false
    }

    private class NoUploader : PhotoUploader {
        override suspend fun takenAt(source: String): Instant? = null
        override suspend fun upload(source: String, photoPath: String, thumbnailPath: String) = Unit
    }

    private class FakeStorage : PhotoStorage {
        val deleted = mutableListOf<String>()
        override suspend fun upload(path: String, jpeg: ByteArray) = Unit
        override suspend fun downloadUrl(path: String): String = "https://example.com/$path"
        override suspend fun delete(path: String) {
            deleted += path
        }
    }

    private fun video(author: String, slot: Int) =
        AlbumPhoto("trips/t1", author, author, slot, Instant.ofEpochSecond(slot.toLong()), videoMs = 12_000)

    private fun album(me: String, photos: FakeAlbum, videos: VideoPublisher? = FakeVideos(), storage: PhotoStorage = FakeStorage()): AlbumPhotosViewModel {
        val rights = tripAlbumRights(FakeTrips(), FakeMembers(TestFamily.family), "t1", me)
        return AlbumPhotosViewModel(photos, rights, NoUploader(), storage, me, "trips/t1", videos = videos)
    }

    @Test
    fun `a participant adds a video, its record first, then its files in the background`() = runTest {
        val photos = FakeAlbum()
        val videos = FakeVideos()
        val vm = album("adult2", photos, videos)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(2, vm.uiState.value.videoPlacesLeft)

        vm.addVideos(listOf("content://v"))

        assertEquals(listOf(Triple(31, "adult2", 30_000L)), photos.videosAdded)
        assertEquals(
            listOf(listOf("/files/content://v.mp4", "trips/t1/adult2/31.mp4", "trips/t1/adult2/31-thumb.jpg", "trips/t1/photos/adult2_31")),
            videos.sent,
        )
        val state = vm.uiState.value
        assertTrue(state.photos.isEmpty())
        assertEquals(listOf("adult2_31"), state.videos.map { it.id })
        assertEquals(listOf("adult2_31"), state.items.map { it.id })
        assertEquals(1, state.videoPlacesLeft)
        assertNull(state.videoProgress)
        // The 30 places of photos stay whole.
        assertEquals(30, state.placesLeft)
    }

    @Test
    fun `two videos per person, the extra ones are said`() = runTest {
        val photos = FakeAlbum(listOf(video("adult2", 31)))
        val vm = album("adult2", photos)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.addVideos(listOf("content://a", "content://b"))

        assertEquals(listOf(32), photos.videosAdded.map { it.first })
        assertEquals(PhotoProblem.TooManyVideos, vm.uiState.value.problem)
        assertEquals(0, vm.uiState.value.videoPlacesLeft)
    }

    @Test
    fun `a video over 1 min 30 is said and never recorded`() = runTest {
        val photos = FakeAlbum()
        val videos = FakeVideos(tooLong = setOf("content://long"))
        val vm = album("adult2", photos, videos)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.addVideos(listOf("content://long"))

        assertTrue(photos.videosAdded.isEmpty())
        assertTrue(videos.sent.isEmpty())
        assertEquals(PhotoProblem.VideoTooLong, vm.uiState.value.problem)
        assertEquals(2, vm.uiState.value.videoPlacesLeft)
    }

    @Test
    fun `no video where the album takes none, and a follower adds none`() = runTest {
        val noVideos = album("adult2", FakeAlbum(), videos = null)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { noVideos.uiState.collect {} }
        assertFalse(noVideos.uiState.value.canAddVideos)
        assertEquals(0, noVideos.uiState.value.videoPlacesLeft)

        val photos = FakeAlbum(listOf(video("adult2", 31)))
        val follower = album("kid1", photos)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { follower.uiState.collect {} }
        follower.addVideos(listOf("content://v"))
        assertTrue(photos.videosAdded.isEmpty())
        // The follower still sees the video.
        assertEquals(listOf("adult2_31"), follower.uiState.value.videos.map { it.id })
    }

    @Test
    fun `its author removes a video, its MP4 and its thumbnail first`() = runTest {
        val photos = FakeAlbum(listOf(video("adult2", 31)))
        val storage = FakeStorage()
        val vm = album("adult2", photos, storage = storage)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.removePhoto(vm.uiState.value.videos.single())

        assertEquals(listOf("trips/t1/adult2/31.mp4", "trips/t1/adult2/31-thumb.jpg"), storage.deleted)
        assertEquals(listOf("adult2_31"), photos.deleted)
    }
}
