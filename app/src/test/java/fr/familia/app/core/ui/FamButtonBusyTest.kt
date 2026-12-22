package fr.familia.app.core.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A button that works keeps its words, says « en cours » and takes no second touch (AUDIT-32). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FamButtonBusyTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a busy button is not touched twice`() {
        var sent = 0
        compose.mainClock.autoAdvance = false // The wheel turns for ever.
        compose.setContent { FamiliaTheme { FormSubmitButton("Envoyer", { sent++ }, busy = true) } }
        compose.onNodeWithText("Envoyer")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "en cours"))
            .performClick()
        assertEquals(0, sent)
    }
}
