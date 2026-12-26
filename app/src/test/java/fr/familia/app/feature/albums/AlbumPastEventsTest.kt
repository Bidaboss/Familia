package fr.familia.app.feature.albums

import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.model.Event
import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** « Déplacer » offers the past events without photos (retour du 26/12): read only once the sheet opens. */
class AlbumPastEventsTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 26)

    private class Counted(private val inner: EventRepository, private val fail: Boolean = false) : EventRepository by inner {
        var reads = 0
        override fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<Event>> {
            reads++
            return if (fail) flow { throw IOException("offline") } else inner.observeBetween(from, to)
        }
    }

    @Test
    fun `the events of the last year are read when the sheet opens, not before`() = runTest {
        val events = Counted(
            FakeEvents(
                listOf(
                    TestFamily.event("noel", TestFamily.adult, date = today.minusDays(1)),
                    TestFamily.event("old", TestFamily.adult, date = today.minusYears(1).minusDays(1)),
                    TestFamily.event("next", TestFamily.adult, date = today.plusDays(1)),
                ),
            ),
        )
        val vm = AlbumGridViewModel(null, "adult1", "moments:2026-12", events)
        backgroundScope.launch { vm.pastEvents.collect { } }
        runCurrent()
        assertEquals(0, events.reads)

        vm.readPastEvents(today)
        vm.readPastEvents(today)
        runCurrent()
        assertEquals(1, events.reads)
        assertEquals(listOf("noel"), vm.pastEvents.value.map { it.id })
    }

    @Test
    fun `events that cannot be read leave the sheet with its albums`() = runTest {
        val vm = AlbumGridViewModel(null, "adult1", "moments:2026-12", Counted(FakeEvents(), fail = true))
        backgroundScope.launch { vm.pastEvents.collect { } }
        vm.readPastEvents(today)
        runCurrent()
        assertEquals(emptyList<Event>(), vm.pastEvents.value)
    }
}
