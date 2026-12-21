package fr.familia.app.screenshots

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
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
        Question("Abandonner ta saisie\u00a0?", "Ce que tu as écrit sera perdu.", "Abandonner")
    }

    /** A poll with an answer touched and not sent (PLA-102): the longest words of the question. */
    private val pollQuestion: @Composable () -> Unit = {
        Question("Quitter sans envoyer\u00a0?", "Une réponse n’est pas encore envoyée.", "Quitter sans envoyer")
    }

    @Composable
    private fun Question(title: String, body: String, discard: String) {
        ConfirmWindow(
            title = title,
            confirm = discard,
            onConfirm = {},
            onDismiss = {},
            body = body,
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
    fun leaveQuestion() = window("abandonner_saisie_clair", question)

    @Test
    @Config(fontScale = 1.3f)
    fun leaveQuestion130() = window("abandonner_saisie_police_130", question)

    @Test
    @Config(fontScale = 2f)
    fun leaveQuestion200() = window("abandonner_saisie_police_200", question)

    @Test
    fun unsentQuestion() = window("sondage_non_envoye_clair", pollQuestion)

    @Test
    @Config(fontScale = 1.3f)
    fun unsentQuestion130() = window("sondage_non_envoye_police_130", pollQuestion)

    @Test
    @Config(fontScale = 2f)
    fun unsentQuestion200() = window("sondage_non_envoye_police_200", pollQuestion)

    /**
     * A window is its own screen: captured with the whole screen (see TaleConfirmScreenshotTest). It
     * takes its text size from the phone, not from a LocalDensity given around it.
     */
    private fun window(name: String, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            FamiliaTheme(darkTheme = false) { content() }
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
