package fr.familia.app.screenshots

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ConfirmWindow
import fr.familia.app.feature.feedback.FeedbackFormScreen
import fr.familia.app.feature.feedback.FeedbackFormState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Ne plus perdre une saisie (audit global du 21/12, AUDIT-35): « Une idée ? Un souci ? » written,
 * sent, and the common question « Abandonner ta saisie ? », at 100, 130 and 200 % (REG-108). Fictional text.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class SaisiesScreenshotTest {

    private val written = FeedbackFormState(text = "Le bouton du planning est trop petit pour moi.")

    private val form: @Composable () -> Unit = {
        FeedbackFormScreen(written, onChoose = {}, onType = {}, onSend = {}, onBack = {})
    }

    private val sent: @Composable () -> Unit = {
        FeedbackFormScreen(written.copy(sent = true), onChoose = {}, onType = {}, onSend = {}, onBack = {})
    }

    private val question: @Composable () -> Unit = {
        ConfirmWindow(
            title = "Abandonner ta saisie\u00a0?",
            confirm = "Abandonner",
            onConfirm = {},
            onDismiss = {},
            body = "Ce que tu as écrit sera perdu.",
            dismiss = "Continuer",
            danger = true,
            confirmEnabled = true,
            filled = false,
            content = null,
        )
    }

    @Test
    fun feedbackForm() = capture("idee_souci_clair", form)

    @Test
    @Config(fontScale = 1.3f)
    fun feedbackForm130() = capture("idee_souci_police_130", form)

    @Test
    @Config(fontScale = 2f)
    fun feedbackForm200() = capture("idee_souci_police_200", form)

    @Test
    fun feedbackSent() = capture("idee_souci_envoye_clair", sent)

    @Test
    @Config(fontScale = 1.3f)
    fun feedbackSent130() = capture("idee_souci_envoye_police_130", sent)

    @Test
    @Config(fontScale = 2f)
    fun feedbackSent200() = capture("idee_souci_envoye_police_200", sent)

    @Test
    fun leaveQuestion() = window("abandonner_saisie_clair", 1f)

    @Test
    fun leaveQuestion130() = window("abandonner_saisie_police_130", 1.3f)

    @Test
    fun leaveQuestion200() = window("abandonner_saisie_police_200", 2f)

    /** A window is its own screen: captured with the whole screen (see TaleConfirmScreenshotTest). */
    private fun window(name: String, scale: Float) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            FamiliaTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { question() }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme { content() }
        }
    }
}
