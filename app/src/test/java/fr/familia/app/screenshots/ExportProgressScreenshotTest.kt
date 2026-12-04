package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.export.ExportScreen
import fr.familia.app.feature.export.ExportUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The backup screen while it saves, at 200 % font. Its wheel turns forever: captured like the other
 * screens, the capture waited for it to stop and took 18 minutes of the CI on its own (04/12). Here the
 * clock moves only when told to, so the capture is taken after half a second, as on a phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ExportProgressScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(fontScale = 2f)
    fun exportFontScale200() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FamiliaTheme { Surface { ExportScreen(ExportUiState.Exporting, onExport = {}, onBack = {}) } }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/sauvegarde_police_200.png")
    }
}
