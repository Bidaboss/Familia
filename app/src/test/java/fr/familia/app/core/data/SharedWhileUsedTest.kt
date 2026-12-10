package fr.familia.app.core.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SharedWhileUsedTest {

    @Test
    fun manyScreensShareOneListenerThatStopsAfterTheLastOneLeaves() = runTest {
        var listens = 0
        val source = MutableStateFlow(1)
        val shared = source.onStart { listens++ }.sharedWhileUsed(backgroundScope, lingerMillis = 1_000)

        val a = shared.launchIn(backgroundScope)
        val b = shared.launchIn(backgroundScope)
        runCurrent()
        assertEquals(1, listens)
        assertEquals(1, shared.first())

        // From one screen to the next: still the same listener.
        a.cancel()
        b.cancel()
        advanceTimeBy(500)
        val c = shared.launchIn(backgroundScope)
        runCurrent()
        assertEquals(1, listens)

        // Everyone gone for longer than the linger: the next screen listens again.
        c.cancel()
        advanceTimeBy(1_500)
        shared.launchIn(backgroundScope)
        runCurrent()
        assertEquals(2, listens)
    }

    @Test
    fun anErrorReachesTheScreenThenTheSourceIsTriedAgain() = runTest {
        var tries = 0
        val shared = flow {
            tries++
            if (tries == 1) throw IllegalStateException("refusé")
            emit("famille")
        }.sharedWhileUsed(backgroundScope, retryMillis = 1_000)

        var failed = false
        shared.catch { failed = true }.launchIn(backgroundScope)
        runCurrent()
        assertTrue(failed)

        advanceTimeBy(1_500)
        assertEquals("famille", shared.first())
        assertEquals(2, tries)
    }

    @Test
    fun aScreenOpenedDuringTheWaitGetsTheNextAnswerNotTheOldError() = runTest {
        var tries = 0
        val shared = flow {
            tries++
            if (tries == 1) throw IllegalStateException("refusé")
            emit("famille")
        }.sharedWhileUsed(backgroundScope, retryMillis = 1_000)

        // The first screen gets the error and shows its own state; the source lingers and tries again.
        shared.catch { }.launchIn(backgroundScope)
        runCurrent()
        advanceTimeBy(300)

        var failedLater = false
        var got: String? = null
        backgroundScope.launch { shared.catch { failedLater = true }.collect { got = it } }
        runCurrent()
        assertTrue(!failedLater && got == null)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals("famille", got)
        assertTrue(!failedLater)
    }
}
