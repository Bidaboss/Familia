package fr.familia.app.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.tales.TaleRevealDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * « Dévoiler l'histoire ? » (Kévin 20/12, maquette tuile-histoire-FIGE-v2 état 5): the common window
 * before every « Dévoiler », « Annuler » then « Dévoiler » filled, the number of sentences in its
 * words. A window is its own screen: captured with the whole screen, at 100 and 200 %.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class TaleConfirmScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun confirmation(name: String, scale: Float) {
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    TaleRevealDialog(count = 4, onConfirm = {}, onDismiss = {})
                }
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun confirmation100() = confirmation("tale_confirmation_100", 1f)

    @Test
    fun confirmation200() = confirmation("tale_confirmation_200", 2f)
}
