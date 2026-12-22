package fr.familia.app.feature.defis

import fr.familia.app.R
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiSections
import fr.familia.app.feature.defis.admin.DefiListUiState
import fr.familia.app.feature.defis.admin.DefiListViewModel
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

/** Administration > Défis (récit 35 ter): the three sections, their months, and the writes. */
@OptIn(ExperimentalCoroutinesApi::class)
class DefiListTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val december = YearMonth.of(2026, 12)

    private fun item(id: String, rank: Int, month: YearMonth? = null) =
        DefiItem(id, DefiDraft(emoji = "🎲", title = "Défi $id", button = "Partager"), rank, month)

    @Test
    fun `the défi in progress, then the waiting ones in order with their months, then the done ones`() {
        val s = DefiSections.of(
            listOf(item("b", 2), item("now", 0, december), item("a", 1), item("old", 9, YearMonth.of(2026, 10)), item("nov", 0, YearMonth.of(2026, 11))),
            december,
        )
        assertEquals("now", s.current?.id)
        assertEquals(listOf("a" to YearMonth.of(2027, 1), "b" to YearMonth.of(2027, 2)), s.upcoming.map { it.first.id to it.second })
        assertEquals(listOf("nov", "old"), s.done.map { it.id })
        assertFalse(s.isExhausted)
    }

    @Test
    fun `with nothing launched this month, the first waiting défi is for this month`() {
        val s = DefiSections.of(listOf(item("a", 0)), december)
        assertNull(s.current)
        assertEquals(december, s.upcoming.single().second)
    }

    @Test
    fun `no waiting défi means the list is exhausted`() {
        assertTrue(DefiSections.of(listOf(item("now", 0, december)), december).isExhausted)
    }

    @Test
    fun `a draft needs a title, a button and an emoji, and an unknown tint falls back on the forest`() {
        assertFalse(DefiDraft(title = " ", button = "Go").canSave)
        assertFalse(DefiDraft(title = "Crêpes", button = "").canSave)
        assertTrue(DefiDraft(title = "Crêpes", button = "Go").canSave)
        assertEquals(DefiColor.Forest, DefiColor.of("pink"))
        assertEquals(DefiColor.Teal, DefiColor.of("teal"))
    }

    private class FakeDefis(items: List<DefiItem>) : DefiRepository {
        val list = MutableStateFlow(items)
        val added = mutableListOf<Pair<DefiDraft, Int>>()
        val ranks = mutableListOf<Map<String, Int>>()
        val putBacks = mutableListOf<Map<String, Int>>()
        var fail = false

        override fun observeList(): Flow<List<DefiItem>> = list
        override suspend fun add(draft: DefiDraft, rank: Int) {
            if (fail) error("refused")
            added += draft to rank
        }
        override suspend fun update(id: String, draft: DefiDraft) = Unit
        override suspend fun delete(id: String) {
            list.value = list.value.filterNot { it.id == id }
        }
        override suspend fun setRanks(ranks: Map<String, Int>) {
            this.ranks += ranks
            list.value = list.value.map { i -> ranks[i.id]?.let { i.copy(rank = it) } ?: i }
        }
        override suspend fun putBack(ranks: Map<String, Int>) {
            putBacks += ranks
        }
    }

    private fun kotlinx.coroutines.test.TestScope.ready(vm: DefiListViewModel): () -> DefiSections {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return { (vm.uiState.value as DefiListUiState.Ready).sections }
    }

    @Test
    fun `a new défi goes at the end, trimmed`() = runTest {
        val repo = FakeDefis(listOf(item("now", 0, december), item("a", 4), item("b", 7)))
        val vm = DefiListViewModel(repo) { december }
        ready(vm)
        vm.save(null, DefiDraft(emoji = "🥞", title = "  Crêpes  ", button = " Go "))
        assertEquals(8, repo.added.single().second)
        assertEquals("Crêpes", repo.added.single().first.title)
    }

    @Test
    fun `moving and dragging renumber the waiting défis, never the one in progress`() = runTest {
        val repo = FakeDefis(listOf(item("now", 0, december), item("a", 0), item("b", 1), item("c", 2)))
        val vm = DefiListViewModel(repo) { december }
        val sections = ready(vm)
        vm.move("c", -1)
        assertEquals(mapOf("a" to 0, "c" to 1, "b" to 2), repo.ranks.last())
        vm.reorder(2, 0)
        assertEquals(listOf("b", "a", "c"), sections().upcoming.map { it.first.id })
        vm.move("now", 1)
        assertEquals(2, repo.ranks.size)
    }

    @Test
    fun `the done défis are put back after the waiting ones, the oldest first`() = runTest {
        val repo = FakeDefis(listOf(item("a", 3), item("old", 0, YearMonth.of(2026, 10)), item("nov", 0, YearMonth.of(2026, 11))))
        val vm = DefiListViewModel(repo) { december }
        ready(vm)
        vm.putBack()
        assertEquals(mapOf("old" to 4, "nov" to 5), repo.putBacks.single())
    }

    @Test
    fun `a refused write is said, then forgotten`() = runTest {
        val repo = FakeDefis(emptyList()).apply { fail = true }
        val vm = DefiListViewModel(repo) { december }
        ready(vm)
        vm.save(null, DefiDraft(title = "Crêpes", button = "Go"))
        assertTrue(vm.failed.value)
        vm.dismissFailure()
        assertFalse(vm.failed.value)
    }

    @Test
    fun `a write that goes through is said, and takes away the failure before`() = runTest {
        val repo = FakeDefis(emptyList()).apply { fail = true }
        val vm = DefiListViewModel(repo) { december }
        ready(vm)
        val said = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.said.collect { said += it } }
        val draft = DefiDraft(title = "Crêpes", button = "Go")
        vm.save(null, draft)
        assertEquals(emptyList<Int>(), said)
        repo.fail = false
        vm.save(null, draft)
        assertFalse(vm.failed.value)
        assertEquals(listOf(R.string.defis_admin_saved), said)
    }

    @Test
    fun `without Firestore the list says it is unavailable`() {
        assertEquals(DefiListUiState.Unavailable, DefiListViewModel(null).uiState.value)
    }
}
