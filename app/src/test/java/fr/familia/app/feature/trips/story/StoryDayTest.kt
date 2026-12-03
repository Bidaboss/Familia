package fr.familia.app.feature.trips.story

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** La story du jour (récit 142, lot 2): what the page and « Stories » compute. Fictional trip. */
class StoryDayTest {
    private val zone = ZoneOffset.UTC
    private val trip = Trip("t1", "Port-Joie", LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 14), listOf("lou", "sam"), listOf("lou", "sam", "ines"), "lou", "Lou")
    private val day = LocalDate.of(2027, 7, 12)

    private fun photo(author: String, slot: Int, added: String?, taken: String? = null) =
        AlbumPhoto("trips/t1", author, author, slot, added?.let(Instant::parse), taken?.let(Instant::parse))

    private fun story(day: LocalDate, vararg entries: Pair<String, StoryEntry>, author: String = entries.first().first) =
        TripStory(day, author, author, "", linkedMapOf(*entries), null)

    @Test
    fun `my photos of the day, in the order they were taken, one just sent included`() {
        val photos = listOf(
            photo("lou", 1, "2027-07-12T18:00:00Z", "2027-07-12T09:00:00Z"),
            photo("lou", 2, "2027-07-12T08:00:00Z", "2027-07-12T07:00:00Z"),
            photo("lou", 3, "2027-07-11T20:00:00Z"),
            photo("sam", 1, "2027-07-12T10:00:00Z"),
            photo("lou", 4, null),
        )
        assertEquals(listOf("lou_2", "lou_1", "lou_4"), StoryDay.myPhotosOf(photos, "lou", day, zone).map { it.id })
    }

    @Test
    fun `what is already in the story is not offered again`() {
        val mine = listOf(photo("lou", 1, "2027-07-12T08:00:00Z"), photo("lou", 2, "2027-07-12T09:00:00Z"))
        val today = story(day, "lou" to StoryEntry("Lou", listOf("lou_1"), emptyList()))
        assertEquals(listOf("lou_2"), StoryDay.offered(mine, today, "lou").map { it.id })
        assertEquals(2, StoryDay.offered(mine, null, "lou").size)
    }

    @Test
    fun `the orange dot for one who goes, while today waits for them`() {
        assertTrue(StoryDay.toComplete(trip, day, true, emptyList(), "lou"))
        val started = story(day, "sam" to StoryEntry("Sam", listOf("sam_1"), emptyList()))
        assertTrue(StoryDay.toComplete(trip, day, true, listOf(started), "lou"))
        assertFalse(StoryDay.toComplete(trip, day, true, listOf(started), "sam"))
        assertFalse(StoryDay.toComplete(trip, day, false, emptyList(), "ines"))
        assertFalse(StoryDay.toComplete(trip, LocalDate.of(2027, 7, 20), true, emptyList(), "lou"))
    }

    @Test
    fun `the orange dot to see, until this phone opened the story as it is`() {
        val other = story(day, "sam" to StoryEntry("Sam", listOf("sam_1", "sam_2"), emptyList()))
        assertTrue(StoryDay.toSee("t1", listOf(other), null, "lou"))
        assertFalse(StoryDay.toSee("t1", listOf(other), mapOf("story:t1:$day" to 2), "lou"))
        // Someone completed it since: to see again.
        assertTrue(StoryDay.toSee("t1", listOf(other), mapOf("story:t1:$day" to 1), "lou"))
        // Only mine: nothing to see.
        val mine = story(day, "lou" to StoryEntry("Lou", listOf("lou_1"), emptyList()))
        assertFalse(StoryDay.toSee("t1", listOf(mine), null, "lou"))
    }

    @Test
    fun `days to come greyed at the top, today, then the days with a story`() {
        val before = story(LocalDate.of(2027, 7, 10), "lou" to StoryEntry("Lou", listOf("lou_1"), emptyList()))
        val rows = StoryDay.rows(trip, day, listOf(before))
        assertEquals(listOf("2027-07-14", "2027-07-13", "2027-07-12", "2027-07-10"), rows.map { it.day.toString() })
        assertTrue(rows[0] is StoryDay.Row.Coming)
        assertTrue(rows[2] is StoryDay.Row.Today)
        assertTrue(rows[3] is StoryDay.Row.Past)
        assertEquals(3, StoryDay.daysBegun(trip, day))
        // After the trip: no « today », every story readable.
        val after = StoryDay.rows(trip, LocalDate.of(2027, 7, 20), listOf(before))
        assertEquals(listOf(StoryDay.Row.Past(before.day, before)), after)
        assertEquals(5, StoryDay.daysBegun(trip, LocalDate.of(2027, 7, 20)))
    }

    @Test
    fun `the cover is the first photo, else the first video, and the creator comes first`() {
        val withVideo = story(day, "sam" to StoryEntry("Sam", emptyList(), listOf(StoryVideo("v1", null, 12))), "lou" to StoryEntry("Lou", emptyList(), emptyList()), author = "lou")
        assertEquals("trips/t1/stories/sam/v1-thumb.jpg", StoryDay.coverPath("trips/t1", "t1", withVideo))
        val withPhoto = story(day, "lou" to StoryEntry("Lou", listOf("lou_3"), emptyList()))
        assertEquals("trips/t1/lou/3-thumb.jpg", StoryDay.coverPath("trips/t1", "t1", withPhoto))
        assertNull(StoryDay.thumbnailOf("trips/t1", "nope"))
        assertEquals(listOf("Lou", "Sam"), StoryDay.contributors(withVideo))
    }

    @Test
    fun `a video lasts 1 to 90 seconds for the rules, its id has letters and digits only`() {
        assertEquals(1, StoryDay.seconds(200))
        assertEquals(19, StoryDay.seconds(18_200))
        assertEquals(90, StoryDay.seconds(95_000))
        assertTrue(StoryDay.newVideoId().matches(Regex("^[A-Za-z0-9]{1,40}$")))
        assertEquals(3, StoryDay.dayNumber(trip, day))
    }
}
