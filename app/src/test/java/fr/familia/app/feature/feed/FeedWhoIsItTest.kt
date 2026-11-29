package fr.familia.app.feature.feed

import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItPost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** « Qui est-ce ? » dans la gazette (retour du 29/11) : une carte par photo posée dans la fenêtre. */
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
    fun `the comments open once I guessed, even with Je ne sais pas`() {
        val guesses = listOf(WhoIsItGuess("b", "Noé", "", null), WhoIsItGuess("c", "Inès", "Mamie", 1960))
        assertTrue(whoIsItAnswered(guesses, "b"))
        assertTrue(whoIsItAnswered(guesses, "c"))
        assertFalse(whoIsItAnswered(guesses, "d"))
        assertFalse(whoIsItAnswered(emptyList(), "b"))
    }
}
