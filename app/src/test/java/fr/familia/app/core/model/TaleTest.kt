package fr.familia.app.core.model

import androidx.compose.runtime.Composable
import fr.familia.app.core.data.taleResultOf
import fr.familia.app.feature.feed.FeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.TaleOpenFeedCard
import fr.familia.app.feature.feed.mergeFeed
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

    @Test
    fun `a new sentence brings the story back to the top of the gazette`() {
        val post = card("post:p1", "2026-12-22T18:00:00Z")
        val begun = tale(count = 1).copy(updatedAt = Instant.parse("2026-12-20T09:00:00Z"))
        assertEquals(listOf("post:p1", "tale:t1"), gazette(begun, post))
        val next = begun.copy(count = 2, updatedAt = Instant.parse("2026-12-23T10:00:00Z"))
        assertEquals(listOf("tale:t1", "post:p1"), gazette(next, post))
    }

    @Test
    fun `an end written or a vote does not move the story, the opening of each time does`() {
        val ending = tale(count = 30).copy(
            status = TaleStatus.Ending,
            endingAt = Instant.parse("2026-12-23T10:00:00Z"),
            votingAt = Instant.parse("2026-12-24T08:00:00Z"),
            updatedAt = Instant.parse("2026-12-23T19:00:00Z"),
        )
        assertEquals(Instant.parse("2026-12-23T10:00:00Z"), TaleOpenFeedCard(ending, null, null).at)
        val voting = ending.copy(status = TaleStatus.Voting, updatedAt = Instant.parse("2026-12-24T19:00:00Z"))
        assertEquals(Instant.parse("2026-12-24T08:00:00Z"), TaleOpenFeedCard(voting, null, null).at)
    }

    @Test
    fun `a story without its last time stays on the day it began`() {
        assertEquals(Instant.parse("2026-12-20T09:00:00Z"), TaleOpenFeedCard(tale(), null, null).at)
    }

    private fun gazette(tale: Tale, other: FeedCard): List<String> =
        mergeFeed(listOf(listOf(other), listOf(TaleOpenFeedCard(tale, null, null)))).map { it.key }

    private fun card(key: String, at: String): FeedCard = object : FeedCard {
        override val key = key
        override val at = Instant.parse(at)
        override val authorId: String? = null

        @Composable
        override fun Content(context: FeedContext) = Unit
    }

    @Test
    fun `the countdown says 3, 2, then the last sentence, only while sentences are written`() {
        assertEquals(null, tale(count = 26).countdown)
        assertEquals(3, tale(count = 27).countdown)
        assertEquals(2, tale(count = 28).countdown)
        assertEquals(1, tale(count = 29).countdown)
        assertEquals(null, tale(count = 30).copy(status = TaleStatus.Ending).countdown)
        assertTrue(tale(count = 12).copy(warned = true).endsTomorrow)
        assertFalse(tale(count = 27).copy(warned = true).endsTomorrow)
        assertFalse(tale(count = 12).endsTomorrow)
    }

    @Test
    fun `the voices left are mine then each child, for the end then for the vote`() {
        val ending = tale(count = 30).copy(status = TaleStatus.Ending)
        assertEquals(listOf(null, "c"), taleVoicesLeft(ending, null, listOf("c")))
        val wrote = TaleMine(end = "Fin.", endKey = "k1")
        assertEquals(listOf("c"), taleVoicesLeft(ending, wrote, listOf("c")))
        assertEquals(emptyList<String?>(), taleVoicesLeft(ending, wrote.copy(kids = mapOf("c" to TaleVoice("Sa fin.", "k2"))), listOf("c")))
        val voting = ending.copy(status = TaleStatus.Voting)
        assertEquals(listOf(null), taleVoicesLeft(voting, wrote, emptyList()))
        assertEquals(emptyList<String?>(), taleVoicesLeft(voting, wrote.copy(vote = "k3"), emptyList()))
        assertEquals(emptyList<String?>(), taleVoicesLeft(tale(), null, listOf("c")))
    }

    @Test
    fun `each member reads the ends in an order of their own, always the same`() {
        val ends = (1..6).map { TaleBallotEnd("k$it", "Fin $it.") }
        val voting = tale(count = 30).copy(status = TaleStatus.Voting, ends = ends)
        val a = taleBallot(voting, "a")
        assertEquals(ends.toSet(), a.toSet())
        assertEquals(a, taleBallot(voting, "a"))
        assertTrue(listOf("b", "c", "d", "e").any { taleBallot(voting, it) != a })
    }

    @Test
    fun `the statuses of the server and what « mine » carries`() {
        assertEquals(TaleStatus.Voting, TaleStatus.of("voting"))
        assertEquals(null, TaleStatus.of("other"))
        val mine = fr.familia.app.core.data.taleMineOf(
            mapOf("lastAt" to 3L, "end" to "Fin.", "endKey" to "k1", "skippedVote" to true, "kids" to mapOf("c" to mapOf("end" to "Sa fin.", "vote" to "k9"))),
        )
        assertEquals(3, mine.lastAt)
        assertEquals(TaleVoice("Fin.", "k1", null), mine.voice(null))
        assertEquals(TaleVoice("Sa fin.", null, "k9"), mine.voice("c"))
        assertEquals(TaleVoice(), mine.voice("x"))
        assertTrue(mine.skippedVote)
        assertEquals(listOf(TaleBallotEnd("k1", "Une fin.")), fr.familia.app.core.data.taleBallotOf(listOf(mapOf("key" to "k1", "text" to "Une fin."), mapOf("text" to "sans clé"))))
    }

    @Test
    fun `a revealed end reads like a sentence, an empty one is dropped, the ends are counted`() {
        val end = fr.familia.app.core.data.taleEndOf(mapOf("text" to "Et ils rirent.", "authorId" to "c", "authorName" to "Jules", "byId" to "d", "byName" to "Inès"))
        assertEquals(TaleLine("Et ils rirent.", "c", "Jules", "d", "Inès"), end)
        assertEquals(null, fr.familia.app.core.data.taleEndOf(mapOf("text" to " ", "authorId" to "a")))
        val story = Tale("t", true, 3, "", null, null, end = end, otherEnds = listOf(TaleLine("Autre.", "a", "Camille")))
        assertEquals(2, story.endsTotal)
        assertEquals(0, story.copy(end = null, otherEnds = emptyList()).endsTotal)
    }
}
