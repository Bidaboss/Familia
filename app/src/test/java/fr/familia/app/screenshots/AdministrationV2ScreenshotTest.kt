package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.members.admin.AdministrationScreen
import fr.familia.app.feature.members.admin.AdministrationUiState
import fr.familia.app.feature.members.admin.HouseholdRow
import fr.familia.app.feature.members.admin.previewAdministrationState
import fr.familia.app.feature.members.admin.previewConsumption
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Administration v2 (spec design/administration/): the home with every tile, then two tile screens. Fictional family. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AdministrationV2ScreenshotTest {

    private val other = Member("d", "Inès", null, null, "h2", MemberProfile.Adult, true, emptyList(), null)

    private val withTest = previewAdministrationState().copy(testHouseholds = listOf(HouseholdRow(Household("ht", "Essais", isTest = true), 1)))

    private fun screen(page: String, state: AdministrationUiState.Ready = previewAdministrationState()): @Composable () -> Unit = {
        Surface {
            AdministrationScreen(
                state,
                onBack = {},
                onRetry = {},
                onSetChef = { _, _ -> },
                onAddHousehold = {},
                onDeleteHousehold = {},
                onOpenExport = {},
                onOpenUsage = {},
                onRenameHousehold = { _, _ -> },
                consumption = previewConsumption(),
                viewAsMembers = listOf(other),
                onViewAs = {},
                onShareApp = {},
                onOpenFeedback = {},
                feedbackUnseen = 2,
                onOpenCrashes = {},
                crashCount = 1,
                onOpenAnnouncements = {},
                onOpenOfferedSurprises = {},
                initialPage = page,
            )
        }
    }

    @Test
    fun home() = capture("administration_v2_accueil", screen("Home"))

    @Test
    @Config(fontScale = 2f)
    fun homeFontScale200() = capture("administration_v2_accueil_police_200", screen("Home"))

    @Test
    @Config(fontScale = 1.3f)
    fun homeFontScale130() = capture("administration_v2_accueil_police_130", screen("Home"))

    @Test
    fun family() = capture("administration_v2_famille", screen("Family"))

    /** The foyer de test (AUDIT-2, 22/12): a line of its own under the foyers. */
    @Test
    fun familyWithTestHousehold() = capture("administration_v2_famille_foyer_de_test", screen("Family", withTest))

    @Test
    fun follow() = capture("administration_v2_suivi", screen("Follow"))

    @Test
    fun followDark() = capture("administration_v2_suivi_sombre", screen("Follow"), darkTheme = true)

    private fun capture(name: String, content: @Composable () -> Unit, darkTheme: Boolean = false) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
