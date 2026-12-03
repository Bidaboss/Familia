package fr.familia.app.feature.trips.story

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** La story du jour (récit 142, lot 3): what the card and the viewer show. Fictional first names only. */
class StoryElementsTest {
    private val start = LocalDate.of(2027, 4, 11)
    private val trip = Trip("t1", "Océan", start, start.plusDays(4), listOf("ines", "lou", "noe", "sam"), listOf("ines", "lou", "noe", "sam", "jules"), "ines", "Inès")
    private val day = start.plusDays(2)

    private fun photo(author: String, slot: Int, taken: String?, created: String = "2027-04-13T18:00:00Z") =
        AlbumPhoto("trips/t1", author, author, slot, Instant.parse(created), taken?.let(Instant::parse))

    private fun member(id: String, name: String) = Member(id, name, null, null, "h1", MemberProfile.Adult, isAdmin = false, parentIds = emptyList(), uid = null)

    private val story = TripStory(
        day = day,
        authorId = "ines",
        authorName = "Inès",
        caption = "Première baignade !",
        entries = mapOf(
            "ines" to StoryEntry("Inès", listOf("ines_1", "ines_2"), listOf(StoryVideo("v1", Instant.parse("2027-04-13T09:00:00Z"), 18))),
            "lou" to StoryEntry("Lou", listOf("lou_3"), emptyList()),
        ),
        createdAt = Instant.parse("2027-04-13T19:12:00Z"),
    )

    @Test
    fun `the elements go in the order they were taken, those without a moment last`() {
        val album = listOf(
            photo("ines", 1, "2027-04-13T15:00:00Z"),
            photo("ines", 2, null, created = "2027-04-13T08:00:00Z"),
            photo("lou", 3, "2027-04-13T07:00:00Z"),
        )
        val elements = StoryElements.of("t1", story, album)
        // ines_2 has no EXIF: its moment is when it was added (shotAt), 8 h.
        assertEquals(listOf("photo:lou_3", "photo:ines_2", "video:v1", "photo:ines_1"), elements.map { it.key })
        val video = elements[2] as StoryElement.Video
        assertEquals("trips/t1/stories/ines/v1.mp4", video.videoPath)
        assertEquals("trips/t1/stories/ines/v1-thumb.jpg", video.imagePath)
        assertEquals("trips/t1/lou/3.jpg", elements[0].imagePath)
    }

    @Test
    fun `a photo not read yet from the album still shows, after the others`() {
        val elements = StoryElements.of("t1", story, emptyList())
        assertEquals(listOf("video:v1", "photo:ines_1", "photo:ines_2", "photo:lou_3"), elements.map { it.key })
    }

    @Test
    fun `day 3, the key and the thread of the story`() {
        val shown = StoryElements.shown(trip, story, emptyList(), "  Port-Bleu ")
        assertEquals(3, shown.dayNumber)
        assertEquals("story:t1:2027-04-13", shown.key)
        assertEquals("story:t1:2027-04-13", shown.threadId)
        assertEquals("Port-Bleu", shown.place)
        assertEquals(listOf("ines", "lou"), shown.contributorIds)
        assertEquals(null, StoryElements.shown(trip, story, emptyList(), " ").place)
    }

    @Test
    fun `avec names every participant but the creator, even without photos, as the family knows them`() {
        val family = Family(emptyList(), listOf(member("ines", "Inès"), member("lou", "Lou"), member("noe", "Noé"), member("jules", "Jules")))
        // « sam » left the family: not named; « jules » follows without going: not named.
        assertEquals(listOf("lou", "noe"), StoryElements.companions(trip, "ines", family).map { it.id })
    }

    @Test
    fun `names in French`() {
        assertEquals("", StoryElements.names(emptyList()))
        assertEquals("Lou", StoryElements.names(listOf("Lou")))
        assertEquals("Lou et Noé", StoryElements.names(listOf("Lou", "Noé")))
        assertEquals("Inès, Lou et Noé", StoryElements.names(listOf("Inès", "Lou", "Noé")))
    }

    @Test
    fun `seen until it grows`() {
        assertEquals(false, StorySeen.isSeen(null, "k", 3))
        assertEquals(true, StorySeen.isSeen(mapOf("k" to 3), "k", 3))
        assertEquals(true, StorySeen.isSeen(mapOf("k" to 3), "k", 2))
        assertEquals(false, StorySeen.isSeen(mapOf("k" to 3), "k", 4))
    }
}
