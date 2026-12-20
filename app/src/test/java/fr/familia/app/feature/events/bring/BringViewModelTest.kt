package fr.familia.app.feature.events.bring

import fr.familia.app.core.model.BringItem
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BringViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `a member adds a line taken at once, or a free one, trimmed`() = runTest {
        val repo = FakeBring()
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertTrue(viewModel.add("  Le pain ", take = true))
        assertTrue(viewModel.add("Le dessert", take = false))
        assertFalse(viewModel.add("   ", take = true))
        assertFalse(viewModel.add("x".repeat(61), take = true))
        val rows = viewModel.uiState.value.rows
        assertEquals(listOf("Le pain", "Le dessert"), rows.map { it.item.label })
        assertEquals("Adult1", rows[0].item.takerName)
        assertTrue(rows[0].isMine)
        assertNull(rows[1].item.takerId)
    }

    @Test
    fun `a line keeps the recipe joined to it, and one without stays without`() = runTest {
        val repo = FakeBring()
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertTrue(viewModel.add("La tarte aux pommes", take = true, recipeId = "r1"))
        assertTrue(viewModel.add("Le pain", take = false))
        assertEquals(listOf("r1", null), viewModel.uiState.value.rows.map { it.item.recipeId })
    }

    @Test
    fun `a free line is taken, then let go`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Le fromage", "adult2", null, null)))
        val viewModel = BringViewModel(repo, FakeMembers(), "kid1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.take("b1")
        assertEquals("kid1", repo.items.value.single().takerId)
        assertTrue(viewModel.uiState.value.rows.single().canRelease)
        assertFalse(viewModel.uiState.value.rows.single().canDelete)
        viewModel.release("b1")
        assertNull(repo.items.value.single().takerId)
    }

    @Test
    fun `nobody takes a line already taken, nor frees someone else's without the right`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Le vin", "adult2", "adult2", "Adult2")))
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.take("b1")
        viewModel.release("b1")
        viewModel.delete("b1")
        assertEquals("adult2", repo.items.value.single().takerId)
    }

    @Test
    fun `whoever manages the event never frees a line someone took, and deletes only a free one`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Le vin", "adult2", "adult2", "Adult2"), BringItem("b2", "Le pain", "adult2", null, null)))
        val viewModel = BringViewModel(repo, FakeMembers(), "admin1", "e1", canManageEvent = true)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.release("b1")
        viewModel.delete("b1")
        assertEquals("adult2", repo.items.value.first().takerId)
        viewModel.delete("b2")
        assertEquals(listOf("b1"), repo.items.value.map { it.id })
    }

    @Test
    fun `the author of a line « plusieurs possibles » takes nobody off`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Les boissons", "adult1", null, null, many = true, takerIds = listOf("adult2"))))
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = true)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.leave("b1", forId = "adult2")
        assertEquals(listOf("adult2"), repo.items.value.single().takerIds)
    }

    @Test
    fun `« Non concerné » is said, read back, then taken back`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Le pain", "adult2", null, null)))
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.setOut(true)
        assertEquals(setOf("adult1"), viewModel.uiState.value.outIds)
        viewModel.setOut(false)
        assertTrue(viewModel.uiState.value.outIds.isEmpty())
    }

    @Test
    fun `a refused write says so`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Le pain", "adult1", null, null)), failWith = IllegalStateException("refusé"))
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.take("b1")
        assertTrue(viewModel.uiState.value.failed)
        viewModel.dismissError()
        assertFalse(viewModel.uiState.value.failed)
    }

    @Test
    fun `a line « plusieurs possibles » is added, joined and left, one taker at a time`() = runTest {
        val repo = FakeBring()
        val viewModel = BringViewModel(repo, FakeMembers(), "adult1", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertTrue(viewModel.add("Les boissons", take = true, many = true))
        val id = repo.items.value.single().id
        assertEquals(listOf("adult1"), repo.items.value.single().takerIds)
        assertNull(repo.items.value.single().takerId)
        viewModel.join(id)
        assertEquals(listOf("adult1"), repo.items.value.single().takerIds)
        viewModel.leave(id)
        assertTrue(repo.items.value.single().takerIds.isEmpty())
        viewModel.take(id)
        assertNull(repo.items.value.single().takerId)
    }

    @Test
    fun `a parent takes a line for their child who comes, never for another child`() = runTest {
        val repo = FakeBring(listOf(BringItem("b1", "Le pain", "admin1", null, null), BringItem("b2", "Le vin", "admin1", null, null)))
        val viewModel = BringViewModel(repo, FakeMembers(), "adult2", "e1", canManageEvent = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.take("b1", forId = "kid2")
        assertNull(repo.items.value.first().takerId)
        viewModel.setCareIds(setOf("kid2"))
        viewModel.take("b1", forId = "kid2")
        assertEquals("kid2", repo.items.value.first().takerId)
        assertEquals("Kid2", repo.items.value.first().takerName)
        assertTrue(viewModel.uiState.value.rows.first().canRelease)
        viewModel.take("b2", forId = "kid1")
        assertNull(repo.items.value.last().takerId)
    }
}
