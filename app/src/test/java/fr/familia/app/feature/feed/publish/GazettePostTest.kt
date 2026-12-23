package fr.familia.app.feature.feed.publish

import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.model.canRemoveGazettePost
import fr.familia.app.core.model.gazetteMentionCandidates
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.PostFeedCard
import fr.familia.app.feature.feed.cardOfThread
import fr.familia.app.feature.feed.postsForFeed
import fr.familia.app.feature.feed.timeLeft
import fr.familia.app.feature.joinme.FakeLocator
import fr.familia.app.feature.goodnews.FakeUploader
import fr.familia.app.testing.MainDispatcherRule
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooLongException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * « Publier dans la gazette » (récits 117, 119 et 121). TestFamily: admin1 (admin principal, h1),
 * adult1 (h1), adult2 (h2), kid1 (child with the app, parent adult1), kid2 (child without the app).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GazettePostTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val family = TestFamily.family

    private class FakePosts(initial: List<GazettePost> = emptyList()) : GazettePostRepository {
        val posts = MutableStateFlow(initial)
        val published = mutableListOf<GazettePost>()
        val edits = mutableListOf<Triple<String, String, List<String>>>()
        val defis = mutableListOf<Pair<String, String?>>()
        private var next = 0
        override fun observeSince(since: Instant, limit: Int): Flow<List<GazettePost>> = posts
        override fun observePost(id: String): Flow<GazettePost?> = posts.map { list -> list.firstOrNull { it.id == id } }
        override fun newId(): String = "id${next++}"
        override suspend fun publish(post: GazettePost) { published += post }
        override suspend fun edit(id: String, text: String, mentionIds: List<String>, defi: String?) { edits += Triple(id, text, mentionIds); defis += id to defi }
        override suspend fun remove(id: String) { posts.value = posts.value.filter { it.id != id } }
        val stopped = mutableListOf<Pair<String, String>>()
        override suspend fun stopSharing(id: String, label: String) { stopped += id to label }
    }

    private fun post(id: String, author: String, at: Long = 0) = GazettePost(id, author, author, "Coucou", createdAt = Instant.ofEpochSecond(at))

    @Test
    fun `its author, a responsible adult of its author and the admin principal remove it (récit 121)`() {
        val byKid = post("p1", "kid1")
        assertTrue(canRemoveGazettePost(byKid, TestFamily.kid, family))
        assertTrue(canRemoveGazettePost(byKid, TestFamily.adult, family))
        assertTrue(canRemoveGazettePost(byKid, TestFamily.admin, family))
        assertFalse(canRemoveGazettePost(byKid, TestFamily.otherAdult, family))
        val byAdult = post("p2", "adult2")
        assertFalse(canRemoveGazettePost(byAdult, TestFamily.adult, family))
        assertFalse(canRemoveGazettePost(byAdult, TestFamily.kid, family))
    }

    @Test
    fun `the others with the app can be named, children with it too, never one without it (PRD 119 c)`() {
        assertEquals(listOf("admin1", "adult2", "kid1"), gazetteMentionCandidates(TestFamily.adult, family).map { it.id })
        assertEquals(listOf("admin1", "adult1", "adult2"), gazetteMentionCandidates(TestFamily.kid, family).map { it.id })
    }

    @Test
    fun `a word, a photo or both, 1 000 characters and 20 photos at most (PRD 119 b)`() {
        assertEquals(setOf(PostFormError.Empty), PostForm(text = "  ").validate())
        assertTrue(PostForm(text = "Coucou").validate().isEmpty())
        assertTrue(PostForm(photos = listOf("content://a")).validate().isEmpty())
        assertEquals(setOf(PostFormError.TextTooLong), PostForm(text = "x".repeat(1001)).validate())
        val full = PostForm().withPhotos((1..4).map { "content://$it" }).withPhotos((3..25).map { "content://$it" })
        assertEquals((1..20).map { "content://$it" }, full.photos)
    }

    private class FakeVideos(private val failure: Exception? = null) : VideoPublisher {
        val prepared = mutableListOf<String>()
        val sent = mutableListOf<List<String>>()
        override var wifiOnly: Boolean = false
        override suspend fun prepare(source: String, onProgress: (Float) -> Unit): PreparedVideo {
            failure?.let { throw it }
            prepared += source
            onProgress(1f)
            return PreparedVideo("/v/$source.mp4", "/v/$source.jpg", 30_000)
        }
        override fun send(prepared: PreparedVideo, videoPath: String, thumbnailPath: String, documentPath: String) {
            sent += listOf(prepared.video, videoPath, thumbnailPath, documentPath)
        }
    }

    @Test
    fun `2 videos at most, and never more than 20 with the photos (récit 120 b)`() {
        val two = PostForm().withVideos(listOf("v1", "v2", "v3"))
        assertEquals(listOf("v1", "v2"), two.videos)
        val full = PostForm().withPhotos((1..19).map { "p$it" }).withVideos(listOf("v1", "v2"))
        assertEquals(listOf("v1"), full.videos)
        assertEquals(18, PostForm(videos = listOf("v1", "v2")).withPhotos((1..25).map { "p$it" }).photos.size)
        assertTrue(PostForm(videos = listOf("v1")).validate().isEmpty())
    }

    @Test
    fun `a video is reduced first, then the publication is written, then it goes in the background`() = runTest {
        val posts = FakePosts()
        val videos = FakeVideos()
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null, videos = videos)
        advanceUntilIdle()
        vm.addVideos(listOf("content://v"))
        vm.save()
        advanceUntilIdle()
        assertEquals(PostEditUiState.Done, vm.uiState.value)
        val post = posts.published.single()
        val videoId = post.videoIds.single()
        assertEquals(listOf("content://v"), videos.prepared)
        assertEquals(
            listOf("/v/content://v.mp4", "gazettePosts/adult1/${post.id}/$videoId.mp4", "gazettePosts/adult1/${post.id}/$videoId-thumb.jpg", "gazettePosts/${post.id}"),
            videos.sent.single(),
        )
    }

    @Test
    fun `a video too long is told, nothing is published`() = runTest {
        val posts = FakePosts()
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null, videos = FakeVideos(VideoTooLongException(120_000)))
        advanceUntilIdle()
        vm.addVideos(listOf("content://v"))
        vm.save()
        advanceUntilIdle()
        val state = vm.uiState.value as PostEditUiState.Editing
        assertEquals(PostFailure.VideoTooLong, state.failure)
        assertFalse(state.isSaving)
        assertTrue(posts.published.isEmpty())
    }

    @Test
    fun `without videos on this phone, none can be added, and Wi-Fi only is kept`() = runTest {
        val plain = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null)
        advanceUntilIdle()
        plain.addVideos(listOf("content://v"))
        assertTrue((plain.uiState.value as PostEditUiState.Editing).form.videos.isEmpty())
        val videos = FakeVideos()
        val vm = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, videos = videos)
        advanceUntilIdle()
        vm.setVideosWifiOnly(true)
        assertTrue(videos.wifiOnly)
        assertTrue((vm.uiState.value as PostEditUiState.Editing).videosWifiOnly)
    }

    @Test
    fun `photos shared from another app are already in a new publication, never in a modification`() = runTest {
        val shared = listOf("content://g/1", "content://g/2")
        val vm = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, sharedPhotos = shared)
        advanceUntilIdle()
        assertEquals(shared, (vm.uiState.value as PostEditUiState.Editing).form.photos)
        val mine = post("p1", "adult1")
        val edit = PostEditViewModel(FakePosts(listOf(mine)), FakeMembers(), FakeUploader(), "adult1", "p1", sharedPhotos = shared)
        advanceUntilIdle()
        assertTrue((edit.uiState.value as PostEditUiState.Editing).form.photos.isEmpty())
    }

    @Test
    fun `a video shared from the gallery is already in a new publication, with the limits of Publier (AUDIT-4)`() = runTest {
        val vm = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, videos = FakeVideos(), sharedVideos = listOf("content://g/v1", "content://g/v2", "content://g/v3"))
        advanceUntilIdle()
        assertEquals(listOf("content://g/v1", "content://g/v2"), (vm.uiState.value as PostEditUiState.Editing).form.videos)
        // Where videos cannot go (« Voir comme »), the shared video is left out.
        val noVideos = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, sharedVideos = listOf("content://g/v1"))
        advanceUntilIdle()
        assertTrue((noVideos.uiState.value as PostEditUiState.Editing).form.videos.isEmpty())
    }

    @Test
    fun `the gazette shows the publications of its window, newest first`() {
        val list = listOf(post("old", "adult1", 10), post("new", "adult1", 300), post("mid", "adult2", 200), GazettePost("pending", "adult1", "a", "x"))
        assertEquals(listOf("new", "mid"), postsForFeed(list, Instant.ofEpochSecond(100), 10).map { it.id })
        assertEquals(listOf("new"), postsForFeed(list, Instant.ofEpochSecond(100), 1).map { it.id })
    }

    @Test
    fun `publishing sends the photos first, then the publication, with only who may be named`() = runTest {
        val posts = FakePosts()
        val uploader = FakeUploader()
        val vm = PostEditViewModel(posts, FakeMembers(), uploader, "adult1", null)
        advanceUntilIdle()
        vm.setText("Belle journée avec @Kid1 et @Kid2")
        vm.setMentions(setOf("kid1", "kid2"))
        vm.addPhotos(listOf("content://a"))
        vm.save()
        advanceUntilIdle()
        assertEquals(PostEditUiState.Done, vm.uiState.value)
        val sent = posts.published.single()
        assertEquals("adult1", sent.authorId)
        assertEquals(listOf("kid1"), sent.mentionIds)
        assertEquals(1, sent.photoIds.size)
        assertEquals("gazettePosts/adult1/${sent.id}/${sent.photoIds[0]}.jpg", uploader.sent.single().second)
    }

    @Test
    fun `an empty publication is refused, a word alone goes without any photo`() = runTest {
        val posts = FakePosts()
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null)
        advanceUntilIdle()
        vm.save()
        assertEquals(setOf(PostFormError.Empty), (vm.uiState.value as PostEditUiState.Editing).errors)
        vm.setText("Un mot")
        vm.save()
        advanceUntilIdle()
        assertEquals(emptyList<String>(), posts.published.single().photoIds)
    }

    @Test
    fun `only its author changes the text, the photos stay`() = runTest {
        val posts = FakePosts(listOf(post("p1", "kid1").copy(photoIds = listOf("a"))))
        val parent = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", "p1")
        advanceUntilIdle()
        assertEquals(PostEditUiState.Unavailable, parent.uiState.value)
        val author = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "kid1", "p1")
        advanceUntilIdle()
        author.setText("")
        author.save()
        advanceUntilIdle()
        assertEquals(Triple("p1", "", emptyList<String>()), posts.edits.single())
    }

    @Test
    fun `the chef de famille of the child removes it too, not the chef of another one (règle du 25 11)`() {
        fun m(id: String, household: String, admin: Boolean = false, profile: MemberProfile = MemberProfile.Adult, parents: List<String> = emptyList()) =
            Member(id, id, "$id@example.com", null, household, profile, admin, parents, "uid-$id")
        val owner = m("owner", "h0", admin = true)
        val chef = m("chef", "h1", admin = true)
        val otherChef = m("chef2", "h2", admin = true)
        val parent = m("parent", "h1")
        val child = m("child", "h1", profile = MemberProfile.ChildWithApp, parents = listOf("parent"))
        val family = Family(emptyList(), listOf(owner, chef, otherChef, parent, child), ownerId = "owner")
        val byChild = post("p", "child")
        assertTrue(canRemoveGazettePost(byChild, chef, family))
        assertTrue(canRemoveGazettePost(byChild, parent, family))
        assertTrue(canRemoveGazettePost(byChild, owner, family))
        assertFalse(canRemoveGazettePost(byChild, otherChef, family))
        // A chef never removes the publication of another adult of the household.
        assertFalse(canRemoveGazettePost(post("q", "parent"), chef, family))
    }

    @Test
    fun `a position alone is a publication, shared 2 hours (récit 117)`() {
        val here = PostPlace("Annecy · Haute-Savoie", 45.9, 6.12)
        assertTrue(PostForm(place = here).validate().isEmpty())
        val at = Instant.ofEpochSecond(1_000)
        val shared = post("p", "adult1").copy(createdAt = at, place = here)
        assertEquals(at.plus(Duration.ofHours(2)), shared.shareEndsAt)
        assertTrue(shared.isSharing(at.plus(Duration.ofMinutes(119))))
        assertFalse(shared.isSharing(at.plus(Duration.ofHours(2))))
        // Once stopped, only the name stays: no point, nothing shared.
        val stopped = shared.copy(place = PostPlace(here.label))
        assertEquals(null, stopped.shareEndsAt)
        assertFalse(stopped.isSharing(at))
    }

    @Test
    fun `the time left reads 1 h 10, 1 h, 45 min, and never 0 min`() {
        assertEquals("1 h 10", timeLeft(Duration.ofMinutes(70)))
        assertEquals("1 h", timeLeft(Duration.ofMinutes(60)))
        assertEquals("45 min", timeLeft(Duration.ofMinutes(45)))
        assertEquals("1 min", timeLeft(Duration.ofSeconds(5)))
    }

    @Test
    fun `« Dire où je suis » puts the town of the moment, or « Ma position », and sends the point`() = runTest {
        val posts = FakePosts()
        val locator = FakeLocator(position = 45.9 to 6.12, addresses = mapOf((45.9 to 6.12) to "Annecy · Haute-Savoie"))
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null, locator = locator)
        advanceUntilIdle()
        vm.locate()
        advanceUntilIdle()
        assertEquals(PostPlace("Annecy · Haute-Savoie", 45.9, 6.12), (vm.uiState.value as PostEditUiState.Editing).form.place)
        vm.save()
        advanceUntilIdle()
        assertEquals(PostPlace("Annecy · Haute-Savoie", 45.9, 6.12), posts.published.single().place)

        locator.position = 1.0 to 2.0
        val unnamed = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, locator = locator)
        advanceUntilIdle()
        unnamed.locate()
        advanceUntilIdle()
        assertEquals("Ma position", (unnamed.uiState.value as PostEditUiState.Editing).form.place?.label)
    }

    @Test
    fun `no position, or the permission refused, says so and publishes nothing`() = runTest {
        val vm = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, locator = FakeLocator(position = null))
        advanceUntilIdle()
        vm.locate()
        advanceUntilIdle()
        val editing = vm.uiState.value as PostEditUiState.Editing
        assertEquals(PlaceProblem.NoPosition, editing.placeProblem)
        assertEquals(null, editing.form.place)
        vm.locationRefused()
        assertEquals(PlaceProblem.NoPermission, (vm.uiState.value as PostEditUiState.Editing).placeProblem)
        assertFalse((vm.uiState.value as PostEditUiState.Editing).canPublish)
    }

    @Test
    fun `a touched notification finds the card of its thread, or nothing once it left the gazette (PR 7)`() {
        val cards = listOf(PostFeedCard(post("p1", "adult1"), null), PostFeedCard(post("p2", "adult2"), null))
        assertEquals("p2", (cardOfThread(cards, "post:p2") as PostFeedCard).post.id)
        assertEquals(null, cardOfThread(cards, "post:gone"))
    }

    private class OneDefi(private val defi: fr.familia.app.core.model.MonthDefi?) : fr.familia.app.core.data.DefiRepository {
        override fun observeList(): Flow<List<fr.familia.app.core.model.DefiItem>> = MutableStateFlow(emptyList())
        override suspend fun add(draft: fr.familia.app.core.model.DefiDraft, rank: Int) = Unit
        override suspend fun update(id: String, draft: fr.familia.app.core.model.DefiDraft) = Unit
        override suspend fun delete(id: String) = Unit
        override suspend fun setRanks(ranks: Map<String, Int>) = Unit
        override suspend fun putBack(ranks: Map<String, Int>) = Unit
        override fun observeDefi(month: java.time.YearMonth): Flow<fr.familia.app.core.model.MonthDefi?> = MutableStateFlow(defi)
    }

    private val december = java.time.YearMonth.of(2026, 12)
    private val noel = fr.familia.app.core.model.MonthDefi(december, fr.familia.app.core.model.DefiDraft("🎄", "Le mois de Noël", "", "Partager Noël chez moi"))

    @Test
    fun `without a défi in progress, nothing is ticked`() = runTest {
        val vm = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, defis = OneDefi(null), month = december)
        advanceUntilIdle()
        val editing = vm.uiState.value as PostEditUiState.Editing
        assertEquals(null, editing.defiOffer)
        assertEquals(null, editing.form.defi)
    }

    @Test
    fun `a publication of mine made during the défi can be counted for it by hand, once (récit 150)`() {
        val inDecember = GazettePost("p1", "adult1", "adult1", "Notre sapin", createdAt = Instant.parse("2026-12-05T10:00:00Z"))
        assertTrue(fr.familia.app.feature.feed.canCountForDefi(inDecember, noel))
        // Already counted, a défi over, none in progress, made before the défi: no.
        assertFalse(fr.familia.app.feature.feed.canCountForDefi(inDecember.copy(defi = "2026-12"), noel))
        assertFalse(fr.familia.app.feature.feed.canCountForDefi(inDecember, noel.copy(ended = true)))
        assertFalse(fr.familia.app.feature.feed.canCountForDefi(inDecember, null))
        assertFalse(fr.familia.app.feature.feed.canCountForDefi(inDecember.copy(createdAt = Instant.parse("2026-11-30T21:00:00Z")), noel))
        // 30 November at 23 h 30 UTC is already 1 December at 0 h 30 in Paris: it counts.
        assertTrue(fr.familia.app.feature.feed.canCountForDefi(inDecember.copy(createdAt = Instant.parse("2026-11-30T23:30:00Z")), noel))
        assertFalse(fr.familia.app.feature.feed.canCountForDefi(inDecember.copy(createdAt = null), noel))
    }

    @Test
    fun `from the card of the défi the chip is on, and the publication carries the month (récit 35 ter)`() = runTest {
        val posts = FakePosts()
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null, defis = OneDefi(noel), withDefi = true, month = december)
        advanceUntilIdle()
        val editing = vm.uiState.value as PostEditUiState.Editing
        assertEquals(december, editing.form.defi)
        assertEquals("🏆 Défi · Le mois de Noël", editing.defiOffer?.chipLabel)
        vm.setText("Notre sapin")
        vm.save()
        advanceUntilIdle()
        assertEquals("2026-12", posts.published.single().defi)
    }

    @Test
    fun `from Publier the chip is already on during a défi (récit 150), it turns off and on, and a défi over is not offered`() = runTest {
        val posts = FakePosts()
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null, defis = OneDefi(noel), month = december)
        advanceUntilIdle()
        assertEquals(december, (vm.uiState.value as PostEditUiState.Editing).form.defi)
        vm.toggleDefi()
        assertEquals(null, (vm.uiState.value as PostEditUiState.Editing).form.defi)
        vm.toggleDefi()
        assertEquals(december, (vm.uiState.value as PostEditUiState.Editing).form.defi)
        // A publication with nothing to do with it: unticked.
        vm.toggleDefi()
        vm.setText("Rien à voir")
        vm.save()
        advanceUntilIdle()
        assertEquals(null, posts.published.single().defi)
        val over = PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, defis = OneDefi(noel.copy(ended = true)), withDefi = true, month = december)
        advanceUntilIdle()
        assertEquals(null, (over.uiState.value as PostEditUiState.Editing).defiOffer)
        assertEquals(null, (over.uiState.value as PostEditUiState.Editing).form.defi)
    }

    @Test
    fun `editing a publication, the défi box can be ticked and unticked, a past month stays`() = runTest {
        val posts = FakePosts(listOf(post("p1", "kid1"), post("p2", "kid1").copy(defi = "2026-12"), post("p3", "kid1").copy(defi = "2026-11")))
        fun edit(id: String) = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "kid1", id, defis = OneDefi(noel), month = december)
        val tick = edit("p1")
        advanceUntilIdle()
        tick.toggleDefi()
        tick.save()
        advanceUntilIdle()
        val untick = edit("p2")
        advanceUntilIdle()
        assertEquals(december, (untick.uiState.value as PostEditUiState.Editing).form.defi)
        untick.toggleDefi()
        untick.save()
        advanceUntilIdle()
        val past = edit("p3")
        advanceUntilIdle()
        assertEquals(false, (past.uiState.value as PostEditUiState.Editing).defiToggleable())
        past.toggleDefi()
        past.save()
        advanceUntilIdle()
        assertEquals(listOf("p1" to "2026-12", "p2" to null, "p3" to "2026-11"), posts.defis)
    }
}
