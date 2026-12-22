package fr.familia.app.feature.members.edit

import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

class MemberEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val admin = Member("admin1", "Camille", "admin1@example.com", null, "h1", MemberProfile.Adult, true, emptyList(), "uid-a")
    private val adult = Member("adult1", "Sacha", "adult1@example.com", null, "h1", MemberProfile.Adult, false, emptyList(), "uid-b")
    // admin1 is the admin principal (and chef of h1).
    private val family = Family(listOf(Household("h1", "Foyer")), listOf(admin, adult), ownerId = "admin1")

    private fun vm(repo: FakeMembers, me: Member = admin) =
        MemberEditViewModel(repo, me, today = { LocalDate.of(2026, 11, 14) })

    private fun MemberEditViewModel.editing() = uiState.value as MemberEditUiState.Editing

    @Test
    fun `a new member starts empty in the only household`() {
        val state = vm(FakeMembers(family)).editing()
        assertEquals("h1", state.form.householdId)
        assertEquals(listOf("Camille", "Sacha"), state.adults.map { it.firstName })
    }

    @Test
    fun `errors only show after a first save attempt, then follow the typing`() {
        val viewModel = vm(FakeMembers(family))
        viewModel.update { it.copy(firstName = "") }
        assertEquals(emptySet<FormError>(), viewModel.editing().errors)

        viewModel.save()
        assertTrue(FormError.FirstNameMissing in viewModel.editing().errors)
        viewModel.update { it.copy(firstName = "Sam") }
        assertFalse(FormError.FirstNameMissing in viewModel.editing().errors)
    }

    @Test
    fun `saving a new member writes it with its email and closes the form`() {
        val repo = FakeMembers(family)
        val viewModel = vm(repo)
        viewModel.update { it.copy(firstName = "Sam", email = "Sam@Example.com") }
        viewModel.save()
        assertEquals(MemberEditUiState.Added("Sam", "sam@example.com"), viewModel.uiState.value)
        val (saved, previous) = repo.saved.single()
        assertEquals("new1", saved.id)
        assertEquals("sam@example.com", saved.email)
        assertNull(saved.uid)
        assertNull(previous)
    }

    @Test
    fun `the form never makes a chef, which lives in the Administration menu`() {
        val repo = FakeMembers(family)
        val viewModel = vm(repo)
        viewModel.update { it.copy(firstName = "Sam", isAdmin = true) }
        viewModel.save()
        assertFalse(repo.saved.single().first.isAdmin)
    }

    @Test
    fun `the form knows when it differs from what was opened`() {
        val viewModel = vm(FakeMembers(family))
        assertFalse(viewModel.editing().hasChanges)
        viewModel.update { it.copy(firstName = "Sam") }
        assertTrue(viewModel.editing().hasChanges)
        viewModel.update { it.copy(firstName = "") }
        assertFalse(viewModel.editing().hasChanges)
    }

    @Test
    fun `someone who is no longer the admin principal cannot open the form`() {
        val repo = FakeMembers(family.copy(ownerId = "adult1"))
        assertEquals(MemberEditUiState.NotFound, vm(repo, me = admin).uiState.value)
    }

    @Test
    fun `a refused write keeps the form open with a message`() {
        val viewModel = vm(FakeMembers(family, failWith = IOException("denied")))
        viewModel.update { it.copy(firstName = "Sam", email = "sam@example.com") }
        viewModel.save()
        assertTrue(viewModel.editing().saveFailed)
        assertFalse(viewModel.editing().isSaving)
    }

    @Test
    fun `offline, a write still pending after the timeout closes the form`() = runTest {
        val viewModel = vm(FakeMembers(family, hang = true))
        viewModel.update { it.copy(firstName = "Sam", email = "sam@example.com") }
        viewModel.save()
        assertTrue(viewModel.editing().isSaving)
        advanceTimeBy(5_000)
        assertEquals(MemberEditUiState.Added("Sam", "sam@example.com"), viewModel.uiState.value)
    }

    @Test
    fun `a new household is created and selected`() {
        val repo = FakeMembers(family)
        val viewModel = vm(repo)
        viewModel.addHousehold("  Foyer Neuf ")
        assertEquals("h-new", viewModel.editing().form.householdId)
        assertEquals(listOf("Foyer", "Foyer Neuf"), viewModel.editing().households.map { it.name })
        assertEquals(Household("h-new", "Foyer Neuf"), repo.households.single())
    }

    private val chef = Member("chef2", "Inès", "chef2@example.com", null, "h2", MemberProfile.Adult, true, emptyList(), "uid-c")
    private val neighbour = Member("adult2", "Lou", "adult2@example.com", null, "h2", MemberProfile.Adult, false, emptyList(), "uid-d")
    private val twoHouseholds = Family(
        listOf(Household("h1", "Foyer"), Household("h2", "Voisins")),
        listOf(admin, adult, chef, neighbour),
        ownerId = "admin1",
    )

    @Test
    fun `a chef never adds a member, only the admin principal does`() {
        assertEquals(MemberEditUiState.NotFound, vm(FakeMembers(twoHouseholds), me = chef).uiState.value)
    }

    @Test
    fun `a chef cannot create a household even if asked`() {
        val repo = FakeMembers(twoHouseholds)
        val viewModel = vm(repo, me = chef)
        viewModel.addHousehold("Nouveau")
        assertTrue(repo.households.isEmpty())
    }

    private class FakeMembers(
        private val family: Family,
        private val failWith: Exception? = null,
        private val hang: Boolean = false,
    ) : MemberRepository {
        val saved = mutableListOf<Pair<Member, String?>>()
        val households = mutableListOf<Household>()
        override suspend fun findByEmail(email: String): Member? = null
        override suspend fun linkAccount(memberId: String, uid: String) = Unit
        override fun observeFamily(): Flow<Family> = flowOf(family)
        override fun newMemberId(): String = "new1"
        override suspend fun saveMember(member: Member, previousEmail: String?) {
            failWith?.let { throw it }
            if (hang) awaitCancellation()
            saved += member to previousEmail
        }
        override suspend fun removeMember(member: Member, updatedChildren: List<Member>) = Unit
        override fun newHouseholdId(): String = "h-new"
        override suspend fun saveHousehold(household: Household) {
            households += household
        }
        override suspend fun deleteHousehold(householdId: String) = Unit
    }

    @Test
    fun `a member draft comes back after Android closed the app in the background`() {
        val handle = androidx.lifecycle.SavedStateHandle()
        val repo = FakeMembers(family)
        val first = MemberEditViewModel(repo, admin, today = { LocalDate.of(2026, 11, 14) }, savedState = handle)
        first.update { it.copy(firstName = "Lou", email = "lou@example.com", birthDate = LocalDate.of(1990, 5, 2), colorIndex = 7) }

        val again = MemberEditViewModel(repo, admin, today = { LocalDate.of(2026, 11, 14) }, savedState = handle)
        val form = again.editing().form
        assertEquals("Lou", form.firstName)
        assertEquals("lou@example.com", form.email)
        assertEquals(LocalDate.of(1990, 5, 2), form.birthDate)
        assertEquals(7, form.colorIndex)
        assertEquals("h1", form.householdId)
        assertTrue(again.editing().hasChanges)
    }
}
