package fr.familia.app.feature.feed

import fr.familia.app.core.model.BringList
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.canSee
import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.FakeRsvps
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.events.bring.FakeBring
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** « À apporter » dans la gazette (récit 155): which lists make a card, for whom. Fictional data. */
class FeedBringTest {
    private val now: Instant = Instant.parse("2026-12-20T15:00:00Z")
    private val window = FeedWindow(pages = 1, now = now)

    private fun list(eventId: String, date: LocalDate = LocalDate.of(2026, 12, 26), firstAt: Instant = now.minusSeconds(3_600)) =
        BringList(eventId, date, lines = 3, taken = 1, firstAt = firstAt)

    @Test
    fun `an event for a few members, or for a child of another household, keeps its list from the others`() = runTest {
        val events = FakeEvents(
            listOf(
                TestFamily.event("all", TestFamily.admin, date = LocalDate.of(2026, 12, 26)),
                TestFamily.event("few", TestFamily.admin, EventTarget.ForMembers(listOf("admin1", "adult1")), LocalDate.of(2026, 12, 26)),
                TestFamily.event("house", TestFamily.admin, EventTarget.ForHousehold("h1"), LocalDate.of(2026, 12, 26)),
            ),
        )
        val bring = FakeBring().apply { lists.value = listOf(list("all"), list("few"), list("house")) }
        fun cardsOf(meId: String) = run {
            val me = TestFamily.family.members.first { it.id == meId }
            BringFeedSource(bring, events, FakeRsvps(), me.id) { canSee(it, me, TestFamily.family) }
        }
        assertEquals(setOf("bring:all", "bring:few", "bring:house"), cardsOf("adult1").cards(window).first().map { it.key }.toSet())
        assertEquals(listOf("bring:all"), cardsOf("adult2").cards(window).first().map { it.key })
    }

    @Test
    fun `a list leaves the gazette the day after its event, and stands where it was born`() = runTest {
        val events = FakeEvents(listOf(TestFamily.event("past", TestFamily.admin, date = LocalDate.of(2026, 12, 19)), TestFamily.event("soon", TestFamily.admin)))
        val born = now.minusSeconds(7_200)
        val bring = FakeBring().apply { lists.value = listOf(list("past", LocalDate.of(2026, 12, 19)), list("soon", LocalDate.of(2026, 12, 24), born)) }
        val cards = BringFeedSource(bring, events, null, "adult1") { true }.cards(window).first()
        assertEquals(listOf("bring:soon"), cards.map { it.key })
        assertEquals(born, cards.single().at)
    }

    @Test
    fun `a list whose event is gone, or born before the window, has no card`() = runTest {
        val bring = FakeBring().apply { lists.value = listOf(list("gone"), list("old", firstAt = window.since.minusSeconds(60))) }
        val events = FakeEvents(listOf(TestFamily.event("old", TestFamily.admin)))
        assertTrue(BringFeedSource(bring, events, null, "adult1") { true }.cards(window).first().isEmpty())
    }

    @Test
    fun `at J-2 a list with something free comes back up once, where the server put it`() = runTest {
        val events = FakeEvents(listOf(TestFamily.event("soon", TestFamily.admin)))
        val born = window.since.minusSeconds(3_600)
        val back = now.minusSeconds(600)
        val bring = FakeBring().apply { lists.value = listOf(list("soon", LocalDate.of(2026, 12, 22), born).copy(resurfacedAt = back)) }
        val cards = BringFeedSource(bring, events, null, "adult1") { true }.cards(window).first()
        assertEquals(listOf(back), cards.map { it.at })
    }
}
