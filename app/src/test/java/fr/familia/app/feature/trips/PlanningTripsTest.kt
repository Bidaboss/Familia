package fr.familia.app.feature.trips

import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.planning.PlanningUiState
import fr.familia.app.feature.planning.PlanningViewModel
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** Trips in the planning (PRD, récit 11): on every day they cover (l'admin, 05/12). */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanningTripsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `an upcoming trip shows on every day it covers`() = runTest {
        val today = LocalDate.of(2027, 7, 1)
        val trips = FakeTrips(listOf(TestTrips.trip(start = LocalDate.of(2027, 7, 10), end = LocalDate.of(2027, 7, 12))))
        val vm = PlanningViewModel(FakeEvents(), FakeMembers(), "kid1", today = flowOf(today), trips = trips)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val state = vm.uiState.value as PlanningUiState.Success
        assertEquals((10..12).map { LocalDate.of(2027, 7, it) }, state.days.map { it.date })
        val day = state.days.first()
        assertEquals(listOf("Adult1", "Adult2"), day.trips.single().participants)
        assertEquals(false, day.trips.single().ongoing)
        assertEquals((10..12).map { LocalDate.of(2027, 7, it) }.toSet(), state.tripDays)
    }

    @Test
    fun `an ongoing trip and a past one of the last months show on all their days, one not followed never`() = runTest {
        val today = LocalDate.of(2027, 7, 15)
        val trips = FakeTrips(
            listOf(
                TestTrips.trip("now"),
                TestTrips.trip("past", start = LocalDate.of(2027, 7, 1), end = LocalDate.of(2027, 7, 2)),
                TestTrips.trip("hidden", readers = listOf("adult1", "adult2")),
            ),
        )
        val vm = PlanningViewModel(FakeEvents(), FakeMembers(), "kid1", today = flowOf(today), trips = trips)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val state = vm.uiState.value as PlanningUiState.Success
        assertEquals((1..2).plus(10..20).map { LocalDate.of(2027, 7, it) }, state.days.map { it.date })
        val past = state.days.first()
        assertEquals(listOf("past"), past.trips.map { it.trip.id })
        assertFalse(past.trips.single().ongoing)
        val day = state.days.first { it.date == today }
        assertEquals(listOf("now"), day.trips.map { it.trip.id })
        assertTrue(day.trips.single().ongoing)
        assertEquals((1..2).plus(10..20).map { LocalDate.of(2027, 7, it) }.toSet(), state.tripDays)
    }

    @Test
    fun `the planning still shows when the trips cannot load`() = runTest {
        val today = LocalDate.of(2027, 7, 1)
        val vm = PlanningViewModel(FakeEvents(), FakeMembers(), "kid1", today = flowOf(today), trips = FakeTrips(failWith = IOException("offline")))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertTrue(vm.uiState.value is PlanningUiState.Success)
    }
}
