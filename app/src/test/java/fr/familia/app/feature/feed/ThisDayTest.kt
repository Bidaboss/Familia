package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.model.ThisDay
import fr.familia.app.core.model.ThisDayEvent
import fr.familia.app.core.model.thisDayOf
import fr.familia.app.core.theme.FamiliaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * L'image du jour et Ce jour-là (récit 139, maquette figée image-du-jour-FIGE-v1): the document read
 * back, the ticket with its credit always shown, « Ce jour-là » folded by default, the viewer. The
 * texts are illustrative, no image is loaded.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class ThisDayTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)

    private val day = ThisDay(
        day = today,
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Lac.jpg/1280px-Lac.jpg",
        imageWidth = 4000,
        imageHeight = 2667,
        caption = "Un lac de montagne au lever du soleil.",
        author = "Jean Exemple",
        license = "CC BY-SA 4.0",
        pageUrl = "https://commons.wikimedia.org/wiki/File:Lac.jpg",
        events = listOf(ThisDayEvent(1804, "Sacre à Notre-Dame."), ThisDayEvent(1805, "Bataille d'Austerlitz."), ThisDayEvent(1852, "Début du Second Empire.")),
        eventsUrl = "https://fr.wikipedia.org/wiki/2_d%C3%A9cembre",
    )

    @Test
    fun `the document is read back, only with the addresses of Wikimedia`() {
        val read = thisDayOf(
            today,
            mapOf(
                "imageUrl" to day.imageUrl, "imageWidth" to 4000L, "imageHeight" to 2667L, "caption" to " Un lac. ",
                "author" to "Jean Exemple", "license" to "CC BY-SA 4.0", "pageUrl" to "https://example.com/x",
                "events" to listOf(mapOf("year" to 1804L, "text" to "Sacre."), mapOf("year" to 1805L, "text" to ""), "x"),
                "eventsUrl" to day.eventsUrl,
            ),
        )
        assertEquals("Un lac.", read?.caption)
        assertEquals(4000, read?.imageWidth)
        assertNull(read?.pageUrl)
        assertEquals(listOf(ThisDayEvent(1804, "Sacre.")), read?.events)
        assertNull(thisDayOf(today, mapOf("imageUrl" to "https://example.com/a.jpg")))
    }

    @Test
    fun `no day written by the server, no card`() = runBlocking {
        assertTrue(ThisDayFeedSource({ flowOf(null) }, today).cards(FeedWindow(1, Instant.EPOCH)).first().isEmpty())
        val cards = ThisDayFeedSource({ flowOf(day) }, today).cards(FeedWindow(1, Instant.EPOCH)).first()
        assertEquals(listOf("thisDay:2026-12-02"), cards.map { it.key })
    }

    @Test
    fun `the sticker says the day in capitals`() {
        assertEquals("MERCREDI 2\u00A0DÉC.", stickerDate(today))
    }

    @Test
    fun `the credit always shows, Ce jour-la unfolds at a touch`() {
        var open by mutableStateOf(false)
        compose.setContent {
            FamiliaTheme { Surface { Column { ThisDayTicket(day, open, onEvents = { open = !open }, onImage = {}) } } }
        }
        compose.onNodeWithText("L’image du jour").assertIsDisplayed()
        compose.onNodeWithText("Photo\u00A0: Jean Exemple · CC BY-SA 4.0 · Wikimedia Commons").assertIsDisplayed()
        compose.onNodeWithText("Sacre à Notre-Dame.").assertDoesNotExist()
        compose.onNodeWithText("📜 Ce jour-là · 3\u00A0dates").performClick()
        compose.onNodeWithText("Sacre à Notre-Dame.").assertIsDisplayed()
        compose.onNodeWithText("Source\u00A0: Wikipédia en français").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measure, to count the lines
    fun `unfolded, a long event shows its whole text`() {
        val long = "Signature à Ottawa de la convention sur l’interdiction de l’emploi, du stockage, de la production " +
            "et du transfert des mines antipersonnel et sur leur destruction, par plus de cent pays."
        compose.setContent {
            FamiliaTheme { Surface { ThisDayTicket(day.copy(events = listOf(ThisDayEvent(1997, long))), eventsOpen = true, onEvents = {}, onImage = {}) } }
        }
        val node = compose.onNodeWithText(long).assertIsDisplayed().fetchSemanticsNode()
        val layout = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        assertFalse(layout.first().hasVisualOverflow)
        assertTrue(layout.first().lineCount > 2)
    }

    @Test
    fun `a day without events shows the image alone`() {
        compose.setContent {
            FamiliaTheme { Surface { ThisDayTicket(day.copy(events = emptyList()), false, onEvents = {}, onImage = {}) } }
        }
        compose.onNodeWithText("Un lac de montagne au lever du soleil.").assertIsDisplayed()
        compose.onNodeWithText("📜 Ce jour-là · 0\u00A0date").assertDoesNotExist()
    }

    @Test
    fun `the viewer gives the caption, the credit and the way to Commons`() {
        compose.setContent { FamiliaTheme { ThisDayViewer(day, onClose = {}) } }
        compose.onNodeWithText("Photo\u00A0: Jean Exemple").assertExists()
        compose.onNodeWithText("Licence CC BY-SA 4.0 · Wikimedia Commons").assertExists()
        compose.onNodeWithText("Voir sur Wikimedia Commons ↗").assertExists()
    }
}
