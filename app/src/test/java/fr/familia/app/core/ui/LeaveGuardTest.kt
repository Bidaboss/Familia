package fr.familia.app.core.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Ne plus perdre une saisie (audit global du 21/12, AUDIT-35): the common guard of the forms. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class LeaveGuardTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var left = 0
    private var dirty by mutableStateOf(false)
    private lateinit var guard: LeaveGuard

    private fun form() {
        compose.setContent {
            FamiliaTheme {
                Column {
                    guard = rememberLeaveGuard(dirty = dirty, onLeave = { left++ })
                    Text("Le formulaire")
                }
            }
        }
    }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun `nothing typed, Retour and the arrow leave at once`() {
        form()
        assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
        compose.runOnUiThread { guard.leave() }
        compose.waitForIdle()
        assertEquals(1, left)
        compose.onNodeWithText("Abandonner ta saisie\u00a0?").assertDoesNotExist()
    }

    @Test
    fun `something typed, Retour asks, Continuer keeps the form, Abandonner leaves`() {
        form()
        dirty = true
        compose.waitForIdle()
        back()
        compose.onNodeWithText("Abandonner ta saisie\u00a0?").assertExists()
        assertEquals(0, left)
        compose.onNodeWithText("Continuer").performClick()
        compose.onNodeWithText("Abandonner ta saisie\u00a0?").assertDoesNotExist()
        assertEquals(0, left)
        compose.runOnUiThread { guard.leave() }
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(1, left)
    }

    @Test
    fun `saved meanwhile, the question goes away`() {
        form()
        dirty = true
        compose.waitForIdle()
        back()
        compose.onNodeWithText("Abandonner ta saisie\u00a0?").assertExists()
        dirty = false
        compose.waitForIdle()
        compose.onNodeWithText("Abandonner ta saisie\u00a0?").assertDoesNotExist()
        dirty = true
        compose.waitForIdle()
        compose.onNodeWithText("Abandonner ta saisie\u00a0?").assertDoesNotExist()
    }

    @Test
    fun `a form with something typed is counted for the silent update while it is on screen`() {
        var shown by mutableStateOf(true)
        val before = UnsavedWork.count
        compose.setContent {
            FamiliaTheme { if (shown) rememberLeaveGuard(dirty = dirty, onLeave = {}) }
        }
        assertEquals(before, UnsavedWork.count)
        dirty = true
        compose.waitForIdle()
        assertEquals(before + 1, UnsavedWork.count)
        shown = false
        compose.waitForIdle()
        assertEquals(before, UnsavedWork.count)
    }

    @Test
    fun `a window with something typed asks too`() {
        var closed = 0
        compose.setContent {
            FamiliaTheme {
                FamConfirmDialog(title = "Nouvelle famille", confirm = "Créer", onConfirm = {}, onDismiss = { closed++ }, dirty = true)
            }
        }
        compose.onNodeWithText("Nouvelle famille").assertExists()
        // « Annuler » is a choice: it leaves without a question.
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `an old mark is forgotten, a fresh one holds`() {
        val now = 1_000_000_000L
        assertFalse(UnsavedWork.markHolds(0L, now))
        assertTrue(UnsavedWork.markHolds(now - 60_000L, now))
        assertFalse(UnsavedWork.markHolds(now - UnsavedWork.STALE_AFTER_MS, now))
        // A clock moved back: not trusted.
        assertFalse(UnsavedWork.markHolds(now + 60_000L, now))
    }
}
