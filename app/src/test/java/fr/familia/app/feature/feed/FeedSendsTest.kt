package fr.familia.app.feature.feed

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.publish.PendingGazetteSend
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The publications on their way at the top of the gazette (12/12): progress, then « Réessayer » or « Retirer ». */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class FeedSendsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a send on its way tells its progress and offers nothing to touch`() {
        compose.setContent {
            FamiliaTheme { FeedSends(listOf(PendingGazetteSend("p1", BackgroundSendState.Sending(0.42f))), {}, {}) }
        }
        compose.onNodeWithText("Ta publication part…").assertExists()
        compose.onNodeWithText("Envoi des photos\u00A0: 42 %. Tu peux aller où tu veux.").assertExists()
        compose.onAllNodesWithText("Réessayer").assertCountEquals(0)
    }

    @Test
    fun `a failed send can be tried again or removed`() {
        val retried = mutableListOf<String>()
        val removed = mutableListOf<String>()
        compose.setContent {
            FamiliaTheme {
                FeedSends(listOf(PendingGazetteSend("p1", BackgroundSendState.Failed(BackgroundSendFailure.Failed))), { retried += it }, { removed += it })
            }
        }
        compose.onNodeWithText("Ta publication n’est pas partie, réessaie").assertExists()
        compose.onNodeWithText("Réessayer").performClick()
        compose.onNodeWithText("Retirer").performClick()
        assertEquals(listOf("p1"), retried)
        assertEquals(listOf("p1"), removed)
    }

    @Test
    fun `refused photos can only be removed`() {
        compose.setContent {
            FamiliaTheme { FeedSends(listOf(PendingGazetteSend("p1", BackgroundSendState.Failed(BackgroundSendFailure.Refused))), {}, {}) }
        }
        compose.onNodeWithText("Familia a refusé ses photos.").assertExists()
        compose.onAllNodesWithText("Réessayer").assertCountEquals(0)
        compose.onNodeWithText("Retirer").assertExists()
    }
}
