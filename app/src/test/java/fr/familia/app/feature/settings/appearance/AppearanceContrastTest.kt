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
    fun `with « Contraste fort », the page says the photo is hidden`() {
        show(highContrast = true)
        compose.onAllNodesWithText("la photo est cachée", substring = true).assertCountEquals(1)
    }

    @Test
    fun `without « Contraste fort », nothing says a photo is hidden`() {
        show(highContrast = false)
        compose.onAllNodesWithText("la photo est cachée", substring = true).assertCountEquals(0)
    }

    @Test
    fun `choosing a photo turns « Contraste fort » off`() {
        show(highContrast = true)
        compose.onNodeWithText("Voir les 11\u00A0autres thèmes").performClick()
        compose.onNodeWithText(LAKE, useUnmergedTree = true).performClick()
        assertEquals(listOf<ThemeChoice>(ThemeChoice.Photo(FamiliaThemeId.Lake)), chosen)
        assertEquals(listOf(false), contrast)
    }

    @Test
    fun `without « Contraste fort », choosing a photo leaves it alone`() {
        show(highContrast = false)
        compose.onNodeWithText("Voir les 11\u00A0autres thèmes").performClick()
        compose.onNodeWithText(LAKE, useUnmergedTree = true).performClick()
        assertEquals(listOf<ThemeChoice>(ThemeChoice.Photo(FamiliaThemeId.Lake)), chosen)
        assertEquals(emptyList<Boolean>(), contrast)
    }

    @Test
    fun `folded, the gallery keeps the chosen theme first, then a few photos`() {
        val pirate = ThemeChoice.Photo(FamiliaThemeId.Pirate)
        assertEquals(pirate, fewThemes(pirate, 3).first())
        assertEquals(3, fewThemes(pirate, 3).distinct().size)
        assertEquals(ThemeChoice.Season, fewThemes(ThemeChoice.Season, 4).first())
        assertEquals(4, fewThemes(ThemeChoice.Season, 4).distinct().size)
        assertEquals(3, fewThemes(ThemeChoice.Photo(FamiliaThemeId.Sunset), 3).distinct().size)
    }

    @Test
    fun `« Voir moins de thèmes » folds the gallery again`() {
        show(highContrast = false)
        compose.onNodeWithText("Voir les 11\u00A0autres thèmes").performClick()
        compose.onAllNodesWithText("Thèmes spéciaux").assertCountEquals(1)
        compose.onNodeWithText("Voir moins de thèmes").performClick()
        compose.onAllNodesWithText("Thèmes spéciaux").assertCountEquals(0)
    }

    @Test
    fun `the icon changes only once the window says yes`() {
        val icons = mutableListOf<AppIcon>()
        compose.setContent { FamiliaTheme { IconSection(AppIcon.Olivier) { icons += it } } }
        compose.onNodeWithText("Terre").performClick()
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(emptyList<AppIcon>(), icons)
        compose.onNodeWithText("Terre").performClick()
        compose.onNodeWithText("Changer l’icône").performClick()
        assertEquals(listOf(AppIcon.Terre), icons)
        compose.onAllNodesWithText("Changer l’icône de l’appli ?").assertCountEquals(0)
        compose.onNodeWithText("Olivier").performClick()
        compose.onAllNodesWithText("Changer l’icône de l’appli ?").assertCountEquals(0)
    }

    private companion object {
        const val LAKE = "Lac de montagne"
    }
}
