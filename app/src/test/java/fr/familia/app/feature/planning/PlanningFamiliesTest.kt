package fr.familia.app.feature.planning

import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.events.edit.TargetChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Plusieurs familles (récit 145): the Planning of a member of several families. */
class PlanningFamiliesTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val one = FamilyTag("racine", "Famille 1", 0)
    private val two = FamilyTag("f2", "Famille 2", 5)

    private fun item(id: String, title: String, time: LocalTime?) = PlanningItem(
        event = Event(id, title, today, time, null, null, EventTarget.ForFamily, "a", "Camille"),
        target = TargetChoice(EventTarget.ForFamily, null),
        authorName = "Camille",
        canManage = false,
    )

    private fun state(vararg items: PlanningItem) = PlanningUiState.Success(listOf(PlanningDay(today, items.toList())), today)

    @Test
    fun `a member of one family sees exactly what they saw`() {
        val alone = state(item("e1", "Repas", null))
        assertSame(alone, withOtherFamilies(alone, one, emptyList(), null))
        assertSame(alone, withOtherFamilies(alone, null, emptyList(), null))
    }

    @Test
    fun `both families on the same day, in time order, each with its mark`() {
        val merged = withOtherFamilies(
            state(item("e1", "Repas", LocalTime.of(12, 0))),
            one,
            listOf(OtherFamilyDays(two, listOf(PlanningDay(today, listOf(item("e1", "Piscine", LocalTime.of(10, 0))))))),
            null,
        )
        assertEquals(listOf("Piscine", "Repas"), merged.days.single().items.map { it.event.title })
        assertEquals(listOf(two, one), merged.days.single().items.map { it.family })
        assertEquals(listOf(one, two), merged.families)
    }

    @Test
    fun `the filter keeps one family`() {
        val merged = withOtherFamilies(
            state(item("e1", "Repas", null)),
            one,
            listOf(OtherFamilyDays(two, listOf(PlanningDay(today, listOf(item("e9", "Piscine", null)))))),
            "f2",
        )
        assertEquals(listOf("Piscine"), merged.days.single().items.map { it.event.title })
        assertEquals("f2", merged.familyFilter)
    }

    private fun trip(id: String, title: String, from: LocalDate = today, to: LocalDate = today) =
        Trip(id, title, from, to, listOf("a"), listOf("a"), "a", "Camille")

    @Test
    fun `a trip followed in the other family shows with its mark, on its day`() {
        val theirs = PlanningDay(today, emptyList(), trips = listOf(PlanningTrip(trip("t2", "Ski"), listOf("Camille"), ongoing = true)))
        val merged = withOtherFamilies(state(item("e1", "Repas", null)), one, listOf(OtherFamilyDays(two, listOf(theirs))), null)
        val shown = merged.days.single().trips.single()
        assertEquals("Ski", shown.trip.title)
        assertEquals(two, shown.shownFamily)
        assertTrue(today in merged.tripDays)
    }

    @Test
    fun `a trip that concerns both families shows no mark (DESIGN-2)`() {
        val shared = PlanningTrip(trip("t1", "Mer"), listOf("Camille"), ongoing = true, followers = setOf("uid:b"))
        val open = PlanningUiState.Success(listOf(PlanningDay(today, emptyList(), trips = listOf(shared))), today, memberAccounts = setOf("uid:a"))
        val merged = withOtherFamilies(open, one, listOf(OtherFamilyDays(two, emptyList(), accounts = setOf("uid:b"))), null)
        val shown = merged.days.single().trips.single()
        assertEquals(one, shown.family)
        assertNull(shown.shownFamily)
    }

    @Test
    fun `the filter on the other family hides the trips of the open one, dots included`() {
        val mine = PlanningTrip(trip("t1", "Mer"), listOf("Camille"), ongoing = true)
        val open = PlanningUiState.Success(listOf(PlanningDay(today, emptyList(), trips = listOf(mine))), today, tripDays = setOf(today))
        val merged = withOtherFamilies(open, one, listOf(OtherFamilyDays(two, emptyList())), "f2")
        assertTrue(merged.days.isEmpty())
        assertFalse(today in merged.tripDays)
    }

    @Test
    fun `a trip shared with the account shows on every day it covers, never twice`() {
        val guest = PlanningTrip(trip("g1", "Rome", today, today.plusDays(2)), listOf("Lou"), ongoing = false, family = FamilyTag("f9", "Voyage partagé avec toi", 7), guestFamilyId = "f9")
        val merged = withGuestTrips(state(item("e1", "Repas", null)), listOf(guest, guest))
        assertEquals(3, merged.days.size)
        assertEquals(listOf("g1"), merged.days.first().trips.map { it.trip.id })
        assertTrue(merged.days.first().trips.single().ongoing)
        assertEquals(setOf(today, today.plusDays(1), today.plusDays(2)), merged.tripDays)
    }

    @Test
    fun `a trip shared with the account is hidden while one family is chosen`() {
        val guest = PlanningTrip(trip("g1", "Rome"), listOf("Lou"), ongoing = false, guestFamilyId = "f9")
        val filtered = state(item("e1", "Repas", null)).copy(familyFilter = "f2")
        assertSame(filtered, withGuestTrips(filtered, listOf(guest)))
    }
}
