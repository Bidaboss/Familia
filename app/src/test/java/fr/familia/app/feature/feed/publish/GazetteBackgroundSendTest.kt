package fr.familia.app.feature.feed.publish

import androidx.work.WorkInfo
import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.BackgroundSends
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * A publication with photos goes in the background (AUDIT-8): the screen shows its bar from the
 * work, the same ids come back at the next try, nothing is written by the screen itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GazetteBackgroundSendTest {

    @get:Rule
    val main = MainDispatcherRule()

    private class Posts : GazettePostRepository {
        val published = mutableListOf<GazettePost>()
        private var next = 0
        override fun observeSince(since: Instant, limit: Int): Flow<List<GazettePost>> = flowOf(emptyList())
        override fun observePost(id: String): Flow<GazettePost?> = flowOf(null)
        override fun newId(): String = "id${next++}"
        override suspend fun publish(post: GazettePost) {
            published += post
        }
        override suspend fun edit(id: String, text: String, mentionIds: List<String>, defi: String?) = Unit
        override suspend fun stopSharing(id: String, label: String) = Unit
        override suspend fun remove(id: String) = Unit
    }

    private class Sender : GazetteSender {
        val started = mutableListOf<Pair<GazettePost, List<Pair<String, String>>>>()
        val states = MutableStateFlow<BackgroundSendState?>(null)
        val cancelled = mutableListOf<String>()
        override suspend fun start(post: GazettePost, photos: List<Pair<String, String>>, videos: List<PreparedVideo>): String {
            started += post to photos
            return "send${started.size}"
        }
        override fun state(sendId: String): Flow<BackgroundSendState?> = states
        override fun cancel(sendId: String) {
            cancelled += sendId
        }
    }

    private fun viewModel(posts: Posts, sender: Sender) = PostEditViewModel(
        posts = posts,
        members = FakeMembers(),
        uploader = object : PhotoUploader {
            override suspend fun upload(source: String, photoPath: String, thumbnailPath: String) = error("the screen sends nothing itself")
        },
        currentMemberId = TestFamily.adult.id,
        postId = null,
        background = sender,
    )

    @Test
    fun `the photos go to the background, the bar follows the work, then it is done`() = runTest {
        val posts = Posts()
        val sender = Sender()
        val vm = viewModel(posts, sender)
        vm.setText("Le gâteau")
        vm.addPhotos(listOf("content://a", "content://b"))
        vm.save()

        val (post, photos) = sender.started.single()
        assertEquals(listOf("content://a", "content://b"), photos.map { it.first })
        assertEquals(post.photoIds, photos.map { it.second })
        // The work writes the publication, not the screen.
        assertTrue(posts.published.isEmpty())

        sender.states.value = BackgroundSendState.Sending(0.6f)
        val sending = vm.uiState.value as PostEditUiState.Editing
        assertEquals(2, sending.sendingPhoto)
        assertEquals(0.6f, sending.progress)

        sender.states.value = BackgroundSendState.Done
        assertEquals(PostEditUiState.Done, vm.uiState.value)
    }

    @Test
    fun `a failed send can be tried again with the same ids`() = runTest {
        val sender = Sender()
        val vm = viewModel(Posts(), sender)
        vm.addPhotos(listOf("content://a"))
        vm.save()
        sender.states.value = BackgroundSendState.Failed(BackgroundSendFailure.Failed)
        assertEquals(PostFailure.Failed, (vm.uiState.value as PostEditUiState.Editing).failure)

        sender.states.value = null
        vm.save()
        assertEquals(2, sender.started.size)
        assertEquals(sender.started[0].first.id, sender.started[1].first.id)
        assertEquals(sender.started[0].first.photoIds, sender.started[1].first.photoIds)
    }

    @Test
    fun `cancelling stops the work`() = runTest {
        val sender = Sender()
        val vm = viewModel(Posts(), sender)
        vm.addPhotos(listOf("content://a"))
        vm.save()
        sender.states.value = BackgroundSendState.Sending(0.2f)
        vm.cancelSending()
        assertEquals(listOf("send1"), sender.cancelled)
        assertNull((vm.uiState.value as PostEditUiState.Editing).sendingPhoto)
    }

    @Test
    fun `a word alone is still written by the screen`() = runTest {
        val posts = Posts()
        val sender = Sender()
        val vm = viewModel(posts, sender)
        vm.setText("Bonne nuit")
        vm.save()
        assertTrue(sender.started.isEmpty())
        assertEquals("Bonne nuit", posts.published.single().text)
    }

    @Test
    fun `the publication and its videos go through the data of the work`() {
        val post = GazettePost(
            id = "p1", authorId = "m1", authorName = "Inès", text = "Au lac", photoIds = listOf("a", "b"),
            mentionIds = listOf("m2"), place = PostPlace("Annecy", 45.9, 6.1), defi = "2026-12",
            videoIds = listOf("v1"), eventId = "e1",
        )
        val data = GazetteSendData.of(post, listOf(PreparedVideo("/files/v.mp4", "/files/v-thumb.jpg", 1200)))

        assertEquals(post, GazetteSendData.post(data))
        assertEquals(listOf("v1" to PreparedVideo("/files/v.mp4", "/files/v-thumb.jpg", 0)), GazetteSendData.videos(data))
        // A place without its point keeps no point.
        assertEquals(PostPlace("Ici"), GazetteSendData.post(GazetteSendData.of(post.copy(place = PostPlace("Ici")), emptyList()))?.place)
    }

    @Test
    fun `what the screen shows for each state of the work`() {
        assertEquals(BackgroundSendState.Waiting, BackgroundSends.stateOf(WorkInfo.State.ENQUEUED, 0f, null))
        assertEquals(BackgroundSendState.Sending(0.5f), BackgroundSends.stateOf(WorkInfo.State.RUNNING, 0.5f, null))
        assertEquals(BackgroundSendState.Done, BackgroundSends.stateOf(WorkInfo.State.SUCCEEDED, 1f, null))
        assertEquals(BackgroundSendState.Failed(BackgroundSendFailure.Refused), BackgroundSends.stateOf(WorkInfo.State.FAILED, 0f, "Refused"))
        assertEquals(BackgroundSendState.Failed(BackgroundSendFailure.Failed), BackgroundSends.stateOf(WorkInfo.State.CANCELLED, 0f, null))
        assertEquals(1, PostEditViewModel.photoShown(0f, 3))
        assertEquals(3, PostEditViewModel.photoShown(1f, 3))
    }
}
