package fr.familia.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhoIsItTest {

    @Test
    fun `a blank year means we do not know, a typed one must be a real year`() {
        assertEquals(null, parseWhoIsItYear("  ", 2026).getOrThrow())
        assertEquals(1962, parseWhoIsItYear(" 1962 ", 2026).getOrThrow())
        assertTrue(parseWhoIsItYear("1700", 2026).isFailure)
        assertTrue(parseWhoIsItYear("2030", 2026).isFailure)
        assertTrue(parseWhoIsItYear("années 60", 2026).isFailure)
    }

    @Test
    fun `the photo and its thumbnail live in the folder of the author`() {
        val post = WhoIsItPost("w1", "adult1", "Camille", "", null)
        assertEquals("whoIsIt/adult1/w1/photo.jpg", post.photoPath)
        assertEquals("whoIsIt/adult1/w1/photo-thumb.jpg", post.thumbPath)
    }

    private val paris = java.time.ZoneId.of("Europe/Paris")

    @Test
    fun `the reveal is at 18 h, in 3 days by default, next Sunday, or a day within 30 days`() {
        val tuesday = java.time.Instant.parse("2026-12-01T12:00:00Z")
        assertEquals(java.time.LocalDate.of(2026, 12, 4), whoIsItRevealDay(WhoIsItRevealChoice.InThreeDays, null, tuesday, paris))
        assertEquals(java.time.LocalDate.of(2026, 12, 6), whoIsItRevealDay(WhoIsItRevealChoice.NextSunday, null, tuesday, paris))
        assertEquals(null, whoIsItRevealDay(WhoIsItRevealChoice.OnDate, null, tuesday, paris))
        assertEquals(null, whoIsItRevealDay(WhoIsItRevealChoice.OnDate, java.time.LocalDate.of(2027, 1, 1), tuesday, paris))
        assertEquals(java.time.Instant.parse("2026-12-04T17:00:00Z"), whoIsItRevealAt(java.time.LocalDate.of(2026, 12, 4), paris))
        // Before 18 h today counts; after, tomorrow is the first day.
        assertEquals(java.time.LocalDate.of(2026, 12, 1), whoIsItRevealDays(tuesday, paris).start)
        assertEquals(java.time.LocalDate.of(2026, 12, 2), whoIsItRevealDays(java.time.Instant.parse("2026-12-01T18:00:00Z"), paris).start)
        assertEquals(java.time.LocalDate.of(2026, 12, 31), whoIsItRevealDays(tuesday, paris).endInclusive)
        // On a Sunday, the next one.
        assertEquals(java.time.LocalDate.of(2026, 12, 13), nextSunday(java.time.LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun `revealed without a date or once it passed, and the days left by the calendar`() {
        val reveal = java.time.Instant.parse("2026-12-04T17:00:00Z")
        val post = WhoIsItPost("w1", "a", "Camille", "", null, revealAt = reveal)
        assertTrue(!post.isRevealed(java.time.Instant.parse("2026-12-04T16:59:00Z")))
        assertTrue(post.isRevealed(reveal))
        assertTrue(WhoIsItPost("w0", "a", "Camille", "", null).isRevealed(reveal))
        assertEquals(3L, whoIsItDaysLeft(reveal, java.time.Instant.parse("2026-12-01T22:30:00Z"), paris))
        assertEquals(0L, whoIsItDaysLeft(reveal, java.time.Instant.parse("2026-12-04T08:00:00Z"), paris))
    }

    @Test
    fun `soft badges, never a score`() {
        val answer = WhoIsItAnswer("Mamie Jeanne et Papi Louis", 1961)
        assertEquals(setOf(WhoIsItBadge.Found, WhoIsItBadge.GoodYear), whoIsItBadges(WhoIsItGuess("b", "Inès", "mamie jeanne", 1961), answer))
        assertEquals(setOf(WhoIsItBadge.Found), whoIsItBadges(WhoIsItGuess("b", "Inès", "Papi Louis", 1958), answer))
        assertEquals(emptySet<WhoIsItBadge>(), whoIsItBadges(WhoIsItGuess("b", "Inès", "Tonton Paul", null), answer))
        assertEquals(setOf(WhoIsItBadge.DontKnow), whoIsItBadges(WhoIsItGuess("b", "Inès", "", null), answer))
        assertEquals(setOf(WhoIsItBadge.Found), whoIsItBadges(WhoIsItGuess("b", "Inès", "Hélène", null), WhoIsItAnswer("helene", null)))
    }
}
