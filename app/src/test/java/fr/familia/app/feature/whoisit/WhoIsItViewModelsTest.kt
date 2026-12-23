package fr.familia.app.feature.whoisit

import androidx.lifecycle.SavedStateHandle
import fr.familia.app.core.data.WhoIsItRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.FakePhotoSender
import fr.familia.app.core.photo.PhotoSendFinish
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.WhoIsItRevealChoice
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Plays the rules like Firestore (récit 131): the answer shows to its author, and to everyone once
 * revealed; the guesses of the others once revealed; one's own guess at any time. A listener
 * refused at the start stays empty for good (it is never reopened).
 */
private class FakeWhoIsIt(private val me: String, private val now: () -> Instant = { NOW }) : WhoIsItRepository {
    val posts = MutableStateFlow(listOf(WhoIsItPost("w1", "adult2", "Inès", "Un mariage", null, revealAt = LATER)))
    val answers = MutableStateFlow(mapOf("w1" to WhoIsItAnswer("Mamie Jeanne", 1961)))
    val guesses = MutableStateFlow<Map<String, List<WhoIsItGuess>>>(emptyMap())
    val published = mutableListOf<Pair<WhoIsItPost, WhoIsItAnswer>>()
    val deleted = mutableListOf<String>()
    val reveals = mutableListOf<Instant?>()
    val early = mutableListOf<Boolean>()

    private fun post(id: String) = posts.value.firstOrNull { it.id == id }
    private fun revealed(id: String) = post(id)?.isRevealed(now()) == true

    override fun observeLatest(count: Int): Flow<List<WhoIsItPost>> = posts.map { it.take(count) }
    override fun observePost(id: String): Flow<WhoIsItPost?> = posts.map { list -> list.firstOrNull { it.id == id } }
    override fun observeAnswer(id: String): Flow<WhoIsItAnswer?> =
        if (post(id)?.authorId == me || revealed(id)) answers.map { it[id] } else flowOf(null)
    override fun observeGuesses(id: String): Flow<List<WhoIsItGuess>> = if (revealed(id)) guesses.map { it[id].orEmpty() } else flowOf(emptyList())
    override fun observeMyGuess(id: String, memberId: String): Flow<WhoIsItGuess?> = guesses.map { all -> all[id].orEmpty().firstOrNull { it.memberId == memberId } }
    override fun newPostId(): String = "new"
    override suspend fun publish(post: WhoIsItPost, answer: WhoIsItAnswer) {
        published += post to answer
    }
    val corrections = mutableListOf<Pair<String?, WhoIsItAnswer?>>()
    var refuseCorrections = false
    override suspend fun correct(id: String, hint: String?, answer: WhoIsItAnswer?) {
        if (refuseCorrections) throw IOException("refused")
        corrections += hint to answer
        hint?.let { h -> posts.value = posts.value.map { if (it.id == id) it.copy(hint = h) else it } }
        answer?.let { answers.value = answers.value + (id to it) }
    }
    override suspend fun guess(id: String, guess: WhoIsItGuess) {
        val others = guesses.value[id].orEmpty().filter { it.memberId != guess.memberId }
        guesses.value = guesses.value + (id to others + guess)
        posts.value = posts.value.map { if (it.id == id) it.copy(guessers = (it.guessers + guess.memberId).distinct().sorted()) else it }
    }
    override suspend fun setRevealAt(id: String, at: Instant?) {
        reveals += at
        posts.value = posts.value.map { if (it.id == id) it.copy(revealAt = at ?: now()) else it }
    }
    override suspend fun setRevealEarly(id: String, early: Boolean) {
        this.early += early
    }
    override suspend fun delete(id: String) {
        deleted += id
    }
}

/** Tuesday 1/12/2026 at 13 h in Paris; the photo reveals on Friday 4/12 at 18 h. */
private val NOW: Instant = Instant.parse("2026-12-01T12:00:00Z")
private val LATER: Instant = Instant.parse("2026-12-04T17:00:00Z")

private class FakeMemory : WhoIsItMemory {
    val saved = mutableMapOf<String, Set<String>>()
    override fun load(memberId: String, kind: String): Set<String> = saved["$memberId-$kind"].orEmpty()
    override fun save(memberId: String, kind: String, ids: Set<String>) {
        saved["$memberId-$kind"] = ids
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WhoIsItViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `before the reveal my answer is kept and changed, and nothing of the others shows`() = runTest {
        val repo = FakeWhoIsIt("adult1")
        val memory = FakeMemory()
        val vm = WhoIsItPostViewModel(repo, "adult1", "Camille", "w1", isOwner = false, memory = memory, thisYear = 2026, clock = { NOW })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        fun ready() = vm.uiState.value as WhoIsItPostUiState.Ready
        assertFalse(ready().revealed)
        assertTrue(ready().canGuess)
        assertTrue(ready().editing)
        assertFalse(ready().canDelete)

        vm.setWho("Mamie Jeanne")
        vm.setYear("1700")
        vm.guess()
        assertTrue(ready().yearInvalid)

        vm.setYear("1965")
        vm.guess()
        assertFalse(ready().revealed)
        assertFalse(ready().editing)
        assertNull(ready().answer)
        assertTrue(ready().guesses.isEmpty())
        assertEquals(WhoIsItGuess("adult1", "Camille", "Mamie Jeanne", 1965), ready().myGuess)
        assertEquals(listOf("adult1"), ready().answered.map { it.id })
        assertEquals(setOf("w1"), memory.load("adult1", GUESSED))

        vm.editGuess()
        assertEquals("Mamie Jeanne", ready().who)
        assertEquals("1965", ready().year)
        vm.dontKnow()
        assertEquals("", repo.guesses.value["w1"]!!.single().who)
        assertNull(repo.guesses.value["w1"]!!.single().year)
    }

    @Test
    fun `at its date everything shows, even before the server writes anything`() = runTest {
        val clock = MutableStateFlow(NOW)
        val repo = FakeWhoIsIt("adult1") { clock.value }
        repo.guess("w1", WhoIsItGuess("adult3", "Noé", "Mamie Jeanne", 1961))
        val vm = WhoIsItPostViewModel(repo, "adult1", "Camille", "w1", isOwner = false, clock = { clock.value })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        fun ready() = vm.uiState.value as WhoIsItPostUiState.Ready
        assertFalse(ready().revealed)
        assertNull(ready().answer)

        clock.value = LATER
        advanceTimeBy(Duration.between(NOW, LATER).toMillis() + 2_000)
        assertTrue(ready().revealed)
        assertFalse(ready().canGuess)
        assertEquals("Mamie Jeanne", ready().answer?.who)
        assertEquals(listOf("adult3"), ready().guesses.map { it.memberId })
    }

    @Test
    fun `its author reads the answer, never the guesses before the reveal, and reveals now or later`() = runTest {
        val repo = FakeWhoIsIt("adult2")
        repo.guess("w1", WhoIsItGuess("adult1", "Camille", "Papi", null))
        val author = WhoIsItPostViewModel(repo, "adult2", "Inès", "w1", isOwner = false, clock = { NOW })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { author.uiState.collect {} }
        fun ready() = author.uiState.value as WhoIsItPostUiState.Ready
        assertFalse(ready().revealed)
        assertEquals("Mamie Jeanne", ready().answer?.who)
        assertTrue(ready().guesses.isEmpty())
        assertFalse(ready().canGuess)
        assertTrue(ready().canDelete)
        assertTrue(ready().canMoveReveal)

        author.postpone(LocalDate.of(2026, 12, 6))
        assertEquals(listOf<Instant?>(Instant.parse("2026-12-06T17:00:00Z")), repo.reveals)
        author.postpone(LocalDate.of(2027, 2, 1))
        assertEquals(1, repo.reveals.size) // More than 30 days: refused.
        author.setRevealEarly(false)
        assertEquals(listOf(false), repo.early)

        author.revealNow()
        assertEquals(null, repo.reveals.last())
        assertTrue(ready().revealed)
        assertFalse(ready().canMoveReveal)
    }

    @Test
    fun `its author corrects the hint and the answer, before and after the reveal`() = runTest {
        val repo = FakeWhoIsIt("adult2")
        val vm = WhoIsItPostViewModel(repo, "adult2", "Inès", "w1", isOwner = false, thisYear = 2026, clock = { NOW })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        fun ready() = vm.uiState.value as WhoIsItPostUiState.Ready
        assertTrue(ready().canCorrect)
        assertFalse(ready().correcting)

        vm.correct()
        assertTrue(ready().correcting)
        assertEquals(listOf("Un mariage", "Mamie Jeanne", "1961"), listOf(ready().hint, ready().who, ready().year))
        vm.saveCorrection() // Nothing changed: nothing is sent.
        assertFalse(ready().correcting)
        assertTrue(repo.corrections.isEmpty())

        vm.correct()
        vm.setWho(" ")
        vm.saveCorrection()
        vm.setWho("Mamie Rose")
        vm.setYear("1700")
        vm.saveCorrection()
        assertTrue(ready().yearInvalid)
        assertTrue(repo.corrections.isEmpty())
        vm.setYear("")
        vm.saveCorrection()
        assertEquals(listOf<Pair<String?, WhoIsItAnswer?>>(null to WhoIsItAnswer("Mamie Rose", null)), repo.corrections)
        assertFalse(ready().correcting)
        assertEquals("Mamie Rose", ready().answer?.who)

        vm.revealNow()
        assertTrue(ready().revealed)
        vm.correct()
        vm.setHint(" Un baptême ")
        repo.refuseCorrections = true
        vm.saveCorrection()
        assertTrue(ready().failed && ready().correcting)
        assertEquals(" Un baptême ", ready().hint)
        repo.refuseCorrections = false
        vm.saveCorrection()
        assertEquals("Un baptême" to null, repo.corrections.last())
        assertEquals("Un baptême", ready().post.hint)
    }

    @Test
    fun `nobody else corrects it, nor its author in « Voir comme »`() = runTest {
        for ((me, canWrite) in listOf("adult1" to true, "adult2" to false)) {
            val repo = FakeWhoIsIt(me)
            val vm = WhoIsItPostViewModel(repo, me, "Camille", "w1", isOwner = true, canWrite = canWrite, clock = { NOW })
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            vm.correct()
            vm.setWho("Papi")
            vm.saveCorrection()
            val ready = vm.uiState.value as WhoIsItPostUiState.Ready
            assertFalse(ready.canCorrect || ready.correcting)
            assertTrue(repo.corrections.isEmpty())
        }
    }

    @Test
    fun `a photo from before v2 is revealed at once, and the parent of a child author may remove it`() = runTest {
        val repo = FakeWhoIsIt("adult1")
        repo.posts.value = listOf(WhoIsItPost("w1", "kid1", "Lou", "", null))
        val family = Family(
            emptyList(),
            listOf(
                Member("adult1", "Camille", null, null, "h1", MemberProfile.Adult, isAdmin = false, parentIds = emptyList(), uid = "u1"),
                Member("kid1", "Lou", null, null, "h1", MemberProfile.ChildWithApp, isAdmin = false, parentIds = listOf("adult1"), uid = "u2"),
            ),
        )
        val vm = WhoIsItPostViewModel(repo, "adult1", "Camille", "w1", isOwner = false, family = flowOf(family), clock = { NOW })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val ready = vm.uiState.value as WhoIsItPostUiState.Ready
        assertTrue(ready.revealed)
        assertEquals("Mamie Jeanne", ready.answer?.who)
        assertFalse(ready.canGuess)
        assertTrue(ready.canDelete)
        assertEquals(1, ready.players) // The parent has the app, the child author is left out.
    }

    @Test
    fun `in « Voir comme » one reads but never guesses nor removes`() = runTest {
        val repo = FakeWhoIsIt("adult1")
        val vm = WhoIsItPostViewModel(repo, "adult1", "Camille", "w1", isOwner = true, canWrite = false, clock = { NOW })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val ready = vm.uiState.value as WhoIsItPostUiState.Ready
        assertFalse(ready.canGuess)
        assertFalse(ready.canDelete)
        vm.dontKnow()
        vm.delete()
        assertTrue(repo.guesses.value.isEmpty())
        assertTrue(repo.deleted.isEmpty())
    }

    @Test
    fun `a photo is published with its answer, and needs a photo and a name`() = runTest {
        val repo = FakeWhoIsIt("adult1")
        val uploads = mutableListOf<String>()
        val vm = WhoIsItEditViewModel(repo, { _, photo, thumb -> uploads += photo; uploads += thumb }, "adult1", "Camille", SavedStateHandle(), thisYear = 2026, clock = { NOW })
        vm.publish()
        val errors = (vm.uiState.value as WhoIsItEditUiState.Editing).errors
        assertEquals(setOf(WhoIsItFormError.PhotoMissing, WhoIsItFormError.WhoMissing), errors)

        vm.setPhoto("content://photo")
        vm.setWho("Mamie Jeanne")
        vm.setYear("1961")
        vm.setHint("Un mariage")
        vm.publish()
        assertEquals(WhoIsItEditUiState.Done("new"), vm.uiState.value)
        assertEquals(listOf("whoIsIt/adult1/new/photo.jpg", "whoIsIt/adult1/new/photo-thumb.jpg"), uploads)
        assertEquals(WhoIsItAnswer("Mamie Jeanne", 1961), repo.published.single().second)
        assertEquals("Un mariage", repo.published.single().first.hint)
        // « Dans 3 jours » by default: Friday 4/12 at 18 h, early reveal ticked.
        assertEquals(LATER, repo.published.single().first.revealAt)
        assertTrue(repo.published.single().first.revealEarly)
    }

    @Test
    fun `the reveal is next Sunday or a picked date at 18 h, never past 30 days`() = runTest {
        val repo = FakeWhoIsIt("adult1")
        val vm = WhoIsItEditViewModel(repo, { _, _, _ -> }, "adult1", "Camille", SavedStateHandle(), thisYear = 2026, clock = { NOW })
        vm.setPhoto("content://photo")
        vm.setWho("Mamie Jeanne")
        vm.setReveal(WhoIsItRevealChoice.OnDate)
        vm.publish()
        assertEquals(setOf(WhoIsItFormError.RevealDayMissing), (vm.uiState.value as WhoIsItEditUiState.Editing).errors)

        vm.setRevealDay(LocalDate.of(2027, 1, 15))
        assertNull(vm.revealDay((vm.uiState.value as WhoIsItEditUiState.Editing).form))
        vm.setReveal(WhoIsItRevealChoice.NextSunday)
        vm.setRevealEarly(false)
        vm.publish()
        val post = repo.published.single().first
        assertEquals(Instant.parse("2026-12-06T17:00:00Z"), post.revealAt)
        assertFalse(post.revealEarly)
    }

    @Test
    fun `the chosen photo survives Android stopping the app with the rest of the draft`() = runTest {
        val saved = SavedStateHandle()
        val first = WhoIsItEditViewModel(FakeWhoIsIt("adult1"), { _, _, _ -> }, "adult1", "Camille", saved, thisYear = 2026)
        first.setPhoto("content://photo")
        first.setWho("Tonton Paul")

        val form = (WhoIsItEditViewModel(FakeWhoIsIt("adult1"), { _, _, _ -> }, "adult1", "Camille", saved, thisYear = 2026).uiState.value as WhoIsItEditUiState.Editing).form

        assertEquals("content://photo", form.photo)
        assertEquals("Tonton Paul", form.who)
    }
}

/** AUDIT-8: the photo and the post go to the background; the screen waits for the work. */
@OptIn(ExperimentalCoroutinesApi::class)
class WhoIsItBackgroundSendTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun published(repo: FakeWhoIsIt, sender: FakePhotoSender) =
        WhoIsItEditViewModel(repo, { _, _, _ -> error("the screen sends nothing itself") }, "adult1", "Camille", SavedStateHandle(), thisYear = 2026, clock = { NOW }, background = sender).apply {
            setPhoto("content://photo")
            setWho("Mamie Jeanne")
            setYear("1961")
            publish()
        }

    @Test
    fun `the photo and its answer are handed over, then the post opens`() = runTest {
        val repo = FakeWhoIsIt("adult1")
        val sender = FakePhotoSender()
        val vm = published(repo, sender)

        val (photos, finish) = sender.started.single()
        assertEquals(listOf("whoIsIt/adult1/new/photo.jpg"), photos.map { it.photoPath })
        assertEquals(WhoIsItAnswer("Mamie Jeanne", 1961), (finish as PhotoSendFinish.NewWhoIsIt).answer)
        assertTrue(repo.published.isEmpty())
        assertTrue((vm.uiState.value as WhoIsItEditUiState.Editing).sending)

        sender.states.value = BackgroundSendState.Done
        assertEquals(WhoIsItEditUiState.Done("new"), vm.uiState.value)
    }

    @Test
    fun `a send refused leaves the form to try again`() = runTest {
        val sender = FakePhotoSender()
        val vm = published(FakeWhoIsIt("adult1"), sender)
        sender.states.value = BackgroundSendState.Failed(BackgroundSendFailure.Refused)
        val editing = vm.uiState.value as WhoIsItEditUiState.Editing
        assertEquals(WhoIsItSaveFailure.Failed, editing.failure)
        assertFalse(editing.sending)
    }

    @Test
    fun `a photo not read is not « introuvable », and « Réessayer » reads it again`() = runTest {
        var down = true
        val fake = FakeWhoIsIt("adult1")
        val repo = object : WhoIsItRepository by fake {
            override fun observeLatest(count: Int): Flow<List<WhoIsItPost>> = if (down) flow { throw IOException("down") } else fake.observeLatest(count)
            override fun observePost(id: String): Flow<WhoIsItPost?> = flow { if (down) throw IOException("down") else emitAll(fake.observePost(id)) }
        }
        val list = WhoIsItListViewModel(repo)
        val post = WhoIsItPostViewModel(repo, "adult1", "Camille", "w1", isOwner = false, clock = { NOW })
        val gone = WhoIsItPostViewModel(fake, "adult1", "Camille", "removed", isOwner = false, clock = { NOW })
        listOf(list.uiState, post.uiState, gone.uiState).forEach { state ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.collect {} }
        }
        assertEquals(WhoIsItListUiState.Error, list.uiState.value)
        assertEquals(WhoIsItPostUiState.Error, post.uiState.value)
        assertEquals(WhoIsItPostUiState.Missing, gone.uiState.value)

        down = false
        list.retry()
        post.retry()
        assertTrue(list.uiState.value is WhoIsItListUiState.Ready)
        assertTrue(post.uiState.value is WhoIsItPostUiState.Ready)
    }
}
