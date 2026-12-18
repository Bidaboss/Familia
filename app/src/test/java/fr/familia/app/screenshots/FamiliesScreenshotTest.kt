package fr.familia.app.screenshots

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.family.FamilyCard
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.families.FamiliesScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** « Gérer les familles » at 100 and 200 % (AUDIT-25, FAM-31). Fictional families. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class FamiliesScreenshotTest {

    private val families = listOf(
        FamilyCard(FamilyRoot.ROOT_FAMILY, "Famille Martin", 0),
        FamilyCard("f2", "Famille Lefèvre-Durand", 4),
        FamilyCard("f3", "Les cousins de Bretagne", 9),
    )

    private val screen: @Composable () -> Unit = {
        FamiliesScreen(
            families = families,
            openFamilyId = FamilyRoot.ROOT_FAMILY,
            ownerFirstName = "Camille",
            onBack = {},
            onSaveCard = {},
            onCreate = { _, _, _ -> },
            onOpen = {},
            onDelete = {},
            onAddExisting = {},
        )
    }

    @Test
    fun families() = capture("familles_gerer", screen)

    @Test
    @Config(fontScale = 2f)
    fun familiesFontScale200() = capture("familles_gerer_police_200", screen)

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme { content() } }
    }
}
