package fr.familia.app.core.family

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Retour d'essai (07/12): a restart on another family never replays the opening animation. */
class FamilyRestartStartTest {
    @Test
    fun `the welcome plays on a real opening when Longue is chosen`() {
        assertTrue(playsWelcome(longChosen = true, familyRestart = false))
    }

    @Test
    fun `the welcome never plays on a restart for another family`() {
        assertFalse(playsWelcome(longChosen = true, familyRestart = true))
        assertFalse(playsWelcome(longChosen = false, familyRestart = true))
    }

    @Test
    fun `the restart mark is read once`() {
        FamilyRestartStart.consume()
        assertFalse(FamilyRestartStart.consume())
        FamilyRestartStart.mark()
        assertTrue(FamilyRestartStart.consume())
        assertFalse(FamilyRestartStart.consume())
    }
}
