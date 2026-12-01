package fr.familia.app.feature.defis

import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.defiMembers
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.FeedTag
import fr.familia.app.feature.feed.ofMonthName
import fr.familia.app.feature.feed.postTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The défi of the month (récit 35 ter): days left, who counts, the label of the ticket. Fictional family. */
class MonthDefiTest {

    private val december = YearMonth.of(2026, 12)
    private val defi = MonthDefi(december, DefiDraft("🎄", "Le mois de Noël", button = "Partager"), participantIds = setOf("adult1", "kid2"))

    @Test
    fun `the days left count today, and none once the month is over`() {
        assertEquals(31, defi.daysLeft(LocalDate.of(2026, 12, 1)))
        assertEquals(21, defi.daysLeft(LocalDate.of(2026, 12, 11)))
        assertEquals(1, defi.daysLeft(LocalDate.of(2026, 12, 31)))
        assertEquals(0, defi.daysLeft(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `only the members with the app count, a child without it never`() {
        val members = defiMembers(TestFamily.family)
        assertFalse(members.any { it.id == "kid2" })
        assertEquals(1, defi.took(members))
    }

    @Test
    fun `new the first three days, then the défi of its month`() {
        assertTrue(defi.isNew(LocalDate.of(2026, 12, 3)))
        assertFalse(defi.isNew(LocalDate.of(2026, 12, 4)))
        assertEquals("de décembre", ofMonthName(december))
        assertEquals("d'avril", ofMonthName(YearMonth.of(2027, 4)))
        assertEquals("d'août", ofMonthName(YearMonth.of(2027, 8)))
    }

    @Test
    fun `a publication shared for the défi is labelled Défi, before its photos`() {
        assertEquals(FeedTag.Defi, postTag(GazettePost("p1", "adult1", "A", "Sapin", photoIds = listOf("x"), defi = "2026-12")))
        assertEquals(FeedTag.Photos, postTag(GazettePost("p2", "adult1", "A", "Sapin", photoIds = listOf("x"))))
    }
}
