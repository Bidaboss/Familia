package fr.familia.app.feature.settings.appearance

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.ThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * « Contraste fort » hides the photo of the Accueil (retour d'essai du 19/12, « le fond d'écran ne se
 * charge pas »): the Apparence says so, and choosing a photo turns « Contraste fort » off.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h2400dp-xxhdpi")
class AppearanceContrastTest {

    @get:Rule
    val compose = createComposeRule()

    private val chosen = mutableListOf<ThemeChoice>()
    private val contrast = mutableListOf<Boolean>()

    private fun show(highContrast: Boolean) = compose.setContent {
        FamiliaTheme {
            AppearanceScreen(
                current = ThemeChoice.Season,
                onChoose = { chosen += it },
                onBack = {},
                today = LocalDate.of(2026, 12, 19),
                highContrast = highContrast,
                onHighContrast = { contrast += it },
            )
        }
    }

    @Test
    fun `with « Contraste fort », the line says no photo is shown`() {
        show(highContrast = true)
        compose.onAllNodesWithText("Pas de photo de fond", substring = true).assertCountEquals(1)
        compose.onAllNodesWithText("Photo actuelle", substring = true).assertCountEquals(0)
    }

    @Test
    fun `without « Contraste fort », the line names the photo`() {
        show(highContrast = false)
        compose.onAllNodesWithText("Photo actuelle", substring = true).assertCountEquals(1)
        compose.onAllNodesWithText("Pas de photo de fond", substring = true).assertCountEquals(0)
    }

    @Test
    fun `choosing a photo turns « Contraste fort » off`() {
        show(highContrast = true)
        compose.onNodeWithText(LAKE, useUnmergedTree = true).performClick()
        assertEquals(listOf<ThemeChoice>(ThemeChoice.Photo(FamiliaThemeId.Lake)), chosen)
        assertEquals(listOf(false), contrast)
    }

    @Test
    fun `without « Contraste fort », choosing a photo leaves it alone`() {
        show(highContrast = false)
        compose.onNodeWithText(LAKE, useUnmergedTree = true).performClick()
        assertEquals(listOf<ThemeChoice>(ThemeChoice.Photo(FamiliaThemeId.Lake)), chosen)
        assertEquals(emptyList<Boolean>(), contrast)
    }

    private companion object {
        const val LAKE = "Lac de montagne"
    }
}
