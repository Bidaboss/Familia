package fr.familia.app.feature.tales

import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleBallotEnd
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.TaleVoice
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import fr.familia.app.core.model.TaleResult
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TaleSheetViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val small = Member("c", "Jules", null, null, "h1", MemberProfile.ChildWithoutApp, false, listOf("a"), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(me, small))
    private val starters = listOf("Un", "Deux", "Trois", "Quatre")

    private fun vm(tales: FakeTales) = TaleSheetViewModel(tales, FakeMembers(family), "a", starters, pick = { it.take(3) })

    private fun ready(vm: TaleSheetViewModel) = vm.uiState.value as TaleSheetUiState.Ready

    private fun kotlinx.coroutines.test.TestScope.watch(vm: TaleSheetViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
    }

    @Test
    fun `without a story, the volet begins one with three beginnings`() = runTest {
        val vm = vm(FakeTales())
        watch(vm)
        val state = ready(vm)
        assertNull(state.open)
        assertEquals(listOf("Un", "Deux", "Trois"), state.starters)
        assertEquals(listOf(small), state.children)
        vm.choose("Deux")
        assertEquals("Deux", ready(vm).text)
        assertEquals("Deux", ready(vm).chosen)
    }

    @Test
    fun `an empty sentence is not sent and says why`() = runTest {
        val tales = FakeTales()
        val vm = vm(tales)
        watch(vm)
        assertFalse(ready(vm).canSend)
        vm.send()
        assertTrue(ready(vm).emptyTouched)
        assertTrue(tales.calls.isEmpty())
    }

    @Test
    fun `beginning a story sends the cleaned sentence then closes`() = runTest {
        val tales = FakeTales()
        val vm = vm(tales)
        watch(vm)
        vm.setText("Un matin,\nle chat avait disparu. ")
        vm.send()
        assertEquals(listOf("start:Un matin, le chat avait disparu."), tales.calls)
        assertEquals(TaleSheetUiState.Done, vm.uiState.value)
    }

    @Test
    fun `the next sentence carries the count seen, and someone faster keeps my text`() = runTest {
        val tales = FakeTales()
        tales.latest.value = listOf(tale(count = 4))
        val vm = vm(tales)
        watch(vm)
        vm.setText("Mais la boussole indiquait la cuisine")
        tales.next = TaleResult.Moved(5, "Une autre suite.")
        vm.send()
        assertEquals(listOf("write:t1:Mais la boussole indiquait la cuisine:4:null"), tales.calls)
        val state = ready(vm)
        assertTrue(state.moved)
        assertEquals("Mais la boussole indiquait la cuisine", state.text)
    }

    @Test
    fun `one of the two last authors waits and cannot send`() = runTest {
        val tales = FakeTales()
        tales.latest.value = listOf(tale(count = 4))
        tales.mine.value = TaleMine(lastAt = 4)
        val vm = vm(tales)
        watch(vm)
        assertEquals(2, ready(vm).wait)
        vm.setText("Encore moi")
        assertFalse(ready(vm).canSend)
    }

    @Test
    fun `writing for a child goes with the child, who may still have to wait`() = runTest {
        val tales = FakeTales()
        tales.latest.value = listOf(tale(count = 4))
        tales.mine.value = TaleMine(lastAt = 4)
        val vm = vm(tales)
        watch(vm)
        vm.writeFor("c")
        assertEquals(0, ready(vm).wait)
        vm.setText("Le chat a ri")
        tales.next = TaleResult.Wait(1)
        vm.send()
        assertEquals(listOf("write:t1:Le chat a ri:4:c"), tales.calls)
        assertEquals(1, ready(vm).childWait)
    }

    @Test
    fun `a failure keeps the text and says so`() = runTest {
        val tales = FakeTales()
        tales.fails = true
        val vm = vm(tales)
        watch(vm)
        vm.setText("Il neigeait")
        vm.send()
        val state = ready(vm)
        assertTrue(state.failed)
        assertFalse(state.sending)
        assertEquals("Il neigeait", state.text)
        assertTrue(vm.hasChanges)
    }

    @Test
    fun `a text over 200 characters is not taken`() = runTest {
        val vm = vm(FakeTales())
        watch(vm)
        vm.setText("a".repeat(201))
        assertEquals("", ready(vm).text)
    }

    private val ending = tale(count = 30).copy(status = TaleStatus.Ending, votingAt = Instant.parse("2026-12-28T08:00:00Z"))

    @Test
    fun `while the ends are written, the volet sends my end, or the child's`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(ending)))
        val vm = vm(tales)
        watch(vm)
        assertEquals(TaleStatus.Ending, ready(vm).status)
        assertEquals(0, ready(vm).wait)
        vm.setText("Et ils rentrèrent\nà la maison.")
        vm.send()
        assertEquals(listOf("writeEnd:t1:Et ils rentrèrent à la maison.:null"), tales.calls)
        tales.calls.clear()
    }

    @Test
    fun `an end already written fills the field, the child's too`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(ending)), MutableStateFlow(TaleMine(end = "Ma fin.", endKey = "k1", kids = mapOf("c" to TaleVoice("Sa fin.", "k2")))))
        val vm = vm(tales)
        watch(vm)
        assertEquals("Ma fin.", ready(vm).text)
        vm.writeFor("c")
        assertEquals("Sa fin.", ready(vm).text)
        vm.setText("Sa nouvelle fin.")
        vm.send()
        assertEquals(listOf("writeEnd:t1:Sa nouvelle fin.:c"), tales.calls)
    }

    @Test
    fun `the vote never takes my own end, the one touched is sent`() = runTest {
        val ends = listOf(TaleBallotEnd("k1", "Ma fin."), TaleBallotEnd("k2", "Une autre."), TaleBallotEnd("k3", "Encore une."))
        val voting = ending.copy(status = TaleStatus.Voting, ends = ends)
        val tales = FakeTales(MutableStateFlow(listOf(voting)), MutableStateFlow(TaleMine(end = "Ma fin.", endKey = "k1")))
        val vm = vm(tales)
        watch(vm)
        assertEquals(ends.toSet(), ready(vm).ballot.toSet())
        assertFalse(ready(vm).canSend)
        vm.send()
        assertTrue(ready(vm).pickTouched)
        vm.pick("k1")
        assertNull(ready(vm).picked)
        vm.pick("k3")
        assertTrue(ready(vm).canSend)
        vm.send()
        assertEquals(listOf("vote:t1:k3:null"), tales.calls)
    }

    @Test
    fun `a vote already given is shown, and the child's end is not theirs to choose`() = runTest {
        val ends = listOf(TaleBallotEnd("k1", "Ma fin."), TaleBallotEnd("k2", "Sa fin."))
        val voting = ending.copy(status = TaleStatus.Voting, ends = ends)
        val tales = FakeTales(MutableStateFlow(listOf(voting)), MutableStateFlow(TaleMine(endKey = "k1", vote = "k2", kids = mapOf("c" to TaleVoice(endKey = "k2")))))
        val vm = vm(tales)
        watch(vm)
        // My vote is given, the child's is not: the volet opens on the child (retour du 29/12).
        assertEquals("c", ready(vm).forId)
        vm.writeFor(null)
        assertEquals("k2", ready(vm).picked)
        vm.writeFor("c")
        assertEquals("k2", ready(vm).ownKey)
        assertNull(ready(vm).picked)
        vm.pick("k2")
        assertNull(ready(vm).picked)
        vm.pick("k1")
        vm.send()
        assertEquals(listOf("vote:t1:k1:c"), tales.calls)
    }

    @Test
    fun `the time passed under the fingers is said, nothing lost`() = runTest {
        val latest = MutableStateFlow(listOf(ending))
        val tales = FakeTales(latest)
        val vm = vm(tales)
        watch(vm)
        latest.value = listOf(ending.copy(status = TaleStatus.Voting, ends = listOf(TaleBallotEnd("k1", "Une fin."))))
        assertTrue(ready(vm).closed)
    }

    private val threeEnds = listOf(TaleBallotEnd("k1", "Une fin."), TaleBallotEnd("k2", "Une autre."), TaleBallotEnd("k3", "Encore une."))
    private val threeEndsVoting = ending.copy(status = TaleStatus.Voting, ends = threeEnds)

    @Test
    fun `after my vote, the volet stays open for the child's, then closes`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(threeEndsVoting)), MutableStateFlow(TaleMine()))
        val vm = vm(tales)
        watch(vm)
        assertNull(ready(vm).forId)
        vm.pick("k3")
        vm.send()
        val next = ready(vm)
        assertTrue(next.saved)
        assertEquals("c", next.forId)
        assertNull(next.picked)
        assertFalse(next.sending)
        // The phone hears of my vote only now: nothing moves.
        tales.mine.value = TaleMine(vote = "k3")
        assertEquals("c", ready(vm).forId)
        vm.pick("k2")
        vm.send()
        assertEquals(listOf("vote:t1:k3:null", "vote:t1:k2:c"), tales.calls)
        assertEquals(TaleSheetUiState.Done, vm.uiState.value)
    }

    @Test
    fun `the child's vote given first leaves mine`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(threeEndsVoting)), MutableStateFlow(TaleMine()))
        val vm = vm(tales)
        watch(vm)
        vm.writeFor("c")
        vm.pick("k2")
        vm.send()
        assertTrue(ready(vm).saved)
        assertNull(ready(vm).forId)
    }

    @Test
    fun `my vote heard while I choose does not move my choice to the child`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(threeEndsVoting)), MutableStateFlow(TaleMine()))
        val vm = vm(tales)
        watch(vm)
        vm.pick("k3")
        tales.mine.value = TaleMine(vote = "k1")
        assertNull(ready(vm).forId)
        assertEquals("k3", ready(vm).picked)
    }

    @Test
    fun `after my end, the volet asks for the child's with an empty field`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(ending)), MutableStateFlow(TaleMine()))
        val vm = vm(tales)
        watch(vm)
        vm.setText("Ma fin.")
        vm.send()
        assertTrue(ready(vm).saved)
        assertEquals("c", ready(vm).forId)
        assertEquals("", ready(vm).text)
        vm.setText("Sa fin.")
        vm.send()
        assertEquals(listOf("writeEnd:t1:Ma fin.:null", "writeEnd:t1:Sa fin.:c"), tales.calls)
        assertEquals(TaleSheetUiState.Done, vm.uiState.value)
    }

    @Test
    fun `a vote that fails stays on the same voice`() = runTest {
        val tales = FakeTales(MutableStateFlow(listOf(threeEndsVoting)), MutableStateFlow(TaleMine()))
        tales.fails = true
        val vm = vm(tales)
        watch(vm)
        vm.pick("k3")
        vm.send()
        assertTrue(ready(vm).failed)
        assertFalse(ready(vm).saved)
        assertNull(ready(vm).forId)
        assertEquals("k3", ready(vm).picked)
    }
}
