package fr.familia.app.feature.polls

import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.HelpAsk
import fr.familia.app.core.model.PlaceKind
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.answersAll
import fr.familia.app.core.model.helpers
import fr.familia.app.core.model.pollViewers
import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.polls.detail.PollDetailUiState
import fr.familia.app.feature.polls.detail.PollDetailViewModel
import fr.familia.app.feature.polls.edit.HelpForm
import fr.familia.app.feature.polls.edit.PollEditUiState
import fr.familia.app.feature.polls.edit.PollEditViewModel
import fr.familia.app.feature.polls.edit.PollForm
import fr.familia.app.feature.polls.edit.PollFormError
import fr.familia.app.feature.polls.edit.closesAtOf
import fr.familia.app.feature.polls.edit.validate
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** « Demander un coup de main », the 3rd kind of poll (récit 129 bis). Fictional family. */
@OptIn(ExperimentalCoroutinesApi::class)
class HelpPollTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val now = Instant.parse("2026-11-25T10:00:00Z")
    private val today = LocalDate.of(2026, 11, 25)
    private val friday = LocalDate.of(2026, 12, 4)

    private fun helpPoll(options: List<String> = listOf("2026-12-04 19:00"), closed: Boolean = false, chosen: Int? = null) =
        poll("p", authorId = "adult2", kind = Poll.Kind.Help, options = options, closed = closed, chosen = chosen)
            .copy(help = HelpAsk(wanted = 2, details = "Il dîne à 19 h 30.", endTime = LocalTime.of(23, 0)))

    @Test
    fun `one day with its hour, or « Peu importe »`() {
        val form = PollForm(kind = Poll.Kind.Help, help = HelpForm(day = friday, start = LocalTime.of(19, 0)))
        assertEquals(listOf("2026-12-04 19:00"), form.options())
        assertEquals(listOf(Poll.HELP_ANY_DAY), form.copy(help = form.help.copy(anyDay = true)).options())
        assertTrue(helpPoll(listOf(Poll.HELP_ANY_DAY)).isAnyDay)
        assertEquals(friday to LocalTime.of(19, 0), helpPoll().helpDay)
        assertNull(helpPoll(listOf(Poll.HELP_ANY_DAY)).helpDay)
        // On a day, answers stop with that day; « Peu importe » keeps the end date chosen.
        assertEquals(closesAtFor(friday), closesAtOf(form))
        assertNull(closesAtOf(form.copy(help = form.help.copy(anyDay = true))))
    }

    @Test
    fun `the form wants a day or « Peu importe », and an end after the start`() {
        val base = PollForm(kind = Poll.Kind.Help, question = "Qui peut aider ?", askedIds = setOf("adult1"))
        assertEquals(setOf(PollFormError.HelpDayMissing), validate(base, today))
        assertEquals(emptySet<PollFormError>(), validate(base.copy(help = HelpForm(anyDay = true)), today))
        val late = base.copy(help = HelpForm(day = friday, start = LocalTime.of(19, 0), end = LocalTime.of(18, 0)))
        assertEquals(setOf(PollFormError.HelpEndBeforeStart), validate(late, today))
        assertEquals(setOf(PollFormError.DatePast), validate(base.copy(help = HelpForm(day = today.minusDays(1))), today))
        val long = base.copy(help = HelpForm(anyDay = true, details = "x".repeat(501)))
        assertEquals(setOf(PollFormError.HelpDetailsTooLong), validate(long, today))
    }

    @Test
    fun `what is stored, no end without a start, no place kind without a place`() {
        val ask = HelpForm(day = friday, end = LocalTime.of(23, 0), placeKind = PlaceKind.Household, place = " ", placeHouseholdId = "h1", wanted = 40).ask()
        assertNull(ask.endTime)
        assertEquals(PlaceKind.Other, ask.placeKind)
        assertNull(ask.placeHouseholdId)
        assertEquals(Poll.MAX_HELPERS, ask.wanted)
    }

    @Test
    fun `a coup de main is sent with its day, its end of answers and what it asks`() = runTest {
        val repo = FakePolls()
        val viewModel = PollEditViewModel(repo, FakeMembers(), "adult1", today = { today }, initialKind = Poll.Kind.Help)
        val editing = viewModel.uiState.value as PollEditUiState.Editing
        assertEquals(Poll.Kind.Help, editing.form.kind)
        // « Où » starts at my household.
        assertEquals("h1", editing.form.help.placeHouseholdId)
        assertEquals("h1", editing.households.first().id)
        viewModel.update {
            it.copy(question = "Qui peut aider au déménagement ?", help = it.help.copy(day = friday, start = LocalTime.of(9, 0), wanted = 3))
        }
        viewModel.save()
        assertEquals(PollEditUiState.Done, viewModel.uiState.value)
        val created = repo.created.single()
        assertEquals(Poll.Kind.Help, created.kind)
        assertEquals(listOf("2026-12-04 09:00"), created.options)
        assertEquals(closesAtFor(friday), created.closesAt)
        assertEquals(3, created.help?.wanted)
        assertEquals("Foyer Un", created.help?.place)
        assertEquals(PlaceKind.Household, created.help?.placeKind)
    }

    @Test
    fun `« Je peux » is sent at once, and counts as an answer`() = runTest {
        val repo = FakePolls(listOf(helpPoll()))
        val viewModel = PollDetailViewModel(repo, FakeMembers(), FakeEvents(), "adult1", "p", now = { now })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.answerHelp("adult1", DateAnswer.Yes)
        val vote = repo.votes.value.getValue("p").single()
        assertEquals(PollVote("adult1", listOf(DateAnswer.Yes), votedBy = "adult1"), vote)
        assertTrue(vote.answersAll(helpPoll()))
        val state = viewModel.uiState.value as PollDetailUiState.Success
        assertEquals(listOf("Adult1"), state.results.single().yesNames)
        assertTrue(state.answers.first { it.isMe }.isSaved)
        assertTrue(state.withdrawable.isEmpty())
    }

    @Test
    fun `once complete, those who said yes may still withdraw`() = runTest {
        val repo = FakePolls(listOf(helpPoll(closed = true, chosen = 0)))
        repo.votes.value = mapOf(
            "p" to listOf(
                PollVote("adult1", listOf(DateAnswer.Yes), votedBy = "adult1"),
                PollVote("kid1", listOf(DateAnswer.Yes), votedBy = "adult1"),
                PollVote("admin1", listOf(DateAnswer.No), votedBy = "admin1"),
            ),
        )
        assertEquals(listOf("adult1", "kid1"), helpers(repo.polls.value.single(), repo.votes.value.getValue("p")))
        val viewModel = PollDetailViewModel(repo, FakeMembers(), FakeEvents(), "adult1", "p", now = { now })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        val state = viewModel.uiState.value as PollDetailUiState.Success
        assertTrue(state.poll.isComplete)
        assertFalse(state.isOpen)
        assertEquals(listOf("adult1", "kid1"), state.withdrawable.map { it.memberId })
        viewModel.answerHelp("kid1", DateAnswer.No)
        assertEquals(listOf(DateAnswer.No), repo.votes.value.getValue("p").first { it.memberId == "kid1" }.answers)
    }

    @Test
    fun `a child with the app asks a coup de main only, and their parents see it and may take it down`() = runTest {
        val family = fr.familia.app.feature.events.TestFamily
        assertEquals(listOf(Poll.Kind.Help), pollKinds(family.kid))
        assertEquals(Poll.Kind.entries, pollKinds(family.adult))
        assertTrue(pollKinds(family.otherKid).isEmpty())
        // The form opens on the coup de main, with no other tile, whatever was asked.
        val viewModel = PollEditViewModel(FakePolls(), FakeMembers(), "kid1", today = { today }, initialKind = Poll.Kind.Date)
        val editing = viewModel.uiState.value as PollEditUiState.Editing
        assertEquals(Poll.Kind.Help, editing.form.kind)
        assertEquals(listOf(Poll.Kind.Help), editing.kinds)
        // Their responsible adult sees it, and may delete it; another adult asked may not.
        val asked = poll("c", authorId = "kid1", kind = Poll.Kind.Help, options = listOf(Poll.HELP_ANY_DAY)).copy(askedIds = listOf("adult2"))
        assertEquals(listOf("kid1", "adult2", "adult1"), pollViewers("kid1", listOf("adult2"), family.family.members))
        assertTrue(canRemovePoll(asked, family.adult, family.family))
        assertFalse(canRemovePoll(asked, family.otherAdult, family.family))
        assertTrue(canRemovePoll(asked, family.admin, family.family))
        // Never the parent of an adult (the tree).
        val grown = family.family.copy(members = family.family.members.map { if (it.id == "adult2") it.copy(parentIds = listOf("adult1")) else it })
        assertFalse(canRemovePoll(poll("a", authorId = "adult2"), family.adult, grown))
    }
}
