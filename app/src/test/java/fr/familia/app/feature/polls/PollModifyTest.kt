package fr.familia.app.feature.polls

import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.answersAll
import fr.familia.app.core.model.notAnswered
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.polls.edit.DateChoice
import fr.familia.app.feature.polls.edit.OptionCount
import fr.familia.app.feature.polls.edit.PollEditUiState
import fr.familia.app.feature.polls.edit.PollEditViewModel
import fr.familia.app.feature.polls.edit.PollFormError
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** « Modifier le sondage » (récit 127): who may, what changes, and the answers already given. */
@OptIn(ExperimentalCoroutinesApi::class)
class PollModifyTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val now = Instant.parse("2026-11-25T10:00:00Z")
    private val today = LocalDate.of(2026, 11, 25)

    private fun modifier(repo: FakePolls, memberId: String = "adult1", pollId: String = "p") =
        PollEditViewModel(repo, FakeMembers(), memberId, today = { today }, pollId = pollId, now = { now })

    @Test
    fun `its author finds the poll as it is, with what was answered, and the question locked`() = runTest {
        val repo = FakePolls(listOf(poll("p")))
        repo.votes.value = mapOf("p" to listOf(PollVote("adult2", listOf(DateAnswer.Yes, DateAnswer.Maybe), votedBy = "adult2")))
        val state = modifier(repo).uiState.value as PollEditUiState.Editing
        assertEquals("Question p", state.form.question)
        assertEquals(listOf(DateChoice(LocalDate.of(2026, 12, 19)), DateChoice(LocalDate.of(2026, 12, 20), LocalTime.of(12, 30))), state.form.dates)
        val modify = state.modify!!
        assertEquals(1, modify.answered)
        assertEquals(5, modify.asked)
        assertEquals(OptionCount(1, 0), modify.counts["2026-12-19"])
        assertEquals(OptionCount(0, 1), modify.counts["2026-12-20 12:30"])
        assertTrue(modify.locked)
    }

    @Test
    fun `someone else, a closed poll or a date already chosen cannot be modified`() = runTest {
        val repo = FakePolls(listOf(poll("p"), poll("closed", closed = true), poll("chosen", chosen = 0)))
        assertEquals(PollEditUiState.Unavailable, modifier(repo, memberId = "adult2").uiState.value)
        assertEquals(PollEditUiState.Unavailable, modifier(repo, pollId = "closed").uiState.value)
        assertEquals(PollEditUiState.Unavailable, modifier(repo, pollId = "chosen").uiState.value)
        assertEquals(PollEditUiState.Unavailable, modifier(repo, pollId = "gone").uiState.value)
        // The admin principal may.
        assertTrue(modifier(repo, memberId = "admin1").uiState.value is PollEditUiState.Editing)
    }

    @Test
    fun `once answered the question stays, the dates change and are saved`() = runTest {
        val repo = FakePolls(listOf(poll("p")))
        repo.votes.value = mapOf("p" to listOf(PollVote("adult2", listOf(DateAnswer.Yes, DateAnswer.No), votedBy = "adult2")))
        val viewModel = modifier(repo)
        viewModel.update { it.copy(question = "Autre chose", dates = listOf(DateChoice(LocalDate.of(2026, 12, 19)), DateChoice(LocalDate.of(2026, 12, 26)))) }
        assertEquals("Question p", (viewModel.uiState.value as PollEditUiState.Editing).form.question)
        viewModel.save()
        assertEquals(PollEditUiState.Done, viewModel.uiState.value)
        assertEquals("p" to listOf("2026-12-19", "2026-12-26"), repo.modified.single())
        assertEquals("Question p", repo.polls.value.single().question)
    }

    @Test
    fun `without answers the question changes too`() = runTest {
        val repo = FakePolls(listOf(poll("p")))
        val viewModel = modifier(repo)
        assertFalse((viewModel.uiState.value as PollEditUiState.Editing).modify!!.locked)
        viewModel.update { it.copy(question = "Repas de Noël ?") }
        viewModel.save()
        assertEquals("Repas de Noël ?", repo.polls.value.single().question)
    }

    @Test
    fun `a date kept may have passed meanwhile, a new one may not`() = runTest {
        val past = poll("p", options = listOf("2026-11-20", "2026-12-20"))
        val viewModel = modifier(FakePolls(listOf(past)))
        viewModel.update { it.copy(question = "Encore ?") }
        viewModel.save()
        assertEquals(PollEditUiState.Done, viewModel.uiState.value)
        val other = modifier(FakePolls(listOf(past)))
        other.update { it.copy(dates = it.dates + DateChoice(LocalDate.of(2026, 11, 21))) }
        other.save()
        assertTrue(PollFormError.DatePast in (other.uiState.value as PollEditUiState.Editing).errors)
    }

    @Test
    fun `deleting from Modifier deletes the poll`() = runTest {
        val repo = FakePolls(listOf(poll("p")))
        val viewModel = modifier(repo)
        viewModel.delete()
        assertEquals(PollEditUiState.Deleted, viewModel.uiState.value)
        assertTrue(repo.polls.value.isEmpty())
    }

    @Test
    fun `a vote missing a date added since still has to answer`() {
        val p = poll("p", options = listOf("2026-12-19", "2026-12-26"))
        val partial = PollVote("adult2", listOf(DateAnswer.Yes, null), votedBy = "adult2")
        assertFalse(partial.answersAll(p))
        assertTrue(PollVote("adult2", listOf(DateAnswer.Yes, DateAnswer.No), votedBy = "adult2").answersAll(p))
        assertTrue("adult2" in notAnswered(p, listOf(partial)))
        assertEquals(1, pollsToVoteCount("adult2", listOf(p), mapOf("p" to listOf(partial)), now))
    }
}
