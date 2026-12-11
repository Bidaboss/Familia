package fr.familia.app.core.calendar

import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.RsvpStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Récit 152: when the band « Ajouter à l'agenda » shows after an answer. */
class CalendarPromptTest {

    private class FakeStore(override var enabled: Boolean = true) : CalendarPromptStore {
        val offered = mutableSetOf<String>()
        override fun wasOffered(eventId: String) = eventId in offered
        override fun markOffered(eventId: String) {
            offered += eventId
        }
    }

    private val now = LocalDateTime.of(2026, 12, 11, 18, 0)

    private fun event(date: LocalDate = LocalDate.of(2026, 12, 19), time: LocalTime? = LocalTime.of(12, 30), id: String = "e1") =
        Event(id, "Repas de famille", date, time, null, null, EventTarget.ForFamily, "a", "Camille")

    private fun offer(
        status: RsvpStatus = RsvpStatus.Yes,
        forMe: Boolean = true,
        event: Event = event(),
        store: CalendarPromptStore = FakeStore(),
    ) = shouldOfferCalendar(status, forMe, event, now, store)

    @Test
    fun `my Je viens on an event to come offers the calendar`() {
        assertTrue(offer())
    }

    @Test
    fun `neither Peut-etre nor Je ne viens pas offers it`() {
        assertFalse(offer(status = RsvpStatus.Maybe))
        assertFalse(offer(status = RsvpStatus.No))
    }

    @Test
    fun `an answer given for a child does not offer it`() {
        assertFalse(offer(forMe = false))
    }

    @Test
    fun `a past event does not offer it`() {
        assertFalse(offer(event = event(date = LocalDate.of(2026, 12, 10))))
        // Today, but its hour is gone.
        assertFalse(offer(event = event(date = now.toLocalDate(), time = LocalTime.of(12, 0))))
    }

    @Test
    fun `later today or today without an hour still offers it`() {
        assertTrue(offer(event = event(date = now.toLocalDate(), time = LocalTime.of(20, 0))))
        assertTrue(offer(event = event(date = now.toLocalDate(), time = null)))
    }

    @Test
    fun `once per event`() {
        val store = FakeStore()
        assertTrue(offer(store = store))
        store.markOffered("e1")
        assertFalse(offer(store = store))
        // Another event is still offered.
        assertTrue(offer(event = event(id = "e2"), store = store))
    }

    @Test
    fun `Ne plus proposer silences it for every event`() {
        val store = FakeStore(enabled = false)
        assertFalse(offer(store = store))
        assertFalse(offer(event = event(id = "e2"), store = store))
        store.enabled = true
        assertTrue(offer(store = store))
    }
}
