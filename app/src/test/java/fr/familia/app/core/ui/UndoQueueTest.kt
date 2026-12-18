package fr.familia.app.core.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** « … · Annuler » (AUDIT-24): shown done at once, sent only once « Annuler » is no longer offered. */
@OptIn(ExperimentalCoroutinesApi::class)
class UndoQueueTest {

    private val scope = TestScope(StandardTestDispatcher())
    private val sent = mutableListOf<String>()

    private fun queue(onFailure: () -> Unit = {}) = UndoQueue<String>(scope, millis = 1_000, onFailure = onFailure, late = scope)

    @Test
    fun `shown pending at once, sent after the delay`() {
        val queue = queue()
        queue.start("a") { sent += "a" }
        assertEquals(setOf("a"), queue.pending.value)
        scope.advanceTimeBy(999)
        scope.runCurrent()
        assertTrue(sent.isEmpty())
        scope.advanceTimeBy(2)
        scope.runCurrent()
        assertEquals(listOf("a"), sent)
        assertTrue(queue.pending.value.isEmpty())
        assertFalse("too late: already sent", queue.undo("a"))
    }

    @Test
    fun `undo in time sends nothing`() {
        val queue = queue()
        queue.start("a") { sent += "a" }
        assertTrue(queue.undo("a"))
        assertTrue(queue.pending.value.isEmpty())
        scope.advanceTimeBy(5_000)
        scope.runCurrent()
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `the same gesture twice is sent once`() {
        val queue = queue()
        queue.start("a") { sent += "a" }
        queue.start("a") { sent += "a again" }
        scope.advanceTimeBy(1_001)
        scope.runCurrent()
        assertEquals(listOf("a"), sent)
    }

    @Test
    fun `leaving the screen sends what waits, right away`() {
        val queue = queue()
        queue.start("a") { sent += "a" }
        queue.start("b") { sent += "b" }
        queue.flush()
        scope.runCurrent()
        assertEquals(listOf("a", "b"), sent)
        assertTrue(queue.pending.value.isEmpty())
        assertFalse(queue.undo("a"))
    }

    @Test
    fun `a send that fails is told`() {
        var failed = false
        val queue = queue(onFailure = { failed = true })
        queue.start("a") { error("hors ligne") }
        scope.advanceTimeBy(1_001)
        scope.runCurrent()
        assertTrue(failed)
    }
}
