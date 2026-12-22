package fr.familia.app.feature.update

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.checkAccessibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The pop-up of a new version (maquette mise-a-jour v2): once per version, once more 7 days later. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class UpdateSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val update = AppUpdate("1.0.12")
    private val day = 24L * 60 * 60 * 1000
    private val first = 1_000_000_000_000L

    @Test
    fun `the sheet shows once per version`() {
        assertTrue(shouldShowUpdateSheet(update, seenVersion = null))
        assertTrue(shouldShowUpdateSheet(update, seenVersion = "1.0.11"))
        assertFalse(shouldShowUpdateSheet(update, seenVersion = "1.0.12", firstShownAt = first, now = first + day))
        assertFalse(shouldShowUpdateSheet(null, seenVersion = null))
    }

    @Test
    fun `it comes back once, 7 days after the first time`() {
        assertFalse(shouldShowUpdateSheet(update, "1.0.12", first, remindedVersion = null, now = first + 7 * day - 1))
        assertTrue(shouldShowUpdateSheet(update, "1.0.12", first, remindedVersion = null, now = first + 7 * day))
        assertFalse(shouldShowUpdateSheet(update, "1.0.12", first, remindedVersion = "1.0.12", now = first + 30 * day))
        // A pop-up seen before this rule, without its date: no reminder.
        assertFalse(shouldShowUpdateSheet(update, "1.0.12", firstShownAt = 0L, now = first))
    }

    @Test
    fun `« Mettre à jour maintenant » and « Plus tard » answer`() {
        val done = mutableListOf<String>()
        compose.setContent {
            FamiliaTheme { UpdateSheetContent("1.0.12", SAMPLE_UPDATE_CHANGES, onUpdate = { done += "update" }, onLater = { done += "later" }) }
        }
        compose.onNodeWithText("NOUVELLE VERSION · 1.0.12").assertExists()
        compose.onNodeWithText("Une nouvelle version est prête").assertExists()
        compose.onNodeWithText("Mettre à jour maintenant").performScrollTo().performClick()
        compose.onNodeWithText("Plus tard").performScrollTo().performClick()
        assertEquals(listOf("update", "later"), done)
    }

    @Test
    fun `« Voir ce qui change » unfolds the sentences, then « Masquer » folds them`() {
        compose.setContent { FamiliaTheme { UpdateSheetContent("1.0.12", SAMPLE_UPDATE_CHANGES, {}, {}) } }
        compose.onNodeWithText("Un cœur sur les cartes de vœux.").assertDoesNotExist()
        compose.onNodeWithText("✨ Voir ce qui change ›").performScrollTo().performClick()
        compose.onNodeWithText("Un cœur sur les cartes de vœux.").assertExists()
        compose.onNodeWithText("Des corrections pour que tout marche mieux.").assertExists()
        compose.onNodeWithText("Masquer ˄").performScrollTo().performClick()
        compose.onNodeWithText("Un cœur sur les cartes de vœux.").assertDoesNotExist()
    }

    @Test
    fun `without any sentence, the corrections line alone`() {
        compose.setContent { FamiliaTheme { UpdateSheetContent("1.0.12", UpdateChanges(emptyList(), fixes = false), {}, {}, startOpen = true) } }
        compose.onNodeWithText("Des corrections pour que tout marche mieux.").assertExists()
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `at 130 percent the sheet has big enough named targets`() = compose.checkAccessibility {
        FamiliaTheme { UpdateSheetContent("1.0.12", SAMPLE_UPDATE_CHANGES, {}, {}) }
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `at 130 percent the open sheet has big enough named targets`() = compose.checkAccessibility {
        FamiliaTheme { UpdateSheetContent("1.0.12", SAMPLE_UPDATE_CHANGES, {}, {}, startOpen = true) }
    }

    @Test
    fun `the band « Installer » answers`() {
        var installed = false
        compose.setContent { FamiliaTheme { UpdateReadyBanner(onInstall = { installed = true }) } }
        compose.onNodeWithText("La nouvelle version est téléchargée.").assertExists()
        compose.onNodeWithText("Installer").performClick()
        assertTrue(installed)
    }

    @Test
    fun `the band closes with its cross`() {
        var closed = false
        compose.setContent { FamiliaTheme { UpdateReadyBanner(onInstall = {}, onClose = { closed = true }) } }
        compose.onNodeWithContentDescription("Fermer, installer plus tard").performClick()
        assertTrue(closed)
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `at 130 percent the band has a big enough named target`() = compose.checkAccessibility {
        FamiliaTheme { UpdateReadyBanner(onInstall = {}) }
    }

    @Test
    fun `the required screen offers the update only, never « Plus tard » nor the Drive`() {
        val done = mutableListOf<String>()
        compose.setContent { FamiliaTheme { UpdateRequiredScreen("1.0.3", "1.0.8", onUpdate = { done += "update" }, helpName = "Camille") } }
        compose.onNodeWithText("Cette version de Familia ne peut plus marcher").assertExists()
        compose.onNodeWithText("Tu as la version\u00A01.0.3, il faut au moins la\u00A01.0.8.").assertExists()
        compose.onNodeWithText("Plus tard").assertDoesNotExist()
        compose.onNodeWithText("Mettre à jour").performScrollTo().performClick()
        compose.onNodeWithText("Ouvrir le Drive", substring = true).assertDoesNotExist()
        assertEquals(listOf("update"), done)

        // Still here after a try: it did not work (REG-125).
        compose.onNodeWithText("Réessayer").performScrollTo().performClick()
        assertEquals(listOf("update", "update"), done)
        compose.onNodeWithText("Ça ne marche pas ? Demande à Camille.").performScrollTo().assertExists()
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `at 130 percent the required screen has big enough named targets`() = compose.checkAccessibility {
        FamiliaTheme { UpdateRequiredScreen("1.0.3", "1.0.8", {}) }
    }
}
