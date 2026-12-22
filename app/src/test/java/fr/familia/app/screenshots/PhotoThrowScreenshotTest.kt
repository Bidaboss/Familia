package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.photothrow.AskSheet
import fr.familia.app.feature.photothrow.Sparkles
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Lancer une photo (PRODUIT-10): the sheets B and G at 100 % and 200 %, the stars still. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class PhotoThrowScreenshotTest {

    @Test
    fun welcome() = sheet("lancer_g_une_seule_fois", 1f, R.string.photo_throw_welcome_title, R.string.photo_throw_welcome_body)

    @Test
    fun welcomeBigText() = sheet("lancer_g_texte_200", 2f, R.string.photo_throw_welcome_title, R.string.photo_throw_welcome_body)

    @Test
    fun ask() = sheet("lancer_b_premiere_fois", 1f, R.string.photo_throw_ask_title, R.string.photo_throw_ask_body)

    @Test
    fun askBigText() = sheet("lancer_b_texte_130", 1.3f, R.string.photo_throw_ask_title, R.string.photo_throw_ask_body)

    /** GAZ-101 (AUDIT-36): the words scroll, « Pas maintenant » stays on screen. */
    @Test
    fun askLargestText() = sheet("lancer_b_texte_200", 2f, R.string.photo_throw_ask_title, R.string.photo_throw_ask_body)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun askNarrowLargestText() = sheet("lancer_b_320dp_texte_200", 2f, R.string.photo_throw_ask_title, R.string.photo_throw_ask_body)

    private fun sheet(name: String, scale: Float, title: Int, body: Int) = capture(name, scale) {
        Box(Modifier.fillMaxSize().background(Fam.TripNavy)) {
            Sparkles(Modifier.fillMaxSize(), still = true)
            AskSheet(
                title = stringResource(title),
                body = stringResource(body),
                onAllow = {},
                onNotNow = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    private fun capture(name: String, scale: Float, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { content() }
            }
        }
    }
}
