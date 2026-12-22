package fr.familia.app.feature.events.detail

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Récit 152: the band after « Je viens » on the page of an event. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class CalendarOfferBandTest {

    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    private val offer = CalendarOffer(onAdd = { done += "add" }, onNever = { done += "never" }, onClose = { done += "close" })

    private fun show(calendarOffer: CalendarOffer?) = compose.setContent {
        FamiliaTheme {
            Surface {
                EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}, onAddToCalendar = { done += "button" }, calendarOffer = calendarOffer)
            }
        }
    }

    @Test
    fun `no band without an offer`() {
        show(null)
        compose.onAllNodesWithText(QUESTION).assertCountEquals(0)
        compose.onAllNodesWithText(NEVER).assertCountEquals(0)
    }

    @Test
    fun `one touch opens the filled calendar`() {
        show(offer)
        compose.onNodeWithText(QUESTION).assertExists()
        // The band's button, the only « Ajouter à mon agenda » while it is there (PLA-111).
        compose.onAllNodesWithText(ADD).assertCountEquals(1)
        compose.onNodeWithText(ADD).assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("add"), done)
    }

    @Test
    fun `« À apporter » and « Photos » are one touch away, under the title (PLA-09)`() {
        compose.setContent {
            FamiliaTheme { Surface { EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}, shortcuts = previewShortcuts { done += it }) } }
        }
        compose.onNodeWithText("À apporter").assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText("Photos").assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("À apporter", "Photos"), done)
    }

    @Test
    fun `Ne plus proposer and Fermer`() {
        show(offer)
        compose.onNodeWithText(NEVER).assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithContentDescription(CLOSE).assertHeightIsAtLeast(56.dp).performClick()
        assertEquals(listOf("never", "close"), done)
    }

    private companion object {
        const val QUESTION = "Tu viens\u00A0! Tu l’ajoutes à l’agenda de ton téléphone\u00A0?"
        const val ADD = "Ajouter à mon agenda"
        const val NEVER = "Ne plus proposer"
        const val CLOSE = "Fermer"
    }
}
