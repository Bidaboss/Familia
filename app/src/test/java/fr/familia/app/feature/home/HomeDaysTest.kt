package fr.familia.app.feature.home

import fr.familia.app.core.model.Birthday
import fr.familia.app.feature.events.TestFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HomeDaysTest {

    private val today = LocalDate.of(2026, 11, 17)
    private val me = TestFamily.adult

    @Test
    fun `seven days from today, empty ones included`() {
        val days = homeDays(today, emptyList(), emptyList())
        assertEquals(7, days.size)
        assertEquals(today, days.first().date)
        assertEquals(today.plusDays(6), days.last().date)
        assertTrue(days.all { it.items.isEmpty() })
    }

    @Test
    fun `a birthday first, then the events by hour, the ones without an hour last`() {
        val day = today.plusDays(1)
        val late = TestFamily.event("e1", me, date = day).copy(title = "Le judo de Lou", time = LocalTime.of(18, 0))
        val early = TestFamily.event("e2", me, date = day).copy(title = "Dentiste", time = LocalTime.of(9, 0))
        val noHour = TestFamily.event("e3", me, date = day).copy(title = "Repas de famille")
        val birthday = Birthday(TestFamily.otherAdult, day, 40)
        val items = homeDays(today, listOf(late, noHour, early), listOf(birthday))[1].items
        assertEquals(listOf("Adult2", "Dentiste", "Judo", "Repas"), items.map { it.word })
        assertEquals(listOf(DayTone.Party, DayTone.Organise, DayTone.Organise, DayTone.Party), items.map { it.tone })
    }

    @Test
    fun `one short word, without the small words`() {
        assertEquals("Repas", shortWord("Repas d'anniversaire de Sam"))
        assertEquals("Judo", shortWord("Le judo"))
        assertEquals("Quiz", shortWord("Quiz"))
        assertEquals("Anniversa", shortWord("L'anniversaire", max = 9))
        assertEquals("", shortWord("   "))
    }
}
