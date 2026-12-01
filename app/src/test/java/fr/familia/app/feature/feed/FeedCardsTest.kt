package fr.familia.app.feature.feed

import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.model.Reaction
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.goodnews.goodNews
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
    fun `a publication says photos, a place or a word`() {
        val word = GazettePost("p1", "a", "Camille", "Bonjour")
        assertEquals(FeedTag.Post, postTag(word))
        assertEquals(FeedTag.Photos, postTag(word.copy(photoIds = listOf("x"), place = PostPlace("Annecy"))))
        assertEquals(FeedTag.Place, postTag(word.copy(place = PostPlace("Annecy"))))
    }
}
