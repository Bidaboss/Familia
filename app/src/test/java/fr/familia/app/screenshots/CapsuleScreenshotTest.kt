package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.capsules.CapsuleDetailScreen
import fr.familia.app.feature.capsules.CapsuleEditActions
import fr.familia.app.feature.capsules.CapsuleEditScreen
import fr.familia.app.feature.capsules.CapsulesScreen
import fr.familia.app.feature.capsules.SealChoices
import fr.familia.app.feature.capsules.previewCapsuleDetail
import fr.familia.app.feature.capsules.previewCapsuleEdit
import fr.familia.app.feature.capsules.previewCapsuleEditDay
import fr.familia.app.feature.capsules.previewCapsuleEnvelope
import fr.familia.app.feature.capsules.previewCapsulesState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The time capsules (récits 39 et 132) in light, dark and at 200 % font size. Fictional data, no loading state. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class CapsuleScreenshotTest {

    private val today = LocalDate.of(2026, 11, 2)
    private val list: @Composable () -> Unit = { Surface { CapsulesScreen(previewCapsulesState(), {}, onOpen = {}, onAdd = {}, today = today) } }
    private val edit: @Composable () -> Unit = { Surface { CapsuleEditScreen(previewCapsuleEdit(), CapsuleEditActions(), {}) } }
    private val editDay: @Composable () -> Unit = { Surface { CapsuleEditScreen(previewCapsuleEditDay(), CapsuleEditActions(), {}) } }
    private val seal: @Composable () -> Unit = { Surface { SealChoices(LocalDate.of(2027, 12, 24), CapsuleEditActions()) } }
    private val detail: @Composable () -> Unit = { Surface { CapsuleDetailScreen(previewCapsuleDetail(), {}, {}, today = today) } }
    private val envelope: @Composable () -> Unit = { Surface { CapsuleDetailScreen(previewCapsuleEnvelope(), {}, {}, today = today) } }
    private val opened: @Composable () -> Unit = { Surface { CapsuleDetailScreen(previewCapsuleEnvelope(envelope = false), {}, {}, today = today) } }

    @Test
    fun capsulesLight() = capture("capsules_clair", content = list)

    @Test
    @Config(qualifiers = "+night")
    fun capsulesDark() = capture("capsules_sombre", darkTheme = true, content = list)

    @Test
    @Config(fontScale = 2f)
    fun capsulesFontScale200() = capture("capsules_police_200", content = list)

    @Test
    fun capsuleLight() = capture("capsule_clair", content = detail)

    @Test
    @Config(fontScale = 2f)
    fun capsuleFontScale200() = capture("capsule_police_200", content = detail)

    @Test
    fun capsuleEnvelopeLight() = capture("capsule_enveloppe_clair", content = envelope)

    @Test
    @Config(fontScale = 2f)
    fun capsuleEnvelopeFontScale200() = capture("capsule_enveloppe_police_200", content = envelope)

    @Test
    fun capsuleOpenedLight() = capture("capsule_ouverte_clair", content = opened)

    @Test
    @Config(qualifiers = "+night")
    fun capsuleOpenedDark() = capture("capsule_ouverte_sombre", darkTheme = true, content = opened)

    @Test
    fun capsuleEditLight() = capture("capsule_nouvelle_clair", content = edit)

    @Test
    @Config(fontScale = 2f)
    fun capsuleEditFontScale200() = capture("capsule_nouvelle_police_200", content = edit)

    @Test
    fun capsuleEditDayLight() = capture("capsule_nouvelle_jour_clair", content = editDay)

    @Test
    @Config(fontScale = 2f)
    fun capsuleEditDayFontScale200() = capture("capsule_nouvelle_jour_police_200", content = editDay)

    @Test
    fun capsuleSealLight() = capture("capsule_sceller_clair", content = seal)

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
