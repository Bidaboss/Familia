package fr.familia.app.screenshots

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiYear
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.defiMembers
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.defis.page.DefisPageState
import fr.familia.app.feature.defis.page.DefisScreen
import fr.familia.app.feature.events.TestFamily
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** La page Défis (récit 35 ter): the olive tree in March with fruits and animals, the défi, the next one. Fictional family. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class DefisPageScreenshotTest {

    private val march = YearMonth.of(2027, 3)
    private val state = DefisPageState(
        year = DefiYear.of(march, listOf("2026-12", "2027-02")),
        defi = MonthDefi(march, DefiDraft("🌱", "Le mois de la nature", "Chacun fait comme il le souhaite : une fleur, une balade.", "Partager un coin de nature", DefiColor.Teal), setOf("adult1")),
        members = defiMembers(TestFamily.family),
        next = DefiItem("j", DefiDraft("🎲", "Le mois du jeu", button = "Proposer un jeu", color = DefiColor.Plum), 0, null) to march.plusMonths(1),
    )

    private val page: @Composable () -> Unit = { DefisScreen(state, onBack = {}, onShare = {}, today = LocalDate.of(2027, 3, 10)) }

    @Test
    fun pageLight() = capture("defis_page_clair", content = page)

    @Test
    @Config(qualifiers = "+night")
    fun pageDark() = capture("defis_page_sombre", darkTheme = true, content = page)

    /** The rule read in full and the tile of next month not cut (AUDIT-25, CAD-08, CAD-24). */
    @Test
    @Config(fontScale = 2f)
    fun pageFontScale200() = capture("defis_page_police_200", content = page)

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
