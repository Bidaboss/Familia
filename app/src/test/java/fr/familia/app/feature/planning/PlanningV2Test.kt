package fr.familia.app.feature.planning

import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.home.DayTone
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanningV2Test {

    private val today = LocalDate.of(2026, 11, 18) // A Wednesday.

    @Test
    fun `the title of a week says its two ends in French`() {
        assertEquals("16" to "22\u00A0novembre", weekRange(LocalDate.of(2026, 11, 16)))
        assertEquals("30\u00A0novembre" to "6\u00A0décembre", weekRange(LocalDate.of(2026, 11, 30)))
        assertEquals("28\u00A0décembre 2026" to "3\u00A0janvier 2027", weekRange(LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `the first day of a month is said 1er`() {
        assertEquals("1er" to "7\u00A0mars", weekRange(LocalDate.of(2027, 3, 1)))
        assertEquals("23\u00A0février" to "1er\u00A0mars", weekRange(LocalDate.of(2026, 2, 23)))
    }

    @Test
    fun `the hour block shows « 14 h » big and the minutes under`() {
        assertEquals("18\u00A0h" to "", hourParts(LocalTime.of(18, 0)))
        assertEquals("9\u00A0h" to "05", hourParts(LocalTime.of(9, 5)))
    }

    @Test
    fun `a trip of three days shows which day it is`() {
        val trip = Trip("t", "Ski", LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 29), listOf("a"), listOf("a"), "a", "Camille")
        assertEquals(1 to 3, tripDay(trip, LocalDate.of(2026, 11, 27)))
        assertEquals(2 to 3, tripDay(trip, LocalDate.of(2026, 11, 28)))
        assertEquals("27" to "29\u00A0nov.", tripRange(trip))
    }

    @Test
    fun `a trip shows on every day it covers`() {
        val trip = Trip("t", "Mer", LocalDate.of(2027, 4, 11), LocalDate.of(2027, 4, 16), listOf("a"), listOf("a"), "a", "Camille")
        val byDay = tripsByDay(listOf(trip), LocalDate.of(2026, 12, 5))
        assertEquals((11..16).map { LocalDate.of(2027, 4, it) }, byDay.keys.sorted())
        assertTrue(byDay.values.all { it == listOf(trip) })
    }

    @Test
    fun `the week shows the chosen day then the next busy days of the week`() {
        val busy = setOf(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 25))
        assertEquals(
            listOf(today, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21)),
            weekDaysShown(today, busy),
        )
    }

    @Test
    fun `the arrows move a week or a month and come back to today`() {
        assertEquals(LocalDate.of(2026, 11, 23), planningMove(PlanningMode.Week, today, today, forward = true))
        assertEquals(today, planningMove(PlanningMode.Week, LocalDate.of(2026, 11, 25), today, forward = false))
        assertEquals(LocalDate.of(2026, 12, 1), planningMove(PlanningMode.Month, today, today, forward = true))
        assertEquals(today, planningMove(PlanningMode.Month, LocalDate.of(2026, 12, 1), today, forward = false))
    }

    @Test
    fun `back three months, at most a year ahead`() {
        assertTrue(canMoveBack(PlanningMode.Week, today, today))
        assertTrue(canMoveBack(PlanningMode.Month, today, today))
        assertTrue(canMoveBack(PlanningMode.Month, LocalDate.of(2026, 9, 1), today))
        assertFalse(canMoveBack(PlanningMode.Month, LocalDate.of(2026, 8, 1), today))
        assertFalse(canMoveBack(PlanningMode.Week, LocalDate.of(2026, 7, 27), today))
        assertTrue(canMoveForward(PlanningMode.Month, today, today))
        assertFalse(canMoveForward(PlanningMode.Month, LocalDate.of(2027, 11, 1), today))
    }

    @Test
    fun `a party is terracotta, the rest violet, as in the frise`() {
        fun event(title: String) = Event("e", title, today, null, null, null, EventTarget.ForFamily, "a", "Camille")
        assertEquals(DayTone.Party, eventTone(event("Repas de famille")))
        assertEquals(DayTone.Organise, eventTone(event("Judo")))
    }

    @Test
    fun `the pill of a day says it on one line`() {
        val sunday = LocalDate.of(2026, 11, 29)
        assertEquals("Aujourd’hui\u00A0· dim. 29\u00A0nov.", dayPillLabel(sunday, sunday))
        assertEquals("Demain\u00A0· lun. 30\u00A0nov.", dayPillLabel(sunday.plusDays(1), sunday))
        assertEquals("Jeudi 3\u00A0décembre", dayPillLabel(LocalDate.of(2026, 12, 3), sunday))
        assertEquals("Samedi 2\u00A0janvier 2027", dayPillLabel(LocalDate.of(2027, 1, 2), sunday))
    }

    @Test
    fun `under an empty day, when the next event is`() {
        val sunday = LocalDate.of(2026, 11, 29)
        assertEquals("Demain, lundi 30", nextDayLabel(sunday.plusDays(1), sunday))
        assertEquals("Mercredi 2\u00A0décembre", nextDayLabel(LocalDate.of(2026, 12, 2), sunday))
    }

    @Test
    fun `a day shows one dot per kind, in a fixed order`() {
        fun item(id: String, title: String) = PlanningItem(
            Event(id, title, today, null, null, null, EventTarget.ForFamily, "a", "Camille"),
            fr.familia.app.feature.events.edit.TargetChoice(EventTarget.ForFamily, null),
            "Camille",
            canManage = false,
        )
        val day = PlanningDay(today, listOf(item("1", "Judo"), item("2", "Repas de famille"), item("3", "Piscine")))
        assertEquals(listOf(PlanningKind.Party, PlanningKind.Family), dayKinds(day, tripDay = false))
        assertEquals(listOf(PlanningKind.Trip), dayKinds(null, tripDay = true))
        assertEquals(emptyList<PlanningKind>(), dayKinds(null, tripDay = false))
        // The 4 kinds of a full day all show (PLA-118).
        val birthday = fr.familia.app.core.model.Birthday(fr.familia.app.feature.events.TestFamily.adult, today, 40)
        assertEquals(PlanningKind.entries.toList(), dayKinds(day.copy(birthdays = listOf(birthday)), tripDay = true))
    }

    @Test
    fun `a date of the gazette opens the Planning on that day, even a past one, never before the months it keeps`() {
        assertEquals(LocalDate.of(2026, 11, 26), planningStartDay(LocalDate.of(2026, 11, 26), today))
        assertEquals(LocalDate.of(2026, 11, 10), planningStartDay(LocalDate.of(2026, 11, 10), today))
        assertEquals(LocalDate.of(2026, 8, 1), planningStartDay(LocalDate.of(2026, 6, 1), today))
    }
}
