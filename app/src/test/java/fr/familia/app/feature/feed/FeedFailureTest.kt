package fr.familia.app.feature.feed

import androidx.compose.runtime.Composable
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** GAZ-04: a source or the family that fails is said, never shown as « Rien de nouveau » or a skeleton forever. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedFailureTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val main = MainDispatcherRule(dispatcher)

    private class Card(override val key: String) : FeedCard {
        override val at: Instant = Instant.parse("2026-12-03T10:00:00Z")
        override val authorId: String? = "m1"

        @Composable
        override fun Content(context: FeedContext) = Unit
    }

    private val me = Member("m1", "Membre", null, LocalDate.of(1990, 1, 1), "h1", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer")), listOf(me))
    private val day = LocalDate.of(2026, 12, 4)

    private val good = FeedSource { flow { emit(listOf<FeedCard>(Card("ok"))); kotlinx.coroutines.awaitCancellation() } }
    private val broken = FeedSource { flow<List<FeedCard>> { throw IllegalStateException("refusé") } }

    private fun viewModel(sources: List<FeedSource>, families: () -> Flow<Family?> = { flowOf(family) }) = FeedViewModel(
        memberId = me.id + sources.size,
        families = flow { families().collect { emit(it) } },
        days = flowOf(day),
        firstDay = day,
        sourcesOf = { sources },
        clock = { Instant.parse("2026-12-04T12:00:00Z") },
    ).also { it.show(me, null, null) }

    @Test
    fun `every source answers, nothing failed`() = runTest(dispatcher) {
        val vm = viewModel(listOf(good))
        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(FeedFailure.None, vm.failure.value)
    }

    @Test
    fun `one source fails, the others' cards stay and the band shows`() = runTest(dispatcher) {
        val vm = viewModel(listOf(good, broken))
        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(listOf("ok"), vm.cards.value?.map { it.key })
        assertEquals(FeedFailure.Partial, vm.failure.value)
    }

    @Test
    fun `every source fails, the gazette says so`() = runTest(dispatcher) {
        val vm = viewModel(listOf(broken, broken))
        backgroundScope.launch { vm.cards.collect { } }
        runCurrent()
        assertEquals(FeedFailure.All, vm.failure.value)
        assertTrue(vm.cards.value.orEmpty().isEmpty())
    }

    @Test
    fun `the family fails, then Réessayer reads it again`() = runTest(dispatcher) {
        var tries = 0
        val vm = viewModel(listOf(good)) {
            tries++
            if (tries == 1) flow { throw IllegalStateException("refusé") } else flowOf(family)
        }
        backgroundScope.launch { vm.familyFailed.collect { } }
        backgroundScope.launch { vm.family.collect { } }
        runCurrent()
        assertTrue(vm.familyFailed.value)

        vm.retry()
        runCurrent()
        assertFalse(vm.familyFailed.value)
        assertEquals(family, vm.family.value)
        assertEquals(2, tries)
    }

    @Test
    fun `the keys of the list: the error replaces « Rien de nouveau », the band comes first`() {
        assertEquals(listOf("error"), feedItemKeys(hasTop = false, cards = emptyList(), canLoadMore = false, failure = FeedFailure.All))
        assertEquals(listOf("error"), feedItemKeys(hasTop = false, cards = emptyList(), canLoadMore = false, failure = FeedFailure.Partial))
        val keys = feedItemKeys(hasTop = true, cards = listOf(Card("ok")), canLoadMore = false, failure = FeedFailure.Partial)
        assertEquals(listOf("top", "partial"), keys.take(2))
    }

    @Test
    fun `feedFailure counts`() {
        assertEquals(FeedFailure.None, feedFailure(0, 3))
        assertEquals(FeedFailure.Partial, feedFailure(1, 3))
        assertEquals(FeedFailure.All, feedFailure(3, 3))
    }
}
