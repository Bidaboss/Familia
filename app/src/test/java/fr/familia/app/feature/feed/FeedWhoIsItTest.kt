package fr.familia.app.feature.feed

import fr.familia.app.core.model.WhoIsItPost
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** « Qui est-ce ? » dans la gazette (retour du 29/11, récit 131) : une carte par photo posée dans la fenêtre. */
class FeedWhoIsItTest {

    private val since = Instant.parse("2026-11-15T00:00:00Z")

    private fun post(id: String, at: Instant?) = WhoIsItPost(id, "a", "Camille", "", at)

    @Test
    fun `a photo posted in the window has its card`() {
        val list = listOf(post("w1", Instant.parse("2026-11-29T10:00:00Z")), post("w0", Instant.parse("2026-11-01T10:00:00Z")))
        assertEquals(listOf("w1"), whoIsItForFeed(list, since).map { it.id })
    }

    @Test
    fun `a photo just sent waits for its server time`() {
        assertEquals(emptyList<String>(), whoIsItForFeed(listOf(post("w2", null)), since).map { it.id })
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
