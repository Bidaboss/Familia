package fr.familia.app.feature.feed

import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.HelpAsk
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import org.junit.Assert.assertEquals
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
    fun `the tile of a poll asks an answer only of who is asked and has not answered`() {
        val date = poll("d", kind = Poll.Kind.Date)
        val voted = PollVote("b", listOf(DateAnswer.Yes), votedBy = "b")
        assertEquals(PollFeedAction.Answer, pollFeedAction(date, emptyList(), "b", now, readOnly = false))
        assertEquals(PollFeedAction.See, pollFeedAction(date, listOf(voted), "b", now, readOnly = false))
        assertEquals(PollFeedAction.See, pollFeedAction(date, emptyList(), "z", now, readOnly = false))
        assertEquals(PollFeedAction.See, pollFeedAction(date, emptyList(), "b", now, readOnly = true))
        assertEquals(PollFeedAction.See, pollFeedAction(poll("c", kind = Poll.Kind.Date, closed = true), emptyList(), "b", now, readOnly = false))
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
}
