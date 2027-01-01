package fr.familia.app.feature.feed

import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.feature.whoisit.FakeWhoIsIt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** « Qui est-ce ? » dans la gazette (retour du 29/11, récit 131) : une carte par photo posée dans la fenêtre. */
class FeedWhoIsItTest {

    private val since = Instant.parse("2026-11-15T00:00:00Z")

    private val now = Instant.parse("2026-11-29T12:00:00Z")

    private fun post(id: String, at: Instant?) = WhoIsItPost(id, "a", "Camille", "", at)

    @Test
    fun `a photo posted in the window has its card`() {
        val list = listOf(post("w1", Instant.parse("2026-11-29T10:00:00Z")), post("w0", Instant.parse("2026-11-01T10:00:00Z")))
        assertEquals(listOf("w1"), whoIsItForFeed(list, since, now).map { it.post.id })
    }

    @Test
    fun `a photo just sent waits for its server time`() {
        assertEquals(emptyList<String>(), whoIsItForFeed(listOf(post("w2", null)), since, now).map { it.post.id })
    }

    @Test
    fun `its card comes back up at its reveal, on its date or early, and not before`() {
        val posted = Instant.parse("2026-11-20T10:00:00Z")
        val reveal = Instant.parse("2026-11-23T17:00:00Z")
        val p = post("w1", posted).copy(revealAt = reveal)
        assertEquals(posted, whoIsItFeedAt(p, reveal.minusSeconds(1)))
        assertEquals(reveal, whoIsItFeedAt(p, reveal))
        assertEquals(reveal, whoIsItFeedAt(p, now))
        // Before v2: no reveal, it stays where it was posted.
        assertEquals(posted, whoIsItFeedAt(post("old", posted), now))
    }

    @Test
    fun `a photo posted before the window is in it once revealed, with one card`() {
        val p = post("w1", Instant.parse("2026-11-01T10:00:00Z")).copy(revealAt = Instant.parse("2026-11-28T17:00:00Z"))
        assertEquals(emptyList<String>(), whoIsItForFeed(listOf(p), since, Instant.parse("2026-11-28T16:00:00Z")).map { it.key })
        assertEquals(listOf("whoisit:w1"), whoIsItForFeed(listOf(p), since, now).map { it.key })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `with the gazette open, the card comes back up at the time of the reveal`() = runTest {
        val posted = now.minusSeconds(3_600)
        val reveal = now.plusSeconds(3_600)
        val repo = FakeWhoIsIt("a")
        repo.posts.value = listOf(post("w1", posted).copy(revealAt = reveal))
        val seen = mutableListOf<List<Instant>>()
        backgroundScope.launch {
            WhoIsItFeedSource(repo) { now.plusMillis(testScheduler.currentTime) }.cards(FeedWindow(1, now)).collect { cards -> seen += cards.map { it.at } }
        }
        advanceTimeBy(3_000_000)
        assertEquals(listOf(listOf(posted)), seen)
        advanceTimeBy(700_000)
        assertEquals(listOf(listOf(posted), listOf(reveal)), seen)
    }

    @Test
    fun `its card keeps its thread with the photo`() {
        assertEquals("whoisit:w1", WhoIsItFeedCard(post("w1", since)).key)
    }

    @Test
    fun `its button guesses, then shows my answer, then every answer once revealed`() {
        val reveal = Instant.parse("2026-12-04T17:00:00Z")
        val before = Instant.parse("2026-12-01T12:00:00Z")
        val p = WhoIsItPost("w1", "a", "Camille", "", since, revealAt = reveal, guessers = listOf("b"))
        assertEquals(WhoIsItCardAction.Guess, whoIsItCardAction(p, "c", before))
        assertEquals(WhoIsItCardAction.Mine, whoIsItCardAction(p, "b", before))
        assertEquals(WhoIsItCardAction.Mine, whoIsItCardAction(p, "a", before))
        assertEquals(WhoIsItCardAction.See, whoIsItCardAction(p, "c", reveal))
        assertEquals(WhoIsItCardAction.See, whoIsItCardAction(post("old", since), "c", before))
    }

    @Test
    fun `its card counts who answered, never the author, and nothing before the first answer`() {
        assertEquals(0, whoIsItAnsweredCount(post("w0", since)))
        val p = WhoIsItPost("w1", "a", "Camille", "", since, guessers = listOf("b", "a", "c", "b"))
        assertEquals(2, whoIsItAnsweredCount(p))
    }
}
