package fr.familia.app.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.detail.CalendarOffer
import fr.familia.app.feature.events.detail.EventDetailScreen
import fr.familia.app.feature.events.detail.previewEventDetail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Récit 152: the band « Tu viens ! Tu l'ajoutes à l'agenda de ton téléphone ? » right after « Je viens »,
 * at 100, 130 and 200 %. AUDIT-27 (PLA-22, 18/12): the band is under the fold of the event, so the page
 * is scrolled to it first; before, the capture showed only the top of the event. Fictional data.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AgendaApresJeViensScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = capture("evenement_detail_agenda_apres_je_viens")

    @Test
    @Config(fontScale = 1.3f)
    fun fontScale130() = capture("evenement_detail_agenda_apres_je_viens_police_130")

    @Test
    @Config(fontScale = 2f)
    fun fontScale200() = capture("evenement_detail_agenda_apres_je_viens_police_200")

    private fun capture(name: String) {
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}, onAddToCalendar = {}, calendarOffer = CalendarOffer({}, {}, {}))
            }
        }
        compose.onAllNodesWithText("agenda de ton", substring = true).onFirst().performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}
