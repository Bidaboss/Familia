package fr.familia.app.feature.trips.word

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import fr.familia.app.core.place.NearbyKind
import fr.familia.app.core.place.NearbyPlace
import fr.familia.app.core.place.NearbyPlaces
import fr.familia.app.core.place.PlaceArticle
import fr.familia.app.core.place.PlaceArticles
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** « Pratique sur place » and « Découvrir… » of the page of a step (AUDIT-39, VOB-17 and 18). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class StepSectionsTest {

    @get:Rule
    val compose = createComposeRule()

    private val asked = mutableListOf<String>()

    private fun articles(name: String, found: PlaceArticle?) = object : PlaceArticles {
        override suspend fun about(place: String): PlaceArticle? {
            asked += name
            return found
        }
    }

    private val nearby = object : NearbyPlaces {
        override suspend fun around(lat: Double, lng: Double, kind: NearbyKind): List<NearbyPlace> {
            asked += "nearby"
            return emptyList()
        }
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent { FamiliaTheme { Column(Modifier.verticalScroll(rememberScrollState())) { content() } } }

    @Test
    fun `abroad, the emergency numbers are in sight and the rest is folded`() {
        val opened = mutableListOf<String>()
        show { StepPracticalContent("GB", rates = null, onOpenPhrases = { opened += it }, onOpenMoney = { opened += it }) }
        compose.onNodeWithText("Urgences · Royaume-Uni").assertExists()
        compose.onNodeWithText("999").assertExists()
        compose.onAllNodesWithText("Les 10 phrases").assertCountEquals(0)
        compose.onAllNodesWithText("Convertir").assertCountEquals(0)
        compose.onNodeWithText("Phrases utiles en anglais").performClick()
        compose.onNodeWithText("Les 10\u00A0phrases").performScrollTo().performClick()
        compose.onNodeWithText("livre sterling", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Convertir").performScrollTo().performClick()
        assertEquals(listOf("GB", "GBP"), opened)
    }

    @Test
    fun `a line without data is not shown, and nothing at all in France`() {
        show {
            StepPracticalContent("JP", null, {}, {})
            StepPracticalContent("FR", null, {}, {})
        }
        compose.onAllNodesWithText("Pratique sur place", substring = true, ignoreCase = true).assertCountEquals(1)
        compose.onAllNodesWithText("Phrases utiles", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Monnaie", substring = true).assertCountEquals(1)
    }

    @Test
    fun `« Découvrir » asks the web only for the line opened`() {
        show {
            StepDiscoverTile("Brighton", 50.8, -0.1, articles("article", PlaceArticle("Brighton", "Une station balnéaire.", "https://example.org")), nearby, articles("anecdote", null))
        }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), asked)
        compose.onNodeWithText("À savoir sur Brighton").performClick()
        compose.onNodeWithText("Une station balnéaire.").assertExists()
        compose.onNodeWithText("Wikivoyage", substring = true).assertExists()
        assertEquals(listOf("article"), asked)
        compose.onNodeWithText("Le saviez-vous", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Rien trouvé sur Brighton", substring = true).assertExists()
        assertEquals(listOf("article", "anecdote"), asked)
        compose.onNodeWithText("À savoir sur Brighton").performScrollTo().performClick()
        compose.onAllNodesWithText("Une station balnéaire.").assertCountEquals(0)
    }

    @Test
    fun `the lines keep their order, the anecdote last, and a step without a point has no nearby places`() {
        show { StepDiscoverTile("Brighton", null, null, articles("a", null), nearby, articles("b", null)) }
        compose.onAllNodesWithText("Autour de l’étape").assertCountEquals(0)
        val tops = listOf("À savoir sur", "Chercher plus loin", "Le saviez-vous").map { compose.onNodeWithText(it, substring = true).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun `the comments come right under the word, before what is on the spot`() {
        compose.setContent {
            FamiliaTheme {
                StepWordScreen(
                    previewStepWord(canWrite = false, withWord = true, isParticipant = false),
                    StepWordActions(),
                    onSite = { androidx.compose.material3.Text("SUR PLACE") },
                    comments = { androidx.compose.material3.Text("COMMENTAIRES") },
                )
            }
        }
        assertTrue(compose.onNodeWithText("COMMENTAIRES").getUnclippedBoundsInRoot().top < compose.onNodeWithText("SUR PLACE").getUnclippedBoundsInRoot().top)
    }
}
