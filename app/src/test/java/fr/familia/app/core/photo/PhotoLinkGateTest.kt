package fr.familia.app.core.photo

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The photo touched asks its link before the thumbnails of the grid. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoLinkGateTest {

    private val asked = mutableListOf<String>()
    private val answers = HashMap<String, CompletableDeferred<Unit>>()

    private fun TestScope.ask(gate: PhotoLinkGate, name: String, turn: PhotoTurn) = launch {
        gate.run(turn) {
            asked += name
            answers.getOrPut(name) { CompletableDeferred() }.await()
        }
    }

    private fun TestScope.answer(name: String) {
        answers.getValue(name).complete(Unit)
        runCurrent()
    }

    @Test
    fun `the photo touched does not wait for the grid`() = runTest {
        val gate = PhotoLinkGate(slots = 4, scope = backgroundScope)
        val grid = (1..30).map { ask(gate, "thumb$it", PhotoTurn.Normal) }
        runCurrent()
        assertEquals(4, asked.size)
        val touched = ask(gate, "big", PhotoTurn.Now)
        runCurrent()
        assertEquals("big", asked.last())
        (grid + touched).forEach { it.cancel() }
    }

    @Test
    fun `a photo never seen goes before a link already known`() = runTest {
        val gate = PhotoLinkGate(slots = 1, scope = backgroundScope)
        ask(gate, "first", PhotoTurn.Later)
        ask(gate, "known", PhotoTurn.Later)
        ask(gate, "new", PhotoTurn.Normal)
        runCurrent()
        answer("first")
        answer("new")
        answer("known")
        assertEquals(listOf("first", "new", "known"), asked)
    }

    @Test
    fun `a screen that leaves gives its place back only once Firebase has answered`() = runTest {
        val gate = PhotoLinkGate(slots = 1, scope = backgroundScope)
        val gone = ask(gate, "gone", PhotoTurn.Normal)
        val waiting = ask(gate, "waiting", PhotoTurn.Normal)
        ask(gate, "next", PhotoTurn.Normal)
        runCurrent()
        gone.cancel()
        waiting.cancel()
        runCurrent()
        assertEquals(listOf("gone"), asked)
        answer("gone")
        assertEquals(listOf("gone", "next"), asked)
        answer("next")
    }

    @Test
    fun `a place given to a screen that leaves goes to the next one`() = runTest {
        // Unconfined: the answer gives the place at once, before the screen that waits resumes.
        val gate = PhotoLinkGate(slots = 1, scope = backgroundScope + UnconfinedTestDispatcher(testScheduler))
        ask(gate, "first", PhotoTurn.Normal)
        val leaving = ask(gate, "leaving", PhotoTurn.Normal)
        ask(gate, "next", PhotoTurn.Normal)
        runCurrent()
        answers.getValue("first").complete(Unit)
        leaving.cancel()
        runCurrent()
        assertEquals(listOf("first", "next"), asked)
        answer("next")
    }

    @Test
    fun `a failure frees its place`() = runTest {
        val gate = PhotoLinkGate(slots = 1, scope = backgroundScope + SupervisorJob())
        val failed = runCatching { gate.run(PhotoTurn.Normal) { error("offline") } }
        assertEquals("offline", failed.exceptionOrNull()?.message)
        assertEquals("ok", gate.run(PhotoTurn.Later) { "ok" })
    }
}
