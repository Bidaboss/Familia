package fr.familia.app.feature.trips.story.end

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.trips.photos.FILM_AI_MAX_PHOTOS
import fr.familia.app.feature.trips.photos.FilmAiOptions
import fr.familia.app.feature.trips.photos.TripFilmShot
import fr.familia.app.feature.trips.photos.filmAiExportPaths
import fr.familia.app.feature.trips.photos.filmAiPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** La fin du voyage (récit 142, écrans F et G). Fictional names only. */
class TripEndFilmTest {
    private fun day(d: Int) = LocalDate.of(2027, 7, d)
    private val trip = Trip("t", "Clairval", day(10), day(14), listOf("lou", "sam"), listOf("lou", "sam", "ines"), "lou", "Lou")
    private fun at(d: Int, h: Int) = Instant.parse("2027-07-${d.toString().padStart(2, '0')}T${h.toString().padStart(2, '0')}:00:00Z")
    private fun photo(author: String, slot: Int, taken: Instant?) = AlbumPhoto("trips/t", author, author, slot, taken, takenAt = taken)
    private fun story(d: Int, author: String, caption: String, entries: Map<String, StoryEntry>) = TripStory(day(d), author, author, caption, entries, null)

    private val photos = listOf(
        photo("lou", 1, at(11, 9)), photo("lou", 2, at(11, 15)), photo("sam", 1, at(11, 12)),
        photo("sam", 2, at(12, 10)),
    ).associateBy { it.id }
    private val stories = listOf(
        story(12, "sam", "", mapOf("sam" to StoryEntry("sam", listOf("sam_2"), listOf(StoryVideo("v1", at(12, 8), 30))))),
        story(
            11, "lou", "La plage, enfin",
            mapOf("lou" to StoryEntry("lou", listOf("lou_2", "lou_1", "gone_9"), emptyList()), "sam" to StoryEntry("sam", listOf("sam_1"), emptyList())),
        ),
    )

    @Test
    fun `the film shows from the day after the return`() {
        assertFalse(isTripOver(trip, day(14)))
        assertTrue(isTripOver(trip, day(15)))
    }

    @Test
    fun `the elements of a story come in the order they were taken, a photo gone left out`() {
        val elements = storyElements("t", stories[1], photos)
        assertEquals(listOf("lou_1", "sam_1", "lou_2"), elements.map { (it as StoryElement.Photo).photo.id })
        val withVideo = storyElements("t", stories[0], photos)
        assertEquals("trips/t/stories/sam/v1-thumb.jpg", (withVideo.first() as StoryElement.Video).thumbnailPath)
    }

    @Test
    fun `the film goes day by day, a card each, the images of the videos included`() {
        val plan = storyFilmPlan(trip, stories, photos)!!
        val shape = plan.shots.map {
            when (it) {
                is TripFilmShot.Title -> "J${it.number}"
                is TripFilmShot.Photo -> it.photo.id
                is TripFilmShot.Image -> "video"
            }
        }
        assertEquals(listOf("J2", "lou_1", "sam_1", "lou_2", "J3", "video", "sam_2"), shape)
        assertTrue(plan.shots.filterIsInstance<TripFilmShot.Title>().all { it.byDay })
        assertEquals(2, plan.storyCount())
        assertEquals(2.5, plan.secondsPerShot, 0.001)
        assertEquals("trips/t/lou/1-thumb.jpg", plan.coverPath())
    }

    @Test
    fun `a long trip stays under 1 min 40, a day keeps at least one element`() {
        val many = (1..60).associate { d ->
            val id = "lou_$d"
            id to photo("lou", d, at(11, 0).plusSeconds(d * 60L))
        }
        val long = (10..14).map { d -> story(d, "lou", "", mapOf("lou" to StoryEntry("lou", if (d == 13) listOf("lou_1") else many.keys.toList(), emptyList()))) }
        val plan = storyFilmPlan(trip, long, many)!!
        assertTrue(plan.seconds <= STORY_FILM_MAX_SECONDS + 0.001)
        assertEquals(5, plan.storyCount())
        assertTrue(plan.secondsPerShot >= 1.2)
    }

    @Test
    fun `no film under 2 elements`() {
        val one = listOf(story(11, "lou", "", mapOf("lou" to StoryEntry("lou", listOf("lou_1"), emptyList()))))
        assertNull(storyFilmPlan(trip, one, photos))
        assertNull(storyFilmPlan(trip, emptyList(), photos))
    }

    @Test
    fun `the creator publishes once the trip is over, once`() {
        assertTrue(canPublishEndFilm(trip, "lou", day(15), published = false))
        assertFalse(canPublishEndFilm(trip, "lou", day(14), published = false))
        assertFalse(canPublishEndFilm(trip, "sam", day(15), published = false))
        assertFalse(canPublishEndFilm(trip, "lou", day(15), published = true))
    }

    @Test
    fun `the faces of those who added, the first to share first`() {
        assertEquals(listOf("lou", "sam"), storyContributors(stories))
    }

    @Test
    fun `the prompt has one sequence per day, the caption for the word, the videos counted`() {
        val prompt = filmAiPrompt(storyAiSubject(trip, stories, photos), FilmAiOptions(voiceOver = true))
        val lines = prompt.lines()
        assertTrue(lines.first().endsWith("pour le voyage « Clairval »."))
        assertTrue(lines.contains("Musique : oui, adaptée au style. Voix off : oui, lue à partir des légendes."))
        assertTrue(lines.contains("Affiche les légendes en bas des photos."))
        assertTrue(lines.contains("Pour chaque vidéo, seule son image est jointe : utilise-la comme un plan fixe."))
        assertTrue(lines.contains("Ordre des séquences (une par journée) :"))
        assertTrue(lines.contains("1. Dim. 11\u00A0juillet : 3 photos — légende : « La plage, enfin »"))
        assertTrue(lines.contains("2. Lun. 12\u00A0juillet : 1 photo et 1 vidéo"))
        assertFalse(prompt.contains("Lou") || prompt.contains("Sam"))
    }

    @Test
    fun `at most 20 elements exported, the images of the videos counted, one a day at least`() {
        val many = (1..40).associate { n -> "lou_$n" to photo("lou", n, at(11, 0).plusSeconds(n * 60L)) }
        val days = (10..14).map { d ->
            val ids = if (d == 13) listOf("lou_1") else many.keys.toList()
            val videos = if (d == 12) listOf(StoryVideo("v$d", null, 20), StoryVideo("w$d", null, 20)) else emptyList()
            story(d, "lou", "", mapOf("lou" to StoryEntry("lou", ids, videos)))
        }
        val subject = storyAiSubject(trip, days, many)
        val paths = filmAiExportPaths(subject)
        assertTrue(paths.size <= FILM_AI_MAX_PHOTOS)
        assertTrue(paths.contains("trips/t/lou/1.jpg"))
        assertEquals(5, subject.sequences.size)
        subject.sequences.forEach { s -> assertTrue(s.paths.any { it in paths }) }
        // Under the cap, everything goes, the images of the videos too.
        val few = filmAiExportPaths(storyAiSubject(trip, stories, photos))
        assertEquals(listOf("trips/t/lou/1.jpg", "trips/t/sam/1.jpg", "trips/t/lou/2.jpg", "trips/t/sam/2.jpg", "trips/t/stories/sam/v1-thumb.jpg"), few)
    }
}
