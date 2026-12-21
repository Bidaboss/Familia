package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.SideBySide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The quick buttons of the page of a trip (Valise, Documents, À savoir, Stories, Carte) at 100, 130
 * and 200 % (AUDIT-34): each one shown, 56 dp at least. Until 21/12, from 130 % Documents and Stories
 * had 0 dp: height(IntrinsicSize.Min) and fillMaxHeight() given to the column of SideBySide.
 * NATIVE: the texts have their real width, so a long label really wraps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TripQuickButtonsTest {

    @get:Rule
    val compose = createComposeRule()

    private val tools = listOf("Valise 8", "Documents", "À savoir", "Stories", "Carte").map { TripTool(it, it, onClick = {}) }

    /** The buttons drawn at [fontScale], in a column of [height] (the page scrolls: no limit by default). */
    private fun show(fontScale: Float, height: Dp? = null, shown: List<TripTool> = tools) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                FamiliaTheme {
                    Column(if (height != null) Modifier.height(height) else Modifier) {
                        TripQuickButtons(shown)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(label: String): DpRect = compose.onNodeWithContentDescription(label).getBoundsInRoot()

    private fun assertAllShown(scale: String) {
        tools.forEach { tool ->
            val h = bounds(tool.description).height
            assertTrue("$scale : « ${tool.label} » fait $h de haut, il faut au moins 56 dp", h >= 56.dp - 0.5.dp)
        }
    }

    @Test
    fun `at 100 percent every button is shown, two by two of the same height`() {
        show(1f)
        assertAllShown("100 %")
        assertEquals(bounds("Valise 8").top.value, bounds("Documents").top.value, 0.5f)
        assertEquals(bounds("Valise 8").height.value, bounds("Documents").height.value, 0.5f)
    }

    @Test
    fun `at 130 percent every button is shown, one under the other`() {
        show(1.3f)
        assertAllShown("130 %")
        assertTrue("Documents sous Valise", bounds("Documents").top >= bounds("Valise 8").bottom)
        assertTrue("Stories sous À savoir", bounds("Stories").top >= bounds("À savoir").bottom)
    }

    @Test
    fun `at 200 percent every button is shown, one under the other`() {
        show(2f)
        assertAllShown("200 %")
        assertTrue("Documents sous Valise", bounds("Documents").top >= bounds("Valise 8").bottom)
    }

    @Test
    fun `stacked in a column of limited height, a button does not take all the height`() {
        show(1.3f, height = 700.dp)
        assertAllShown("130 % dans 700 dp")
        tools.forEach { tool ->
            val h = bounds(tool.description).height
            assertTrue("« ${tool.label} » prend $h, il garde sa propre hauteur", h < 120.dp)
        }
    }

    @Test
    fun `at 100 percent a label on several lines gives its height to its neighbour`() {
        val long = TripTool("Un très long libellé qui passe à la ligne plusieurs fois dans un bouton étroit", "long", onClick = {})
        val short = TripTool("Carte", "court", onClick = {})
        show(1f, shown = listOf(long, short))
        val tall = bounds("long").height
        assertTrue("le long libellé doit grandir ($tall)", tall > 56.dp)
        assertEquals(tall.value, bounds("court").height.value, 0.5f)
    }

    @Test
    fun `SideBySide with the same height keeps every item in large text`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                Column(Modifier.height(500.dp)) {
                    SideBySide(Modifier.fillMaxWidth(), sameHeight = true) { item ->
                        Box(item.heightIn(min = 56.dp).testTag("a"))
                        Box(item.heightIn(min = 56.dp).testTag("b"))
                    }
                }
            }
        }
        listOf("a", "b").forEach { tag ->
            val h = compose.onNodeWithTag(tag).getBoundsInRoot().height
            assertTrue("$tag fait $h", h >= 56.dp - 0.5.dp && h < 100.dp)
        }
    }
}
