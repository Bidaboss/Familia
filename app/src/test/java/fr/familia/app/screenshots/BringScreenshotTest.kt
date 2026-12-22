package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.bring.BringContent
import fr.familia.app.feature.events.bring.BringAccess
import fr.familia.app.feature.events.bring.previewBring
import fr.familia.app.feature.events.bring.previewBringMembers
import fr.familia.app.feature.events.detail.EventDetailScreen
import fr.familia.app.feature.events.detail.EventSectionTile
import fr.familia.app.feature.events.detail.previewEventDetail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** « À apporter » (récit 4 bis, récit 155) inside an event, in light, dark and at 200 % font size. Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class BringScreenshotTest {

    private val event: @Composable () -> Unit = {
        Surface {
            EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}) {
                EventSectionTile { BringContent(
                    previewBring(), previewBringMembers().getValue("me"), BringAccess.Open, isOrganizer = true, careChildren = emptyList(),
                    { _, _, _, _ -> true }, { _, _ -> }, {}, { _, _ -> }, { _, _ -> }, {}, {}, recipePicker = { _, _ -> }, onOpenRecipe = {},
                ) }
            }
        }
    }

    /** « Non concerné » (19/12): I bring nothing, so the button shows; Lou said it, under the lines. */
    private val notConcerned: @Composable () -> Unit = {
        Surface {
            EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}) {
                val state = previewBring().let { base ->
                    base.copy(rows = base.rows.filter { !it.isMine && it.item.id != "b3" }, outIds = setOf("lou"))
                }
                EventSectionTile { BringContent(
                    state, previewBringMembers().getValue("me"), BringAccess.Open, isOrganizer = false, careChildren = emptyList(),
                    { _, _, _, _ -> true }, { _, _ -> }, {}, { _, _ -> }, { _, _ -> }, {}, {}, onSetOut = {},
                ) }
            }
        }
    }

    @Test
    fun bringNotConcerned() = capture("evenement_apporte_non_concerne", content = notConcerned)

    @Test
    @Config(fontScale = 2f)
    fun bringNotConcernedFontScale200() = capture("evenement_apporte_non_concerne_police_200", content = notConcerned)

    @Test
    fun bringLight() = capture("evenement_apporte_clair", content = event)

    @Test
    @Config(qualifiers = "+night")
    fun bringDark() = capture("evenement_apporte_sombre", darkTheme = true, content = event)

    @Test
    @Config(fontScale = 2f)
    fun bringFontScale200() = capture("evenement_apporte_police_200", content = event)

    @Test
    @Config(fontScale = 1.3f)
    fun bringFontScale130() = capture("evenement_apporte_police_130", content = event)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun bringNarrow() = capture("evenement_apporte_320dp_police_130", content = event)

    @get:Rule
    val compose = createComposeRule()

    /**
     * The section is under the fold of the event: the page is scrolled to its last lines, so the lines
     * and their buttons show. Scrolled to its title only, the title was at the bottom of the screen and
     * the two states gave the same picture (PLA-109, AUDIT-36).
     */
    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { FamiliaTheme(darkTheme = darkTheme) { content() } }
        compose.onAllNodesWithText("Je rajoute…").onFirst().performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}
