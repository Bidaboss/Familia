package fr.familia.app.feature.feed

import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.HelpStatus
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.model.Reaction
import fr.familia.app.core.model.WeeklyQuestion
import fr.familia.app.core.model.WeeklyAnswer
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.goodnews.goodNews
import fr.familia.app.feature.helprequests.helpRequest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** The cards of the fil coups de main (récit 67): bonnes nouvelles, coups de main, question. */
class FeedCardsTest {
    private val since: Instant = Instant.parse("2026-11-07T16:00:00Z")

    @Test
    fun `the good news of the window, without those I hid nor the birthdays of Familia`() {
        val recent = goodNews("n1", TestFamily.adult, daysAgo = 1)
        val old = goodNews("n2", TestFamily.adult, daysAgo = 20)
        val hidden = goodNews("n3", TestFamily.otherAdult, forMemberId = "kid1", daysAgo = 2).copy(hiddenByIds = listOf("kid1"))
        val birthday = goodNews("n4", TestFamily.admin, daysAgo = 0).copy(birthdayOf = "kid2")
        val shown = goodNewsForFeed(listOf(recent, old, hidden, birthday), "kid1", since)
        assertEquals(listOf("n1"), shown.map { it.id })
        assertEquals(listOf("n1", "n3"), goodNewsForFeed(listOf(recent, hidden), "adult1", since).map { it.id })
    }

    @Test
    fun `a compact card shows the reactions given, a heart when there is none`() {
        val news = goodNews("n1", TestFamily.adult).copy(
            reactions = mapOf("a" to Reaction.Clap, "b" to Reaction.Heart, "c" to Reaction.Clap),
        )
        assertEquals(listOf(Reaction.Heart to 1, Reaction.Clap to 2), feedReactions(news))
        assertEquals(listOf(Reaction.Heart to 0), feedReactions(goodNews("n2", TestFamily.adult)))
    }

    @Test
    fun `the coups de main of the window, newest first, never a cancelled one`() {
        val open = helpRequest("h1", TestFamily.adult, listOf("adult2")).copy(createdAt = Instant.parse("2026-11-18T08:00:00Z"))
        val taken = helpRequest("h2", TestFamily.adult, listOf("adult2"), status = HelpStatus.Taken, volunteer = TestFamily.otherAdult)
            .copy(createdAt = Instant.parse("2026-11-19T08:00:00Z"))
        val cancelled = open.copy(id = "h3", status = HelpStatus.Cancelled)
        val old = open.copy(id = "h4", createdAt = Instant.parse("2026-11-01T08:00:00Z"))
        val unsent = open.copy(id = "h5", createdAt = null)
        assertEquals(listOf("h2", "h1"), helpForFeed(listOf(open, taken, cancelled, old, unsent), since, 10).map { it.id })
        assertEquals(listOf("h2"), helpForFeed(listOf(open, taken), since, 1).map { it.id })
    }

    @Test
    fun `a coup de main whose day is past leaves the gazette, Entraide being gone (récit 129 bis)`() {
        val base = helpRequest("h1", TestFamily.adult, listOf("adult2")).copy(createdAt = Instant.parse("2026-11-18T08:00:00Z"))
        val past = base.copy(id = "past", date = java.time.LocalDate.of(2026, 11, 22))
        val today = base.copy(id = "today", date = java.time.LocalDate.of(2026, 11, 23))
        val later = base.copy(id = "later", date = java.time.LocalDate.of(2026, 11, 30))
        // 23/11 at 0 h 30 in Paris is still 22/11 in UTC: the day of the family counts.
        val now = Instant.parse("2026-11-22T23:30:00Z")
        assertEquals(setOf("today", "later"), helpForFeed(listOf(past, today, later), since, 10, now).map { it.id }.toSet())
        assertEquals(3, helpForFeed(listOf(past, today, later), since, 10).size)
    }

    @Test
    fun `the questions published in the window`() {
        fun question(id: String, at: String) = WeeklyQuestion(id, "Ton plus beau souvenir ?", null, Instant.parse(at), Instant.parse(at).plusSeconds(172_800), 3)
        val shown = weeklyForFeed(listOf(question("2026-11-16", "2026-11-16T08:00:00Z"), question("2026-11-02", "2026-11-02T08:00:00Z")), since)
        assertEquals(listOf("2026-11-16"), shown.map { it.id })
    }

    @Test
    fun `the preview shows the latest real answer and never a pass`() {
        fun answer(id: String, text: String?, at: String?, skipped: Boolean = false) =
            WeeklyAnswer(id, "Prenom $id", text, skipped, at?.let { Instant.parse(it) })
        val preview = weeklyPreview(
            listOf(
                answer("a", "La mer", "2026-11-16T09:00:00Z"),
                answer("b", null, "2026-11-16T12:00:00Z", skipped = true),
                answer("c", "Le gratin", "2026-11-16T10:00:00Z"),
                answer("d", "  ", "2026-11-16T11:00:00Z"),
            ),
        )
        assertEquals(listOf("c", "a"), preview.answerers.map { it.memberId })
        assertEquals("c", preview.last?.memberId)
        assertEquals(null, weeklyPreview(emptyList()).last)
    }

    @Test
    fun `a publication says photos, a place or a word`() {
        val word = GazettePost("p1", "a", "Camille", "Bonjour")
        assertEquals(FeedTag.Post, postTag(word))
        assertEquals(FeedTag.Photos, postTag(word.copy(photoIds = listOf("x"), place = PostPlace("Annecy"))))
        assertEquals(FeedTag.Place, postTag(word.copy(place = PostPlace("Annecy"))))
    }
}
