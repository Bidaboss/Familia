package fr.familia.app.feature.planning

import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.feature.events.edit.TargetChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
            listOf(two to listOf(PlanningDay(today, listOf(item("e1", "Piscine", LocalTime.of(10, 0)))))),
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
            listOf(two to listOf(PlanningDay(today, listOf(item("e9", "Piscine", null))))),
            "f2",
        )
        assertEquals(listOf("Piscine"), merged.days.single().items.map { it.event.title })
        assertEquals("f2", merged.familyFilter)
    }
}
