package fr.familia.app.feature.feed.publish

import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** « 📅 Événement » of the sheet « Publier » (Albums v2, Q1): the events whose album may take the photos. */
class PostEventOffersTest {
    private val today = LocalDate.of(2026, 12, 1)

    private fun event(id: String, date: String, title: String = id, target: EventTarget = EventTarget.ForFamily) =
        Event(id, title, LocalDate.parse(date), null, null, null, target, "a", "Ines")

    @Test
    fun `the events of the last 7 days, today included, the newest first, never one to come`() {
        val offers = postEventOffers(
            listOf(
                event("old", "2026-11-23"),
                event("week", "2026-11-24"),
                event("today", "2026-12-01"),
                event("soon", "2026-12-02"),
                event("b", "2026-11-28", title = "Bal"),
                event("a", "2026-11-28", title = "Anniversaire"),
            ),
            today,
        )
        assertEquals(listOf("today", "a", "b", "week"), offers.map { it.id })
        assertEquals(PostEventOffer("today", "today", today), offers.first())
    }

    @Test
    fun `an event for some members only is never offered, its album is not for the whole family`() {
        val offers = postEventOffers(
            listOf(event("secret", "2026-11-30", target = EventTarget.ForMembers(listOf("a"))), event("home", "2026-11-30", target = EventTarget.ForHousehold("h1"))),
            today,
        )
        assertEquals(listOf("home"), offers.map { it.id })
    }

    @Test
    fun `at most 8`() {
        val offers = postEventOffers((1..12).map { event("e$it", "2026-11-30") }, today)
        assertEquals(POST_EVENT_OFFERS_MAX, offers.size)
    }
}
