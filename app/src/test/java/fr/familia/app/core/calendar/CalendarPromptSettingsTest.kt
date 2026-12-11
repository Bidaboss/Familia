package fr.familia.app.core.calendar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Récit 152: the setting and the events already offered stay on the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarPromptSettingsTest {

    private fun settings() = CalendarPromptSettings(RuntimeEnvironment.getApplication())

    @Test
    fun `on by default, and Ne plus proposer is kept`() {
        assertTrue(settings().enabled)
        settings().enabled = false
        assertFalse(settings().enabled)
        // Turned back on from the account sheet.
        settings().enabled = true
        assertTrue(settings().enabled)
    }

    @Test
    fun `an event offered is remembered`() {
        assertFalse(settings().wasOffered("e1"))
        settings().markOffered("e1")
        assertTrue(settings().wasOffered("e1"))
        assertFalse(settings().wasOffered("e2"))
    }

    @Test
    fun `only the most recent events are kept`() {
        val store = settings()
        (1..205).forEach { store.markOffered("e$it") }
        assertFalse(store.wasOffered("e1"))
        assertFalse(store.wasOffered("e5"))
        assertTrue(store.wasOffered("e6"))
        assertTrue(store.wasOffered("e205"))
    }
}
