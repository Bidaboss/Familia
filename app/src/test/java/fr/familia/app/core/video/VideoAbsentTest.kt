package fr.familia.app.core.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class VideoAbsentTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the phone that still has the video offers to send it`() {
        var sends = 0
        compose.setContent {
            FamiliaTheme { Box(Modifier.background(Fam.PhotoShade)) { VideoAbsent(VideoAbsence.Failed, onSendNow = { sends++ }) } }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/video_pas_partie.png")
        compose.onNodeWithText("Ta vidéo n’est pas partie. Elle est gardée sur ton téléphone : réessaie.").assertIsDisplayed()
        compose.onNodeWithText("Envoyer maintenant").performClick()
        assertEquals(1, sends)
    }

    @Test
    fun `the others are told it has not arrived, with nothing to touch`() {
        compose.setContent { VideoAbsent(VideoAbsence.Elsewhere, onSendNow = null) }
        compose.onNodeWithText("La vidéo n’est pas encore arrivée", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Envoyer maintenant").assertDoesNotExist()
    }
}
