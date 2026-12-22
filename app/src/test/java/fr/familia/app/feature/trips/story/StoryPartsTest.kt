package fr.familia.app.feature.trips.story

import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.TripStory
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StoryPartsTest {
    private val day = LocalDate.of(2027, 4, 13)
    private val story = TripStory(
        day, "a", "Camille", "",
        entries = mapOf("a" to StoryEntry("Camille", listOf("a_1", "a_2"), emptyList()), "b" to StoryEntry("Inès", listOf("b_1"), emptyList())),
        createdAt = null,
    )

    @Test
    fun `my photo taken out leaves the screen at once, the ones of the others stay`() {
        val shown = withoutParts(story, "a", listOf(StoryPart(day, setOf("a_1"), emptySet())))
        assertEquals(listOf("a_2"), shown.entries["a"]?.photoIds)
        assertEquals(listOf("b_1"), shown.entries["b"]?.photoIds)
    }

    @Test
    fun `the story of another day does not change`() {
        assertSame(story, withoutParts(story, "a", listOf(StoryPart(day.plusDays(1), setOf("a_1"), emptySet()))))
    }
}
