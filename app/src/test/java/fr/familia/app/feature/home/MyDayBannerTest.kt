package fr.familia.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** The banner « Ma journée » at the top of the gazette (piste B, 29/11). */
class MyDayBannerTest {
    private val today = LocalDate.of(2026, 11, 29)
    private fun item(what: String) = DayItem(LocalTime.NOON, what, null, what, DayTone.Organise, DayOpen.Event(what))

    @Test
    fun `the thing of the day is the first of today`() {
        val days = listOf(HomeDay(today, listOf(item("judo"), item("piano"))), HomeDay(today.plusDays(1), listOf(item("repas"))))
        assertEquals(today to item("judo"), nextOfTheDay(days, today))
    }

    @Test
    fun `a calm today gives the first of the next days`() {
        val days = listOf(HomeDay(today, emptyList()), HomeDay(today.plusDays(2), listOf(item("repas"))), HomeDay(today.plusDays(1), listOf(item("judo"))))
        assertEquals(today.plusDays(1) to item("judo"), nextOfTheDay(days, today))
    }

    @Test
    fun `nothing in the week gives nothing`() {
        assertNull(nextOfTheDay(listOf(HomeDay(today, emptyList())), today))
    }

    @Test
    fun `the banner is folded by default and stays as it was left until the next day`() {
        assertFalse(bannerOpen(null, false, today))
        assertTrue(bannerOpen(today.toEpochDay(), true, today))
        assertFalse(bannerOpen(today.toEpochDay(), false, today))
        assertFalse(bannerOpen(today.minusDays(1).toEpochDay(), true, today))
    }

    @Test
    fun `the banner stays folded while nothing waits, unless touched or a rejoins-moi is there`() {
        assertTrue(bannerShown(saved = true, waiting = 2, joinMe = false, touched = false))
        assertFalse(bannerShown(saved = true, waiting = 0, joinMe = false, touched = false))
        assertTrue(bannerShown(saved = true, waiting = 0, joinMe = true, touched = false))
        assertTrue(bannerShown(saved = true, waiting = 0, joinMe = false, touched = true))
        assertFalse(bannerShown(saved = false, waiting = 3, joinMe = false, touched = false))
    }
}
