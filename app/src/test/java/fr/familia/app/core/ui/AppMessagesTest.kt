package fr.familia.app.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The messages in place of the Toasts (audit design du 11/12): the area on top shows them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AppMessagesTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a message goes to the area on top, then back to the app once the window closes`() {
        val app = SnackbarHostState()
        val window = SnackbarHostState()
        var open by mutableStateOf(true)
        compose.setContent {
            FamiliaTheme {
                AppMessages.Register(app)
                if (open) AppMessages.Register(window)
            }
        }
        compose.runOnIdle { AppMessages.say("Pas de réseau") }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("Pas de réseau", window.currentSnackbarData?.visuals?.message)
            assertNull(app.currentSnackbarData)
        }

        compose.runOnIdle { open = false }
        compose.waitForIdle()
        compose.runOnIdle { AppMessages.say("C'est enregistré") }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals("C'est enregistré", app.currentSnackbarData?.visuals?.message) }
    }

    @Test
    fun `a full-screen window shows its message over it`() {
        compose.setContent { FamiliaTheme { WithMessages { } } }
        compose.runOnIdle { AppMessages.say("Le partage n'a pas marché") }
        compose.onNodeWithText("Le partage n'a pas marché").assertIsDisplayed()
    }

    @Test
    fun `with no message area on screen, nothing happens`() {
        compose.setContent { FamiliaTheme { remember { 0 } } }
        compose.runOnIdle { AppMessages.say("Rien") }
    }
}
