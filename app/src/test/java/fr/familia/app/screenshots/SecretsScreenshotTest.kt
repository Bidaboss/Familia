package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.feature.defis.tree.DefiAnimal
import fr.familia.app.feature.members.admin.AdministrationScreen
import fr.familia.app.feature.members.admin.previewAdministrationState
import fr.familia.app.feature.secrets.BirthdayCake
import fr.familia.app.feature.secrets.RainKind
import fr.familia.app.feature.secrets.SecretFrame
import fr.familia.app.feature.secrets.SecretShow
import fr.familia.app.feature.secrets.ShakeShowChoice
import fr.familia.app.feature.members.admin.ShakeShowSection
import fr.familia.app.R
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.airbnb.lottie.LottieCompositionFactory
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Secousse surprise and the secrets (récit 159 ter): one frame of each show over a calm background
 * standing for the photo of the Accueil, the cake lit and blown, and the page « Surprises cachées ».
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class SecretsScreenshotTest {

    @Test
    fun snow() = frame("secret_pluie_neige", SecretShow.Rain(RainKind.Snow, DefiAnimal.PENGUIN, 7), 0.45f)

    @Test
    fun leaves() = frame("secret_pluie_feuilles", SecretShow.Rain(RainKind.Leaves, DefiAnimal.SQUIRREL, 7), 0.45f)

    @Test
    fun bubbles() = frame("secret_pluie_bulles", SecretShow.Rain(RainKind.Bubbles, DefiAnimal.FLAMINGO, 7), 0.45f)

    @Test
    fun petals() = frame("secret_pluie_petales", SecretShow.Rain(RainKind.Petals, DefiAnimal.BIRD, 7), 0.45f)

    @Test
    fun confetti() = frame("secret_pluie_confettis", SecretShow.Rain(RainKind.Confetti, DefiAnimal.PANDA, 7), 0.45f)

    @Test
    fun stillSnow() = frame("secret_pluie_animations_coupees", SecretShow.Rain(RainKind.Snow, DefiAnimal.PENGUIN, 7), 0.5f, still = true)

    @Test
    fun santaRising() = santa("secret_pere_noel_arrive", 0.08f)

    @Test
    fun santaRiding() = santa("secret_pere_noel_licorne", 0.5f)

    @Test
    fun leavesFall() = frame("secret_logo_feuilles", SecretShow.Bloom(3), 0.25f)

    @Test
    fun blooms() = frame("secret_logo_fleurs", SecretShow.Bloom(3), 0.65f)

    @Test
    fun dizzy() = frame("secret_tournis", SecretShow.Dizzy, 0.3f)

    @Test
    fun snore() = frame("secret_tout_lu", SecretShow.Snore, 0.2f)

    @Test
    fun cake() = capture("secret_gateau_allume_souffle") {
        Row(Modifier.background(Color(0xFFFFE7D6)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            BirthdayCake()
            BirthdayCake(blownAt = 0.4f)
            BirthdayCake(blownAt = 1f)
        }
    }

    @Test
    fun adminPage() = capture("secret_administration_surprises_cachees") { admin("Secrets") }

    @Test
    fun adminHome() = capture("secret_administration_accueil_admin") { admin("Home") }

    @Composable
    private fun admin(page: String) {
        CompositionLocalProvider(LocalIsOwner provides true) {
            Surface {
                AdministrationScreen(
                    previewAdministrationState(),
                    onBack = {},
                    onRetry = {},
                    onSetChef = { _, _ -> },
                    onAddHousehold = {},
                    onDeleteHousehold = {},
                    onOpenExport = {},
                    shakeShow = { ShakeShowSection(ShakeShowChoice.Santa) {} },
                    initialPage = page,
                )
            }
        }
    }

    private fun santa(name: String, progress: Float) = capture(name) {
        val context = LocalContext.current
        val composition = remember { LottieCompositionFactory.fromRawResSync(context, R.raw.secret_santa_unicorn).value }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7FA7C4), Color(0xFFE9DCC7))))) {
            SecretFrame(SecretShow.Santa, progress, still = false, logo = null, santa = composition)
        }
    }

    private fun frame(name: String, show: SecretShow, progress: Float, still: Boolean = false) = capture(name) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7FA7C4), Color(0xFFE9DCC7))))) {
            SecretFrame(show, progress, still, logo = Offset(140f, 300f))
        }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme { content() }
        }
    }
}
