package fr.familia.app.feature.feed

import androidx.compose.runtime.Composable
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The gazette out of the screen (AUDIT-5): a short absence opens nothing again, the family is awaited,
 * « Voir plus ancien » as before, and one listener per thread whoever reads it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val main = MainDispatcherRule(dispatcher)

    private class Card(override val key: String, at: String) : FeedCard {
        override val at: Instant = Instant.parse(at)
        override val authorId: String? = "ines"

        @Composable
        override fun Content(context: FeedContext) = Unit
    }

    private val me = Member("ines", "Inès", null, LocalDate.of(1990, 1, 1), "h1", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer")), listOf(me))
    private val day = LocalDate.of(2026, 12, 4)

    /** A source that counts its listeners, giving [perPage] cards per page of the window. */
    private class CountingSource(private val perPage: (Int) -> Int = { 1 }) : FeedSource {
        var opened = 0
        var open = 0
        val windows = mutableListOf<FeedWindow>()
        override fun cards(window: FeedWindow): Flow<List<FeedCard>> = flow {
            emit((1..perPage(window.pages)).map { Card("c$it", "2026-12-0${(it % 3) + 1}T10:00:00Z") })
            kotlinx.coroutines.awaitCancellation()
        }.onStart { opened++; open++; windows += window }.onCompletion { open-- }
    }

    private fun viewModel(
        source: FeedSource,
        families: Flow<Family?> = flowOf(family),
        built: MutableList<FeedInputs> = mutableListOf(),
    ) = FeedViewModel(
        memberId = me.id,
        families = families,
        days = flowOf(day),
        firstDay = day,
        sourcesOf = { inputs -> built += inputs; listOf(source) },
        clock = { Instant.parse("2026-12-04T12:00:00Z") },
    ).also { it.show(me, null, null) }

    @Test
    fun `back on the Accueil within 5 s, no source is opened again`() = runTest(dispatcher) {
        val source = CountingSource()
        val vm = viewModel(source)

        val first = backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(1, source.opened)
        assertEquals(1, vm.cards.value?.size)

        // A page opened, then back after 4 s.
        first.cancel()
        advanceTimeBy(4_000)
        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(1, source.opened)
        assertEquals(1, source.open)
    }

    @Test
    fun `away longer, the sources close, and open again on the way back`() = runTest(dispatcher) {
        val source = CountingSource()
        val vm = viewModel(source)

        val first = backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        first.cancel()
        advanceTimeBy(FeedViewModel.STOP_AFTER_MS + 1)
        runCurrent()
        assertEquals(0, source.open)
        // The last cards show at once on the way back, while the sources open again.
        assertEquals(1, vm.cards.value?.size)

        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(2, source.opened)
    }

    @Test
    fun `the sources are built once, with the family, never first without it`() = runTest(dispatcher) {
        val late = flow<Family?> { kotlinx.coroutines.delay(500); emit(family); kotlinx.coroutines.awaitCancellation() }
        val built = mutableListOf<FeedInputs>()
        val vm = viewModel(CountingSource(), families = late, built = built)

        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertTrue(built.isEmpty())
        advanceTimeBy(600)
        runCurrent()
        assertEquals(1, built.size)
        assertEquals(family, built.single().family)
    }

    @Test
    fun `a member with no family (no Firebase) still gets the cards`() = runTest(dispatcher) {
        val vm = viewModel(CountingSource(), families = flowOf(null))
        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(1, vm.cards.value?.size)
    }

    @Test
    fun `Voir plus ancien widens the window, then goes once it brings nothing more`() = runTest(dispatcher) {
        // 2 cards in 14 days, still 2 in 28: the gazette has ended.
        val source = CountingSource(perPage = { 2 })
        val vm = viewModel(source)
        backgroundScope.launch { vm.cards.collect { } }
        backgroundScope.launch { vm.canLoadMore.collect { } }
        runCurrent()
        assertTrue(vm.canLoadMore.value)

        vm.more()
        runCurrent()
        assertEquals(2, vm.pages.value)
        assertEquals(2, source.windows.last().pages)
        assertFalse(vm.canLoadMore.value)
    }

    @Test
    fun `a new nickname of the member builds nothing again`() = runTest(dispatcher) {
        val built = mutableListOf<FeedInputs>()
        val vm = viewModel(CountingSource(), built = built)
        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        vm.show(me.copy(nickname = "Nounou"), null, null)
        runCurrent()
        assertEquals(1, built.size)
    }

    private class CountingThreads : GazetteThreadRepository {
        var opened = 0
        override fun observe(threadId: String): Flow<GazetteThread> = flow {
            emit(GazetteThread())
            kotlinx.coroutines.awaitCancellation()
        }.onStart { opened++ }

        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    @Test
    fun `a card and its detail share one listener, kept while scrolling back and forth`() = runTest(dispatcher) {
        val base = CountingThreads()
        val threads = SharedGazetteThreads(base, backgroundScope)

        val card = backgroundScope.launch { threads.observe("post:p1").collect { } }
        val detail = backgroundScope.launch { threads.observe("post:p1").collect { } }
        runCurrent()
        assertEquals(1, base.opened)

        // Scrolled away, then back 10 s later.
        card.cancel()
        detail.cancel()
        advanceTimeBy(10_000)
        backgroundScope.launch { threads.observe("post:p1").collect { } }
        runCurrent()
        assertEquals(1, base.opened)

        // Another thread has its own.
        backgroundScope.launch { threads.observe("post:p2").collect { } }
        runCurrent()
        assertEquals(2, base.opened)
    }
}
