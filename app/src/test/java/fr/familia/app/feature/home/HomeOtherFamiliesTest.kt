package fr.familia.app.feature.home

import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.FakeRsvps
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Plusieurs familles (AUDIT-3, l'admin 21/12): « Ma journée » also shows what waits in my other families. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeOtherFamiliesTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 21)
    private val family = TestFamily.family
    private val me = TestFamily.adult
    private val tag = FamilyTag("f2", "Famille 2", 3)

    @Test
    fun `the lines of another family are marked, merged by date with mine, and its events join their day`() {
        val mine = TestFamily.event("mine", TestFamily.admin, date = today.plusDays(3))
        val open = homeState(me, family, today, listOf(mine), emptyMap(), emptyList())
        val toAnswer = TestFamily.event("there", TestFamily.admin, date = today.plusDays(1))
        val raclette = TestFamily.event("raclette", TestFamily.admin, date = today).copy(time = LocalTime.of(12, 0))
        val answers = mapOf("raclette" to listOf(Rsvp(me.id, RsvpStatus.Yes, me.id)))
        val lists = mapOf("raclette" to HomeBring(listOf(BringItem("b1", "Le pain", "admin1", null, null)), emptySet()))

        val there = elsewhere(tag, me, family, today, listOf(toAnswer, raclette), answers, lists)
        val state = withOtherFamilies(open, listOf(there))

        assertEquals(listOf("raclette", "there", "mine"), state.todos.map { (it as? HomeTodo.Bring)?.event?.id ?: (it as HomeTodo.Answer).event.id })
        assertEquals(tag, (state.todos[0] as HomeTodo.Bring).family)
        assertEquals(tag, (state.todos[1] as HomeTodo.Answer).family)
        assertNull((state.todos[2] as HomeTodo.Answer).family)
        val todayItems = state.days.first { it.date == today }.items
        assertEquals(listOf("Repas raclette"), todayItems.map { it.what })
        assertEquals(tag, todayItems.single().family)
        assertEquals("Famille 2 · Demain", withFamily(tag, "Demain"))
        assertEquals("Demain", withFamily(null, "Demain"))
    }

    @Test
    fun `a member of one family sees exactly what they saw before`() {
        val state = homeState(me, family, today, listOf(TestFamily.event("e", TestFamily.admin, date = today)), emptyMap(), emptyList())
        assertEquals(state, withOtherFamilies(state, emptyList()))
    }

    @Test
    fun `the view model reads the other family and answers there as the member I am there`() = runTest {
        val otherRsvps = FakeRsvps()
        val vm = HomeViewModel(FakeMembers(), FakeEvents(), me.id, FakeRsvps(), today = flowOf(today))
        vm.uiState.launchIn(backgroundScope)
        vm.setOtherFamilies(
            listOf(HomeSource(tag, FakeEvents(listOf(TestFamily.event("there", TestFamily.admin, date = today.plusDays(1)))), FakeMembers(), me.id, rsvps = otherRsvps)),
        )

        val ready = vm.uiState.first { it is HomeUiState.Ready && it.todos.isNotEmpty() } as HomeUiState.Ready
        assertEquals(tag, (ready.todos.single() as HomeTodo.Answer).family)

        vm.answer("there", RsvpStatus.Yes, familyId = "f2")
        vm.uiState.first { it is HomeUiState.Ready && it.todos.isEmpty() }
        assertTrue(otherRsvps.answers.value["there"].orEmpty().any { it.memberId == me.id && it.status == RsvpStatus.Yes })
    }
}
