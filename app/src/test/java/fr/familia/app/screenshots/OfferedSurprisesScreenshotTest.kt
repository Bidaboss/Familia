package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.OfferedSurprise
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.gifts.surprise.admin.OfferedSurprisesScreen
import fr.familia.app.feature.gifts.surprise.admin.OfferedSurprisesState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/** Administration > Surprises offertes in glass (maquette design/administration/surprises-offertes-v1.png). Fictional names. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class OfferedSurprisesScreenshotTest {

    private val list = OfferedSurprisesState.Ready(
        listOf(
            OfferedSurprise("a", "Les 40 ans", LocalDate.of(2026, 11, 20), "Camille", Instant.parse("2026-11-30T18:00:00Z"), false),
            OfferedSurprise("b", "Noël", LocalDate.of(2026, 12, 2), "Noé", Instant.parse("2026-11-29T18:00:00Z"), true),
        ),
    )

    private fun screen(state: OfferedSurprisesState): @Composable () -> Unit = {
        Surface { OfferedSurprisesScreen(state, onBack = {}, onCancel = {}) }
    }

    @Test
    fun list() = capture("surprises_offertes", screen(list))

    @Test
    @Config(fontScale = 2f)
    fun listFontScale200() = capture("surprises_offertes_police_200", screen(list))

    @Test
    fun empty() = capture("surprises_offertes_vide", screen(OfferedSurprisesState.Ready(emptyList())))

    @Test
    fun listDark() = capture("surprises_offertes_sombre", screen(list), darkTheme = true)

    private fun capture(name: String, content: @Composable () -> Unit, darkTheme: Boolean = false) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
