package fr.familia.app.screenshots

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.tales.TaleSkipDialog
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * « Passer à la fin ? » (concours de fins, maquette P): the common window before the admin's « Passer
 * à la fin », « Annuler » then « Passer à la fin » filled. A window is its own screen: captured with
 * the whole screen, at 100 and 200 %. A plain activity, not the compose rule: its test dispatcher
 * fails on exceptions left by other classes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class TaleConfirmScreenshotTest {

    private fun confirmation(name: String, scale: Float) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            FamiliaTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    TaleSkipDialog(onConfirm = {}, onDismiss = {})
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun confirmation100() = confirmation("tale_confirmation_100", 1f)

    @Test
    fun confirmation200() = confirmation("tale_confirmation_200", 2f)
}
