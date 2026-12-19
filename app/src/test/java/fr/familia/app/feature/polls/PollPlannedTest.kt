package fr.familia.app.feature.polls

import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Poll
import fr.familia.app.feature.polls.detail.leaderDayLabel
import fr.familia.app.feature.polls.edit.plannedText
import fr.familia.app.feature.polls.edit.shortDayLabel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** What the Planning holds under each proposed date (récit 127), and the labels of the poll pages. */
class PollPlannedTest {

    private val sat = LocalDate.of(2026, 12, 19)
    private val sun = LocalDate.of(2026, 12, 20)

    private fun event(id: String, title: String, day: LocalDate, time: LocalTime?, target: EventTarget = EventTarget.ForFamily) =
        Event(id, title, day, time, place = null, note = null, target = target, authorId = "ines", authorName = "Inès")

    @Test
    fun `each day keeps its events by hour, a day-long one first, and a free day is empty`() {
        val events = listOf(
            event("1", "Judo de Noé", sun, LocalTime.of(10, 0)),
            event("2", "Marché", sun, null),
            event("3", "Plus tard", LocalDate.of(2026, 12, 21), null),
        )
        val planned = plannedByDay(events, listOf(sat, sun, sun), meId = "me")
        assertEquals(listOf(sat, sun), planned.keys.toList())
        assertEquals(emptyList<String>(), planned.getValue(sat).map { it.title })
        assertEquals(listOf("Marché", "Judo de Noé"), planned.getValue(sun).map { it.title })
    }

    @Test
    fun `someone else's own event stays private, mine shows`() {
        val events = listOf(
            event("1", "Dentiste", sun, LocalTime.of(9, 0), EventTarget.ForSelf("jules")),
            event("2", "Coiffeur", sun, LocalTime.of(11, 0), EventTarget.ForSelf("me")),
        )
        assertEquals(listOf("Coiffeur"), plannedByDay(events, listOf(sun), meId = "me").getValue(sun).map { it.title })
    }

    @Test
    fun `the line under a date says free, or the first event with its hour and how many more`() {
        assertEquals("✓ Rien de prévu", plannedText(emptyList(), "Rien de prévu"))
        assertEquals("⚠ Judo de Noé · 10\u00A0h", plannedText(listOf(event("1", "Judo de Noé", sun, LocalTime.of(10, 0))), "x"))
        assertEquals(
            "⚠ Réveillon · 20\u00A0h\u00A030 +1",
            plannedText(listOf(event("1", "Réveillon", sun, LocalTime.of(20, 30)), event("2", "Messe", sun, LocalTime.of(23, 0))), "x"),
        )
    }

    @Test
    fun `the short day of a date and the day of the choose button`() {
        assertEquals("Sam.\u00A019\u00A0déc.", shortDayLabel(sat))
        val poll = Poll(
            id = "p", kind = Poll.Kind.Date, question = "Quand ?", options = listOf("2026-12-19 12:30", "2026-12-20"),
            multiple = false, askedIds = emptyList(), viewerIds = emptyList(), eventId = null, closesAt = null,
            closed = false, chosen = null, createdEventId = null, authorId = "ines", authorName = "Inès", createdAt = null,
        )
        assertEquals("sam. 19", leaderDayLabel(poll, 0))
        assertEquals("dim. 20", leaderDayLabel(poll, 1))
    }
}
