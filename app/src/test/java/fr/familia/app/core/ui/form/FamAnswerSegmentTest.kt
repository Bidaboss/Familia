package fr.familia.app.core.ui.form

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** « Je viens · Peut-être · Non » on one line (AUDIT-3 of 19/12). Fictional names only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class FamAnswerSegmentTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a part keeps a third of the track, less its edge, its inset and its margins`() {
        // (300 - 2 × (1.5 + 3)) / 3 - 2 × (2 + 2) = 97 - 8 = 89.
        assertEquals(89f, answerPartRoom(300.dp).value, 0.01f)
    }

    @Test
    fun `a part of a two-part track keeps half of it, less a breath on each side (coup de main)`() {
        // (300 - 2 × (1.5 + 3)) / 2 - 2 × (2 + 2) - 2 × 6 = 145.5 - 8 - 12 = 125.5.
        assertEquals(125.5f, answerPartRoom(300.dp, parts = 2).value, 0.01f)
    }

    private fun show(scale: Float, width: Int, chosen: MutableList<RsvpStatus>, status: RsvpStatus? = null) {
        compose.setContent {
            FamiliaTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    RsvpChoices(status, onChoose = { chosen += it }, modifier = Modifier.width(width.dp).testTag("track"), who = "Noé")
                }
            }
        }
    }

    @Test
    fun `at 100 percent the three words hold on one line, even on 320 dp`() {
        show(1f, 288, mutableListOf())
        val height = compose.onNodeWithTag("track").fetchSemanticsNode().size.height / compose.density.density
        assertTrue("track of $height dp", height < 70f)
    }

    @Test
    fun `each part of the line is touched on the whole 56 of the track`() {
        show(1f, 332, mutableListOf())
        listOf("Je viens", "Peut-être", "Je ne viens pas").forEach { word ->
            val node = compose.onNodeWithContentDescription("Noé\u00A0: $word").fetchSemanticsNode()
            val height = node.size.height / compose.density.density
            assertTrue("$word touched on $height dp", height >= 56f)
        }
    }

    @Test
    fun `at 200 percent the three parts are stacked`() {
        show(2f, 332, mutableListOf())
        val height = compose.onNodeWithTag("track").fetchSemanticsNode().size.height / compose.density.density
        assertTrue("stack of $height dp", height >= 3 * 56f + 2 * 8f)
    }

    @Test
    fun `a touch chooses, a touch on the part chosen does nothing`() {
        val chosen = mutableListOf<RsvpStatus>()
        show(1f, 332, chosen, status = RsvpStatus.Yes)
        compose.onNodeWithContentDescription("Noé\u00A0: Je viens").assertIsSelected().performClick()
        compose.onNodeWithContentDescription("Noé\u00A0: Peut-être").performClick()
        compose.waitForIdle()
        assertEquals(listOf(RsvpStatus.Maybe), chosen)
        assertEquals(3, compose.onAllNodesWithContentDescription("Noé\u00A0: ", substring = true).fetchSemanticsNodes().size)
    }
}
