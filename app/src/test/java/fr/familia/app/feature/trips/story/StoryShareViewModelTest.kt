package fr.familia.app.feature.trips.story

import fr.familia.app.core.data.StoryShare
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStories
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.data.TripStoryRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooLongException
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** « Ma story » (récit 142, écrans B et E): what is shared, and what goes to the videos. Fictional people. */
class StoryShareViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val lou = Member("lou", "Lou", null, null, "h1", MemberProfile.Adult, false, emptyList(), "uid-lou")
    private val day = LocalDate.of(2027, 7, 12)

    private class FakeStories(var answer: StoryShare = StoryShare.Created, var fails: Boolean = false, val gate: CompletableDeferred<Unit>? = null) : TripStoryRepository {
        val shared = mutableListOf<Triple<String, List<String>, List<StoryVideo>>>()
        override fun observe(tripId: String): Flow<List<TripStory>> = flowOf(emptyList())
        override suspend fun share(tripId: String, me: Member, day: LocalDate, caption: String, photoIds: List<String>, videos: List<StoryVideo>): StoryShare {
            gate?.await()
            if (fails) error("offline")
            shared += Triple(caption, photoIds, videos)
            return answer
        }
        override suspend fun remove(tripId: String, day: LocalDate, memberId: String, photoIds: Set<String>, videoIds: Set<String>) = Unit
        override suspend fun setCaption(tripId: String, day: LocalDate, caption: String) = Unit
        override suspend fun delete(tripId: String, day: LocalDate) = Unit
    }

    private class FakeVideos(var tooLong: Boolean = false, val gate: CompletableDeferred<Unit>? = null) : VideoPublisher {
        val sent = mutableListOf<Pair<String, String>>()
        override suspend fun prepare(source: String, onProgress: (Float) -> Unit): PreparedVideo {
            gate?.await()
            if (tooLong) throw VideoTooLongException(120_000)
            return PreparedVideo("$source.mp4", "$source-thumb.jpg", 18_200)
        }
        override fun send(prepared: PreparedVideo, videoPath: String, thumbnailPath: String, documentPath: String) {
            sent += videoPath to documentPath
        }
        override var wifiOnly: Boolean = false
    }

    @Test
    fun `the photos still ticked and the word go, then the videos are sent under the story`() {
        val stories = FakeStories()
        val videos = FakeVideos()
        val model = StoryShareViewModel(stories, videos, "t1", lou)
        model.toggle("lou_2")
        model.setCaption("Le lac")
        model.addVideo("content://v")
        model.share(day, listOf("lou_1", "lou_2", "lou_3"), null)
        val (caption, photos, shared) = stories.shared.single()
        assertEquals("Le lac", caption)
        assertEquals(listOf("lou_1", "lou_3"), photos)
        assertEquals(19, shared.single().seconds)
        val id = shared.single().id
        assertEquals(listOf(TripStories.videoPath("t1", "lou", id) to "trips/t1/stories/2027-07-12"), videos.sent)
        assertEquals(StoryShare.Created, model.uiState.value.done)
    }

    @Test
    fun `nothing over 10 elements, the story already holds some`() {
        val stories = FakeStories()
        val model = StoryShareViewModel(stories, null, "t1", lou)
        val full = TripStory(day, "sam", "Sam", "", mapOf("sam" to fr.familia.app.core.data.StoryEntry("Sam", (1..9).map { "sam_$it" }, emptyList())), null)
        model.share(day, listOf("lou_1", "lou_2"), full)
        assertTrue(stories.shared.isEmpty())
        assertEquals(StoryShareProblem.Full, model.uiState.value.problem)
    }

    @Test
    fun `a refused share says so and sends no video`() {
        val stories = FakeStories(fails = true)
        val videos = FakeVideos()
        val model = StoryShareViewModel(stories, videos, "t1", lou)
        model.addVideo("content://v")
        model.share(day, emptyList(), null)
        assertEquals(StoryShareProblem.Failed, model.uiState.value.problem)
        assertTrue(videos.sent.isEmpty())
        assertNull(model.uiState.value.done)
    }

    @Test
    fun `left while it is being sent, a failure keeps the word and the choice, and nothing goes twice`() {
        val gate = CompletableDeferred<Unit>()
        val stories = FakeStories(fails = true, gate = gate)
        val model = StoryShareViewModel(stories, null, "t1", lou)
        model.setCaption("Le lac")
        model.toggle("lou_2")
        assertTrue(model.uiState.value.dirty)
        model.share(day, listOf("lou_1", "lou_2"), null)
        assertFalse(model.uiState.value.dirty)

        model.abandon()
        assertTrue(model.uiState.value.publishing)

        gate.complete(Unit)
        val after = model.uiState.value
        assertEquals(StoryShareProblem.Failed, after.problem)
        assertEquals("Le lac", after.caption)
        assertEquals(setOf("lou_2"), after.unticked)
        assertTrue(after.dirty)
    }

    @Test
    fun `left while a video is being reduced, it does not come back into the next story`() {
        val gate = CompletableDeferred<Unit>()
        val model = StoryShareViewModel(FakeStories(), FakeVideos(gate = gate), "t1", lou)
        model.addVideo("content://v")
        assertTrue(model.uiState.value.dirty)

        model.abandon()
        gate.complete(Unit)
        assertEquals(StoryShareUiState(), model.uiState.value)
    }

    @Test
    fun `a video too long is refused with its reason`() {
        val model = StoryShareViewModel(FakeStories(), FakeVideos(tooLong = true), "t1", lou)
        model.addVideo("content://v")
        assertEquals(StoryShareProblem.VideoTooLong, model.uiState.value.problem)
        assertTrue(model.uiState.value.videos.isEmpty())
    }

    @Test
    fun `the word stops at 280 characters`() {
        val model = StoryShareViewModel(FakeStories(), null, "t1", lou)
        model.setCaption("x".repeat(300))
        assertEquals(280, model.uiState.value.caption.length)
    }
}
