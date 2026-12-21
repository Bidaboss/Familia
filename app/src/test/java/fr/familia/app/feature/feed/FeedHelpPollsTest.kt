package fr.familia.app.feature.feed

import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.HelpAsk
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** « Demander un coup de main » dans la gazette (récit 129 bis). */
class FeedHelpPollsTest {
    private val now: Instant = Instant.parse("2026-11-30T15:00:00Z")
    private val since: Instant = Instant.parse("2026-11-16T15:00:00Z")

    private fun poll(
        id: String,
        kind: Poll.Kind = Poll.Kind.Help,
        createdAt: Instant? = now.minusSeconds(3_600),
        closed: Boolean = false,
    ) = Poll(
        id = id, kind = kind, question = "Qui peut aider ?", options = listOf("2026-12-04 19:00"), multiple = false,
        askedIds = listOf("a", "b", "c"), viewerIds = listOf("a", "b", "c"), eventId = null, closesAt = null,
        closed = closed, chosen = null, createdEventId = null, authorId = "a", authorName = "Alix", createdAt = createdAt,
        help = HelpAsk(wanted = 2),
    )

    @Test
    fun `the polls of the window only, newest first`() {
        val list = listOf(
            poll("old", createdAt = since.minusSeconds(60)),
            poll("unsent", createdAt = null),
            poll("h1", createdAt = now.minusSeconds(7_200)),
            poll("h2"),
        )
        assertEquals(listOf("h2", "h1"), pollsForFeed(list, since, 10).map { it.id })
        assertEquals(listOf("h2"), pollsForFeed(list, since, 1).map { it.id })
    }

    @Test
    fun `a date poll and a free poll have their tile too (bug du 17-12)`() {
        val list = listOf(
            poll("date", kind = Poll.Kind.Date, createdAt = now.minusSeconds(60)),
            poll("choice", kind = Poll.Kind.Choice, createdAt = now.minusSeconds(120)),
            poll("help", createdAt = now.minusSeconds(180)),
        )
        assertEquals(listOf("date", "choice", "help"), pollsForFeed(list, since, 10).map { it.id })
    }

    @Test
    fun `the tile of a poll takes an answer only of who is asked, while it is open`() {
        val date = poll("d", kind = Poll.Kind.Date)
        assertTrue(pollCanAnswer(date, "b", now, readOnly = false))
        assertFalse(pollCanAnswer(date, "z", now, readOnly = false))
        assertFalse(pollCanAnswer(date, "b", now, readOnly = true))
        assertFalse(pollCanAnswer(poll("c", kind = Poll.Kind.Date, closed = true), "b", now, readOnly = false))
    }

    @Test
    fun `a touch on a free answer replaces mine, or ticks it when several are allowed`() {
        val one = poll("c", kind = Poll.Kind.Choice).copy(options = listOf("Punch", "Kir"))
        assertEquals(listOf(1), choiceVoteAfterTap(one, null, 1, "b")?.choices)
        val mine = PollVote("b", choices = listOf(0), votedBy = "b")
        assertEquals(listOf(1), choiceVoteAfterTap(one, mine, 1, "b")?.choices)
        assertNull(choiceVoteAfterTap(one, mine, 0, "b"))
        val several = one.copy(multiple = true)
        assertEquals(listOf(0, 1), choiceVoteAfterTap(several, mine, 1, "b")?.choices)
        assertNull(choiceVoteAfterTap(several, mine, 0, "b"))
        assertEquals("b", choiceVoteAfterTap(several, mine, 1, "b")?.votedBy)
    }

    @Test
    fun `a date poll leaves once each date has its answer`() {
        val date = poll("d", kind = Poll.Kind.Date).copy(options = listOf("2026-12-19", "2026-12-20 12:00"))
        val first = dateAnswersAfterTap(date, null, emptyMap(), 0, DateAnswer.Yes)
        assertEquals(listOf(DateAnswer.Yes, null), first)
        assertNull(dateVoteOf(first, "b"))
        val both = dateAnswersAfterTap(date, null, mapOf(0 to DateAnswer.Yes), 1, DateAnswer.Maybe)
        assertEquals(listOf(DateAnswer.Yes, DateAnswer.Maybe), dateVoteOf(both, "b")?.answers)
        // Already answered: one touch changes one date and leaves at once.
        val mine = PollVote("b", listOf(DateAnswer.Yes, DateAnswer.Yes), votedBy = "b")
        assertEquals(listOf(DateAnswer.No, DateAnswer.Yes), dateVoteOf(dateAnswersAfterTap(date, mine, emptyMap(), 0, DateAnswer.No), "b")?.answers)
    }

    @Test
    fun `the three dots of a poll, for its author or the admin only`() {
        val open = poll("d", kind = Poll.Kind.Date)
        assertEquals(PollMenuActions(modify = true, close = true, delete = true), pollMenuActions(open, canManage = true, now))
        assertFalse(pollMenuActions(open, canManage = false, now).any)
        assertEquals(PollMenuActions(modify = false, close = false, delete = true), pollMenuActions(poll("c", kind = Poll.Kind.Date, closed = true), canManage = true, now))
        assertFalse(pollMenuActions(open.copy(chosen = 0), canManage = true, now).modify)
    }

    @Test
    fun `answered counts those asked once`() {
        val date = poll("d", kind = Poll.Kind.Date)
        val votes = listOf(
            PollVote("b", listOf(DateAnswer.Yes), votedBy = "b"),
            PollVote("c", listOf(DateAnswer.No), votedBy = "a"),
            PollVote("gone", listOf(DateAnswer.No), votedBy = "gone"),
        )
        assertEquals(2, pollAnswered(date, votes))
    }

    @Test
    fun `the author and who is not asked never answer from the card`() {
        assertEquals(HelpPollAction.None, helpPollAction(poll("h"), emptyList(), "a", now, readOnly = false))
        assertEquals(HelpPollAction.None, helpPollAction(poll("h"), emptyList(), "z", now, readOnly = false))
        assertEquals(HelpPollAction.None, helpPollAction(poll("h"), emptyList(), "b", now, readOnly = true))
    }

    @Test
    fun `an open coup de main asks, a yes says so, a closed one asks nothing more`() {
        val yes = PollVote("b", listOf(DateAnswer.Yes), votedBy = "b")
        val no = PollVote("b", listOf(DateAnswer.No), votedBy = "b")
        assertEquals(HelpPollAction.Answer, helpPollAction(poll("h"), emptyList(), "b", now, readOnly = false))
        assertEquals(HelpPollAction.Answer, helpPollAction(poll("h"), listOf(no), "b", now, readOnly = false))
        assertEquals(HelpPollAction.SaidYes, helpPollAction(poll("h"), listOf(yes), "b", now, readOnly = false))
        assertEquals(HelpPollAction.SaidYes, helpPollAction(poll("h", closed = true), listOf(yes), "b", now, readOnly = false))
        assertEquals(HelpPollAction.None, helpPollAction(poll("h", closed = true), emptyList(), "b", now, readOnly = false))
    }

    @Test
    fun `the track of a coup de main, open to answer or change, inactive once complete, hidden otherwise`() {
        val yes = PollVote("b", listOf(DateAnswer.Yes), votedBy = "b")
        val no = PollVote("b", listOf(DateAnswer.No), votedBy = "b")
        assertEquals(HelpTrack(null, enabled = true), helpTrack(poll("h"), emptyList(), "b", now, readOnly = false))
        assertEquals(HelpTrack(DateAnswer.Yes, enabled = true), helpTrack(poll("h"), listOf(yes), "b", now, readOnly = false))
        assertEquals(HelpTrack(DateAnswer.No, enabled = true), helpTrack(poll("h"), listOf(no), "b", now, readOnly = false))
        val complete = poll("h", closed = true).copy(chosen = 0)
        assertEquals(HelpTrack(DateAnswer.Yes, enabled = false), helpTrack(complete, listOf(yes), "b", now, readOnly = false))
        assertEquals(HelpTrack(DateAnswer.No, enabled = false), helpTrack(complete, listOf(no), "b", now, readOnly = false))
        // Complete without my answer: no track; the author never has one.
        assertNull(helpTrack(complete, emptyList(), "b", now, readOnly = false))
        assertNull(helpTrack(poll("h"), emptyList(), "a", now, readOnly = false))
        assertNull(helpTrack(poll("h"), listOf(yes), "b", now, readOnly = true))
    }
}
