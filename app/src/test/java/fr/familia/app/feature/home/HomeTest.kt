package fr.familia.app.feature.home

import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.BringList
import fr.familia.app.core.model.EventTarget
import fr.familia.app.feature.events.bring.FakeBring
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.model.TripArrival
import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.FakeRsvps
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.trips.FakeTrips
import fr.familia.app.feature.trips.TestTrips
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class HomeTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 21)
    private val family = TestFamily.family
    private val me = TestFamily.adult

    @Test
    fun `to do lists the events of the month without my answer`() {
        val answered = TestFamily.event("answered", TestFamily.admin, date = today.plusDays(1))
        val open = TestFamily.event("open", TestFamily.admin, date = today.plusDays(2))
        val later = TestFamily.event("later", TestFamily.admin, date = today.plusDays(40))
        val otherHousehold = TestFamily.event("h2", TestFamily.otherAdult, EventTarget.ForHousehold("h2"), today.plusDays(1))
        val forMyKid = TestFamily.event("kid", TestFamily.admin, EventTarget.ForChild("kid1"), today.plusDays(1))
        val answers = mapOf("answered" to listOf(Rsvp(me.id, RsvpStatus.Yes, me.id)))

        val todos = todos(me, family, listOf(answered, open, later, otherHousehold, forMyKid), answers, today)

        assertEquals(listOf("open"), todos.map { (it as HomeTodo.Answer).event.id })
    }

    // « À apporter » (20/12): the list stays in « À la une » until it is complete, answered or not.
    @Test
    fun `a list stays for me while I come, something is free and I did not say « Non concerné »`() {
        val raclette = TestFamily.event("raclette", TestFamily.admin, date = today.plusDays(3))
        val notAnswered = TestFamily.event("open", TestFamily.admin, date = today.plusDays(4))
        val no = TestFamily.event("no", TestFamily.admin, date = today.plusDays(5))
        val answers = mapOf(
            "raclette" to listOf(Rsvp(me.id, RsvpStatus.Maybe, me.id)),
            "no" to listOf(Rsvp(me.id, RsvpStatus.No, me.id)),
        )
        val free = BringItem("b1", "Le pain", "admin1", null, null)
        val taken = BringItem("b2", "Le fromage", "admin1", "admin1", "Admin")
        val lists = mapOf(
            "raclette" to HomeBring(listOf(free, taken), emptySet()),
            "open" to HomeBring(listOf(free), emptySet()),
            "no" to HomeBring(listOf(free), emptySet()),
        )
        val events = listOf(raclette, notAnswered, no)

        val waiting = bringTodos(me, family, events, answers, lists, today).single()
        assertEquals("raclette", waiting.event.id)
        assertEquals(1, waiting.taken)
        assertEquals(2, waiting.total)
        assertFalse(waiting.mine)
        // I already bring something but a line is still free: the list stays, marked as mine.
        val mineTaken = free.copy(id = "b3", takerId = me.id, takerName = "Moi")
        val answered = bringTodos(me, family, events, answers, lists + ("raclette" to HomeBring(listOf(free, mineTaken), emptySet())), today).single()
        assertTrue(answered.mine)
        assertEquals(1, answered.taken)
        // « Non concerné » or everything taken (even by me): it leaves.
        assertTrue(bringTodos(me, family, events, answers, lists + ("raclette" to HomeBring(listOf(free, taken), setOf(me.id))), today).isEmpty())
        assertTrue(bringTodos(me, family, events, answers, lists + ("raclette" to HomeBring(listOf(mineTaken), emptySet())), today).isEmpty())
        assertTrue(bringTodos(me, family, events, answers, lists + ("raclette" to HomeBring(listOf(taken), emptySet())), today).isEmpty())
        // In « Ma journée », with the event that still asks « Tu viens ? ».
        val todos = homeState(me, family, today, events, answers, emptyList(), bring = lists).todos
        assertEquals(listOf("raclette", "open"), todos.map { (it as? HomeTodo.Bring)?.event?.id ?: (it as HomeTodo.Answer).event.id })
        assertTrue(todos.first() is HomeTodo.Bring)
    }

    @Test
    fun `what my child without the app brings counts as mine`() {
        val parent = TestFamily.otherAdult
        val raclette = TestFamily.event("raclette", TestFamily.admin, date = today.plusDays(3))
        val answers = mapOf("raclette" to listOf(Rsvp(parent.id, RsvpStatus.Yes, parent.id)))
        val lists = mapOf("raclette" to HomeBring(listOf(BringItem("b1", "Le pain", "admin1", "kid2", "Kid2"), BringItem("b2", "Le vin", "admin1", null, null)), emptySet()))
        assertTrue(bringTodos(parent, family, listOf(raclette), answers, lists, today).single().mine)
    }

    @Test
    fun `the Accueil reads the lists and leaves them once I say « Non concerné »`() = runTest {
        val raclette = TestFamily.event("raclette", TestFamily.admin, date = today.plusDays(3))
        val rsvps = FakeRsvps()
        rsvps.answers.value = mapOf("raclette" to listOf(Rsvp(me.id, RsvpStatus.Yes, me.id)))
        val bring = FakeBring(listOf(BringItem("b1", "Le pain", "admin1", null, null)))
        bring.lists.value = listOf(BringList("raclette", raclette.date, 1, 0, Instant.EPOCH))
        val vm = HomeViewModel(FakeMembers(), FakeEvents(listOf(raclette)), me.id, rsvps, today = flowOf(today), bring = bring)
        vm.uiState.launchIn(backgroundScope)

        val ready = vm.uiState.first { it is HomeUiState.Ready && it.todos.isNotEmpty() } as HomeUiState.Ready
        assertTrue(ready.todos.single() is HomeTodo.Bring)
        bring.setOut("raclette", me.id, me.id, out = true)
        vm.uiState.first { it is HomeUiState.Ready && it.todos.isEmpty() }
    }

    @Test
    fun `the week shows 3 events of the next 7 days and counts the others`() {
        val events = (0..8L).map { TestFamily.event("e$it", TestFamily.admin, date = today.plusDays(it)) }
        val state = homeState(me, family, today, events, emptyMap(), emptyList())
        assertEquals(listOf("e0", "e1", "e2"), state.week.map { it.id })
        assertEquals(4, state.weekMore)
    }

    @Test
    fun `a venir lists my events from tomorrow to 30 days ahead, by date then hour`() {
        val todayEvent = TestFamily.event("today", TestFamily.admin, date = today)
        val late = TestFamily.event("late", TestFamily.admin, date = today.plusDays(2)).copy(time = LocalTime.of(20, 0))
        val early = TestFamily.event("early", TestFamily.admin, date = today.plusDays(2)).copy(time = LocalTime.of(9, 0))
        val first = TestFamily.event("first", TestFamily.admin, date = today.plusDays(1))
        val last = TestFamily.event("last", TestFamily.admin, date = today.plusDays(30))
        val tooFar = TestFamily.event("far", TestFamily.admin, date = today.plusDays(31))
        val otherHousehold = TestFamily.event("h2", TestFamily.otherAdult, EventTarget.ForHousehold("h2"), today.plusDays(3))

        val state = homeState(me, family, today, listOf(tooFar, late, todayEvent, last, early, otherHousehold, first), emptyMap(), emptyList())

        assertEquals(listOf("first", "early", "late", "last"), state.upcoming.map { it.id })
    }

    @Test
    fun `birthdays look 30 days ahead`() {
        val withBirthdays = family.copy(
            members = family.members.map {
                when (it.id) {
                    "adult1" -> it.copy(birthDate = LocalDate.of(1990, 12, 1))
                    "adult2" -> it.copy(birthDate = LocalDate.of(1990, 12, 31))
                    else -> it
                }
            },
        )
        assertEquals(listOf("adult1"), birthdays(withBirthdays, today).map { it.member.id })
    }

    @Test
    fun `the ongoing trip shows its last arrival`() {
        val ongoing = TestTrips.trip("t1", start = today.minusDays(1), end = today.plusDays(2))
        val soon = TestTrips.trip("t2", start = today.plusDays(5), end = today.plusDays(6))
        val over = TestTrips.trip("t3", start = today.minusDays(9), end = today.minusDays(1))
        val shown = shownTrips(listOf(soon, over, ongoing), today)
        assertEquals(listOf("t1", "t2"), shown.map { it.id })
        val arrival = TripArrival(Instant.parse("2026-11-20T10:00:00Z"), "adult2", "Adult2")
        val trips = homeTrips(shown, mapOf("t1" to arrival, "t2" to arrival), family, today)
        assertEquals(arrival, trips[0].lastArrival)
        assertNull(trips[1].lastArrival)
        assertEquals("Adult1 et Adult2", trips[0].who)
    }

    @Test
    fun `the view model gathers every card, each module only while it shows`() = runTest {
        val events = FakeEvents(listOf(TestFamily.event("e1", TestFamily.admin, date = today.plusDays(1))))
        val trip = TestTrips.trip("t1", start = today.minusDays(1), end = today.plusDays(2))
        val vm = HomeViewModel(
            members = FakeMembers(),
            events = events,
            currentMemberId = me.id,
            rsvps = FakeRsvps(),
            trips = FakeTrips(listOf(trip), mapOf("t1" to listOf(TestTrips.step(arrival = TripArrival(null, "adult2", "Adult2"))))),
            today = flowOf(today),
        )
        vm.uiState.launchIn(backgroundScope)
        val ready = vm.uiState.first { it is HomeUiState.Ready && it.trips.firstOrNull()?.lastArrival != null }
            as HomeUiState.Ready
        assertEquals(1, ready.todos.size)
        assertEquals(listOf("e1"), ready.week.map { it.id })
        assertTrue(ready.canCreateTrip)

        val off = HomeViewModel(FakeMembers(), events, me.id, today = flowOf(today))
        off.uiState.launchIn(backgroundScope)
        val bare = off.uiState.first { it is HomeUiState.Ready && it.week.isNotEmpty() } as HomeUiState.Ready
        assertTrue(bare.trips.isEmpty())
    }

    @Test
    fun `an open poll that asks me shows until I vote, by its first date`() {
        fun poll(id: String, kind: Poll.Kind, options: List<String>, asked: List<String>, closed: Boolean = false) =
            Poll(id, kind, "Question $id", options, false, asked, asked + "adult2", null, null, closed, null, null, "adult2", "Adult2", null)
        val now = Instant.parse("2026-11-16T10:00:00Z")
        val dates = poll("p1", Poll.Kind.Date, listOf(today.plusDays(9).toString(), "${today.plusDays(3)} 12:30"), listOf(me.id))
        val free = poll("p2", Poll.Kind.Choice, listOf("Pizza", "Crêpes"), listOf(me.id))
        val voted = poll("p3", Poll.Kind.Choice, listOf("A", "B"), listOf(me.id))
        val notMe = poll("p4", Poll.Kind.Choice, listOf("A", "B"), listOf("kid1"))
        val over = poll("p5", Poll.Kind.Choice, listOf("A", "B"), listOf(me.id), closed = true)
        val votes = mapOf("p3" to listOf(PollVote(me.id, choices = listOf(0), votedBy = me.id)))
        val shown = pollsToVote(me, listOf(dates, free, voted, notMe, over), votes, now, today)
        assertEquals(listOf("p1", "p2"), shown.map { it.poll.id })
        assertEquals(today.plusDays(3), shown[0].date)
        assertEquals(today, shown[1].date)
    }

    @Test
    fun `a poll where I voted stays with its leader until its end, then two days with its result`() {
        val now = Instant.parse("2026-11-16T10:00:00Z")
        fun poll(id: String, closesAt: Instant?, closed: Boolean = false, chosen: Int? = null) =
            Poll(id, Poll.Kind.Choice, "Question $id", listOf("Pizza", "Crêpes"), false, listOf(me.id), listOf(me.id), null, closesAt, closed, chosen, null, "adult2", "Adult2", null)
        val open = poll("p1", now.plusSeconds(86_400))
        val ended = poll("p2", now.minusSeconds(86_400))
        val longAgo = poll("p3", now.minusSeconds(3 * 86_400))
        val closedByHand = poll("p4", null, closed = true)
        val notVoted = poll("p5", now.plusSeconds(86_400))
        fun vote(member: String, choice: Int) = PollVote(member, choices = listOf(choice), votedBy = member)
        val votes = mapOf(
            "p1" to listOf(vote(me.id, 1), vote("adult2", 1), vote("kid1", 0)),
            "p2" to listOf(vote(me.id, 0)),
            "p3" to listOf(vote(me.id, 0)),
            "p4" to listOf(vote(me.id, 0)),
        )
        val shown = pollsVoted(me, listOf(open, ended, longAgo, closedByHand, notVoted), votes, now)
        assertEquals(listOf("p2", "p1"), shown.map { it.poll.id })
        assertTrue(shown[0].over)
        assertEquals(listOf(1), shown[1].leaders)
        assertEquals(2, shown[1].leaderVotes)
        assertTrue(!shown[1].over)
        // The one I voted on no longer asks me, but stays on the Accueil.
        assertTrue(pollsToVote(me, listOf(open), votes, now, today).isEmpty())
        val chosen = pollsVoted(me, listOf(poll("p6", now.minusSeconds(3600), closed = true, chosen = 0)), mapOf("p6" to listOf(vote(me.id, 1))), now)
        assertEquals(listOf(0), chosen.single().leaders)
    }

    @Test
    fun `the polls have their own block, shown only with a poll to show`() {
        val now = Instant.parse("2026-11-16T10:00:00Z")
        val poll = Poll("p1", Poll.Kind.Choice, "Question", listOf("A", "B"), false, listOf(me.id), listOf(me.id), null, null, false, null, null, "adult2", "Adult2", null)
        val toVote = pollsToVote(me, listOf(poll), emptyMap(), now, today)
        val withPoll = homeState(me, family, today, emptyList(), emptyMap(), emptyList(), toVote, pollsOn = true)
        assertTrue(withPoll.todos.isEmpty())
        assertEquals(listOf("p1"), withPoll.pollsToVote.map { it.poll.id })
        assertTrue(withPoll.showsPolls)
        val off = homeState(me, family, today, emptyList(), emptyMap(), emptyList(), toVote, pollsOn = false)
        assertTrue(!off.showsPolls)
        val none = homeState(me, family, today, emptyList(), emptyMap(), emptyList(), emptyList(), pollsOn = true)
        assertTrue(none.canAskPoll)
        assertTrue(!none.showsPolls)
    }
}
