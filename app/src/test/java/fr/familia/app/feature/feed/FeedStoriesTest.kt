package fr.familia.app.feature.feed

import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripStep
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** La story du jour dans la gazette (récit 142, lot 3). Fictional first names only. */
class FeedStoriesTest {
    private val start = LocalDate.of(2027, 4, 11)
    private val trip = Trip("t1", "Océan", start, start.plusDays(4), listOf("ines", "lou"), listOf("ines", "lou", "sam"), "ines", "Inès")

    private fun story(day: Int, at: String?, photos: List<String> = listOf("ines_1")) = TripStory(
        start.plusDays(day.toLong()), "ines", "Inès", "", mapOf("ines" to StoryEntry("Inès", photos, emptyList())).filterValues { it.size > 0 }, at?.let(Instant::parse),
    )

    @Test
    fun `one card per story created in the window, newest first, an empty one or one without server time waits`() {
        val stories = listOf(
            story(0, "2027-04-11T20:00:00Z"),
            story(1, "2027-04-12T20:00:00Z"),
            story(2, null),
            story(3, "2027-04-14T20:00:00Z", photos = emptyList()),
            story(4, "2027-03-01T20:00:00Z"),
        )
        val cards = storyCards(listOf(trip), listOf(stories), listOf(emptyList()), listOf(emptyList()), Instant.parse("2027-04-01T00:00:00Z"), 10)
        assertEquals(listOf("story:t1:2027-04-12", "story:t1:2027-04-11"), cards.map { it.key })
        assertEquals(2, cards.first().shown.dayNumber)
        assertEquals("ines", cards.first().authorId)
        assertEquals("story:t1:2027-04-12", cards.first().social.threadId)
    }

    @Test
    fun `the trips I follow, started, the most recent first`() {
        val later = trip.copy(id = "t2", startDate = start.plusDays(30), endDate = start.plusDays(32))
        val hidden = trip.copy(id = "t3", readerIds = listOf("ines"))
        val old = trip.copy(id = "t4", startDate = start.minusYears(1), endDate = start.minusYears(1).plusDays(2))
        val today = start.plusDays(3)
        assertEquals(listOf("t1"), feedStoryTrips(listOf(later, hidden, old, trip), "sam", today.minusDays(14), today).map { it.id })
        assertEquals(listOf("t1", "t3"), feedStoryTrips(listOf(hidden, trip), "ines", today.minusDays(14), today).map { it.id })
    }

    @Test
    fun `the place of the day is its first step, the sticker in capitals`() {
        val steps = listOf(
            TripStep("s1", StepType.Lodging, "Port-Bleu, Finistère, France", start.plusDays(2), null, start.plusDays(4), null, null),
        )
        assertEquals("Port-Bleu", storyPlace(trip, steps, start.plusDays(3)))
        assertEquals(null, storyPlace(trip, steps, start))
        assertEquals("JOUR 3 · PORT-BLEU", storySticker("Jour 3", "Port-Bleu"))
        assertEquals("JOUR 1", storySticker("Jour 1", null))
    }
}
