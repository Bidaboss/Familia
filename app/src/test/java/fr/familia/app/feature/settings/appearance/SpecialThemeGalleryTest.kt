package fr.familia.app.feature.settings.appearance

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.ThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Réglages > Thème with the special themes (planche 6 du 20/12): the row « Photos », then « Thèmes
 * spéciaux » with the same thumbnails; the four animals appear under it once « Animaux » is chosen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1400dp-xxhdpi")
class SpecialThemeGalleryTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 20)

    @Test
    fun `Animaux opens its four animals, an animal is kept as the theme`() {
        var current: ThemeChoice by mutableStateOf(ThemeChoice.Season)
        compose.setContent { FamiliaTheme { Surface { ThemeGallery(current, today) { current = it } } } }
        compose.onNodeWithText("Voir les 11\u00A0autres thèmes").performClick()
        compose.onNodeWithText("Thèmes spéciaux").assertExists()
        listOf("Dragon Ball Z", "Manga", "Krokmou", "Piraterie").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onAllNodesWithText("Loutre").assertCountEqualsZero()
        compose.onNodeWithText("Animaux").performClick()
        assertEquals(ThemeChoice.Photo(FamiliaThemeId.AnimalFox), current)
        compose.onNodeWithText("Loutre").performClick()
        assertEquals(ThemeChoice.Photo(FamiliaThemeId.AnimalOtter), current)
        // One tick on the page (REG-116): the animal chosen, not the tile that opens the animals.
        compose.onNodeWithText("Loutre").assertIsSelected()
        compose.onNodeWithText("Animaux").assertIsNotSelected()
        compose.onNodeWithText("Piraterie").performClick()
        assertEquals(ThemeChoice.Photo(FamiliaThemeId.Pirate), current)
        compose.onAllNodesWithText("Loutre").assertCountEqualsZero()
    }

    @Test
    fun capture() {
        captureRoboImage("build/outputs/roborazzi/apparence_themes_speciaux.png") {
            FamiliaTheme {
                Surface { ThemeGallery(ThemeChoice.Photo(FamiliaThemeId.AnimalRedPanda), today, startOpen = true) {} }
            }
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun captureFontScale200() {
        captureRoboImage("build/outputs/roborazzi/apparence_themes_speciaux_police_200.png") {
            FamiliaTheme {
                Surface { ThemeGallery(ThemeChoice.Photo(FamiliaThemeId.Pirate), today, startOpen = true) {} }
            }
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEqualsZero() {
        assertEquals(0, fetchSemanticsNodes().size)
    }
}
