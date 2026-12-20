package fr.familia.app.core.model

import fr.familia.app.core.data.taleResultOf
import fr.familia.app.feature.feed.talesForFeed
import fr.familia.app.feature.tales.tale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TaleTest {

    @Test
    fun `the last author waits two sentences, the one before one, the others none`() {
        assertEquals(0, taleWait(5, null))
        assertEquals(2, taleWait(5, TaleMine(lastAt = 5)))
        assertEquals(1, taleWait(5, TaleMine(lastAt = 4)))
        assertEquals(0, taleWait(5, TaleMine(lastAt = 3)))
        assertEquals(0, taleWait(5, TaleMine(started = true)))
    }

    @Test
    fun `one reads the two last sentences, or the last one on a story of before`() {
        val before = Tale("t", false, 5, "Cinq.", null, null)
        assertEquals(listOf("Cinq."), before.shown)
        assertEquals(4, fr.familia.app.feature.tales.taleHiddenCount(before))
        val now = before.copy(recent = listOf("Quatre.", "Cinq."))
        assertEquals(listOf("Quatre.", "Cinq."), now.shown)
        assertEquals(3, fr.familia.app.feature.tales.taleHiddenCount(now))
        // Three kept by the server before the bookmark: the phone reads the two last ones.
        val old = before.copy(recent = listOf("Trois.", "Quatre.", "Cinq."))
        assertEquals(listOf("Quatre.", "Cinq."), old.shown)
        val begun = Tale("t", false, 1, "Un.", null, null, recent = listOf("Un."))
        assertEquals(0, fr.familia.app.feature.tales.taleHiddenCount(begun))
    }

    @Test
    fun `the bookmark shows from the third sentence, one secret then`() {
        val two = Tale("t", false, 2, "Deux.", null, null, recent = listOf("Un.", "Deux."))
        assertEquals(0, fr.familia.app.feature.tales.taleHiddenCount(two))
        val three = Tale("t", false, 3, "Trois.", null, null, recent = listOf("Deux.", "Trois."))
        assertEquals(1, fr.familia.app.feature.tales.taleHiddenCount(three))
    }

    @Test
    fun `a sentence loses its line breaks and its spaces around`() {
        assertEquals("Il était une fois un chat.", cleanTaleText("  Il était une fois\n\n un chat.  "))
        assertEquals("", cleanTaleText(" \n "))
    }

    @Test
    fun `the answer of the function becomes a result`() {
        assertEquals(TaleResult.Done("t9"), taleResultOf(mapOf("ok" to true, "taleId" to "t9")))
        assertEquals(TaleResult.Moved(6, "La suite."), taleResultOf(mapOf("ok" to false, "reason" to "moved", "count" to 6L, "last" to "La suite.")))
        assertEquals(TaleResult.Wait(1), taleResultOf(mapOf("ok" to false, "reason" to "wait", "missing" to 1)))
        assertEquals(TaleResult.Refused("open"), taleResultOf(mapOf("ok" to false, "reason" to "open")))
        assertEquals(TaleResult.Refused("unknown"), taleResultOf(null))
    }

    @Test
    fun `a parent writes for a child without the app of their own, never for one with the app`() {
        val parent = Member("p", "Inès", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
        val other = Member("o", "Théo", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
        val small = Member("c", "Jules", null, null, "h1", MemberProfile.ChildWithoutApp, false, listOf("p"), null)
        val teen = Member("t", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, listOf("p"), null)
        assertTrue(writesTaleFor(parent, small))
        assertFalse(writesTaleFor(parent, teen))
        assertFalse(writesTaleFor(other, small))
    }

    @Test
    fun `the gazette shows the story being written and the ones revealed in the window`() {
        val since = Instant.parse("2026-12-01T00:00:00Z")
        val open = tale("t3")
        val recent = tale("t2", revealed = true).copy(revealedAt = Instant.parse("2026-12-10T08:00:00Z"))
        val old = tale("t1", revealed = true, startedAt = Instant.parse("2026-11-01T09:00:00Z")).copy(revealedAt = Instant.parse("2026-11-08T08:00:00Z"))
        assertEquals(listOf("t3", "t2"), talesForFeed(listOf(open, recent, old), since).map { it.id })
    }
}
