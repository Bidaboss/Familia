package fr.familia.app.feature.feed.publish

import androidx.work.WorkInfo
import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.BackgroundSends
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.photo.sendFamilyOf
import fr.familia.app.core.photo.withSendFamily
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * A publication with photos goes in the background (AUDIT-8): the window closes as soon as the work
 * has it (12/12), the gazette shows it on its way, nothing is written by the screen itself.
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
        /** What the window says after each photo reduced. */
        val steps = mutableListOf<Pair<Int?, Float?>>()
        var progress: () -> Pair<Int?, Float?> = { null to null }
        val started = mutableListOf<Pair<GazettePost, List<Pair<String, String>>>>()
        override suspend fun start(post: GazettePost, photos: List<Pair<String, String>>, videos: List<PreparedVideo>, onReduced: (Int) -> Unit): String {
            started += post to photos
            photos.indices.forEach { onReduced(it + 1); steps += progress() }
            return "send${started.size}"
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
    fun `the photos go to the background and the window closes at once`() = runTest {
        val posts = Posts()
        val sender = Sender()
        val vm = viewModel(posts, sender)
        vm.setText("Le gâteau")
        vm.addPhotos(listOf("content://a", "content://b"))
        vm.save()

        val (post, photos) = sender.started.single()
        assertEquals(listOf("content://a", "content://b"), photos.map { it.first })
        assertEquals(post.photoIds, photos.map { it.second })
        // The work writes the publication, not the screen, and the screen does not wait for it.
        assertTrue(posts.published.isEmpty())
        assertEquals(PostEditUiState.Done, vm.uiState.value)
    }

    @Test
    fun `the window follows the photos while the phone reduces them`() = runTest {
        val sender = Sender()
        val vm = viewModel(Posts(), sender)
        sender.progress = { (vm.uiState.value as PostEditUiState.Editing).let { it.sendingPhoto to it.progress } }
        vm.addPhotos((1..4).map { "content://$it" })
        vm.save()

        assertEquals(listOf(2 to 0.25f, 3 to 0.5f, 4 to 0.75f, 4 to 1f), sender.steps)
    }

    /** WorkManager refuses more than 10 Ko: 20 photos, each a copy with grimaces, and a long text of accents fit. */
    @Test
    fun `the fullest publication fits in the data of the work`() {
        fun id(kind: String, i: Int) = kind + i.toString().padStart(20 - kind.length, '0')
        val photos = (1..20).map { id("p", it) }
        val post = GazettePost(
            id = id("post", 1), authorId = id("m", 1), authorName = "Inès", text = "é".repeat(GazettePost.TEXT_MAX), photoIds = photos,
            mentionIds = (1..GazettePost.MENTIONS_MAX).map { id("m", it) }, eventId = id("e", 1), gazetteOnly = photos,
            grimaceOf = photos.associateWith { "families/${id("f", 1)}/gazettePosts/${id("m", 1)}/${id("post", 1)}/$it.jpg" },
        )
        assertEquals(post, GazetteSendData.post(GazetteSendData.of(post, emptyList())))
    }

    @Test
    fun `the strip shows the live work, else the failed one still on the phone`() {
        val failed = BackgroundSendState.Failed(BackgroundSendFailure.Failed)
        val works = listOf(
            // Tried again: the failed work gives way to the new one.
            GazetteWork("a", failed), GazetteWork("a", BackgroundSendState.Sending(0.4f)),
            // Failed, photos kept: « Réessayer ».
            GazetteWork("b", failed),
            // Failed then abandoned: its photos are gone.
            GazetteWork("c", failed),
            // Sent: nothing.
            GazetteWork("d", failed), GazetteWork("d", BackgroundSendState.Done),
            GazetteWork("e", BackgroundSendState.Waiting),
        )
        val shown = pendingSends(works) { it != "c" }
        assertEquals(
            listOf("a" to BackgroundSendState.Sending(0.4f), "b" to failed, "e" to BackgroundSendState.Waiting),
            shown,
        )
    }

    @Test
    fun `a send started in the second family stays there when tried again after a switch`() {
        // The copies with grimaces (gazetteOnly) stay out of the albums after a retry too.
        val post = GazettePost(id = "p1", authorId = "m1", authorName = "Inès", text = "Au lac", photoIds = listOf("a", "g"), gazetteOnly = listOf("g"), grimaceOf = mapOf("g" to "gazettePosts/m1/p1/a.jpg"))
        // What start() keeps beside the photos: the data of the work, with the family open then.
        val kept = withSendFamily(GazetteSendData.of(post, emptyList()), "f2").toByteArray()
        // « Réessayer » later, another family open meanwhile: the work reads the family from what was kept.
        val again = androidx.work.Data.fromByteArray(kept)
        assertEquals("f2", sendFamilyOf(again))
        assertEquals(post, GazetteSendData.post(again))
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
    }
}
