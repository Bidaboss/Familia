package fr.familia.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** La story du jour (récit 142): what a participant adds or removes, as the rules allow. */
class TripStoriesTest {
    private val lou = StoryEntry("Lou", listOf("lou_1", "lou_2"), listOf(StoryVideo("v1", null, 30)))

    @Test
    fun `the first one creates their entry, the next ones add theirs`() {
        val first = TripStories.withAdded(emptyMap(), "lou", "Lou", listOf("lou_1", "lou_2"), listOf(StoryVideo("v1", null, 30)))
        assertEquals(mapOf("lou" to lou), first)
        val both = TripStories.withAdded(first!!, "sam", "Sam", listOf("sam_1"), emptyList())!!
        assertEquals(listOf("lou", "sam"), both.keys.toList())
        assertEquals(listOf("sam_1"), both.getValue("sam").photoIds)
    }

    @Test
    fun `a photo already there is not added twice, and nothing new adds nothing`() {
        val again = TripStories.withAdded(mapOf("lou" to lou), "lou", "Lou", listOf("lou_2", "lou_3", "lou_3"), emptyList())!!
        assertEquals(listOf("lou_1", "lou_2", "lou_3"), again.getValue("lou").photoIds)
        assertNull(TripStories.withAdded(mapOf("lou" to lou), "lou", "Lou", listOf("lou_1"), listOf(StoryVideo("v1", null, 30))))
    }

    @Test
    fun `never more than 10 elements nor 2 videos for the whole story`() {
        val nine = TripStories.withAdded(mapOf("lou" to lou), "sam", "Sam", (1..7).map { "sam_$it" }, emptyList())!!
        assertEquals(10, nine.values.sumOf { it.size })
        assertNull(TripStories.withAdded(nine, "noe", "Noé", listOf("noe_1"), emptyList()))
        assertNull(TripStories.withAdded(mapOf("lou" to lou), "sam", "Sam", emptyList(), listOf(StoryVideo("a", null, 10), StoryVideo("b", null, 10))))
        assertEquals(1, TripStories.room(TripStory(LocalDate.of(2027, 7, 12), "lou", "Lou", "", mapOf("lou" to lou, "sam" to StoryEntry("Sam", (1..6).map { "sam_$it" }, emptyList())), null)))
        assertEquals(10, TripStories.room(null))
    }

    @Test
    fun `each removes their own, an entry left empty goes`() {
        val two = mapOf("lou" to lou, "sam" to StoryEntry("Sam", listOf("sam_1"), emptyList()))
        val less = TripStories.withRemoved(two, "lou", setOf("lou_1"), setOf("v1"))
        assertEquals(listOf("lou_2"), less.getValue("lou").photoIds)
        assertEquals(emptyList<StoryVideo>(), less.getValue("lou").videos)
        assertEquals(listOf("lou"), TripStories.withRemoved(two, "sam", setOf("sam_1"), emptySet()).keys.toList())
        assertEquals(two, TripStories.withRemoved(two, "max", setOf("max_1"), emptySet()))
    }

    @Test
    fun `what is written reads back the same`() {
        val entries = mapOf("lou" to lou, "sam" to StoryEntry("Sam", listOf("sam_1"), emptyList()))
        assertEquals(entries, TripStories.decode(TripStories.encode(entries)))
        assertEquals(emptyMap<String, StoryEntry>(), TripStories.decode("nope"))
    }

    @Test
    fun `its files and its thread`() {
        assertEquals("trips/t1/stories/lou/v1.mp4", TripStories.videoPath("t1", "lou", "v1"))
        assertEquals("trips/t1/stories/lou/v1-thumb.jpg", TripStories.thumbnailPath("t1", "lou", "v1"))
        assertEquals("story:t1:2027-07-12", TripStories.threadId("t1", LocalDate.of(2027, 7, 12)))
    }
}
