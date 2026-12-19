package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A text never breaks in a word beside its buttons (audit design 19/12, AUDIT-1): the buttons stay
 * beside it while its longest word has room, and go under it otherwise.
 */
@RunWith(RobolectricTestRunner::class)
// Real text widths: without the native graphics, every word measures 0.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class WordsBesideTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(name: String, width: Dp, whole: Boolean = false) {
        compose.setContent {
            FamiliaTheme {
                val style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading)
                Box(Modifier.width(width)) {
                    WordsBeside(
                        words = listOf(KeptWords(name, style, whole)),
                        lead = 42.dp,
                        gap = 0.dp,
                        start = { Text(name, style = style) },
                    ) {
                        TextButton(onClick = {}) { Text("Renommer") }
                        TextButton(onClick = {}) { Text("Supprimer") }
                    }
                }
            }
        }
    }

    private fun buttonUnderText(name: String): Boolean {
        val text = compose.onNodeWithText(name).getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Renommer").getUnclippedBoundsInRoot()
        return button.top >= text.bottom
    }

    @Test
    fun `a short name keeps its buttons beside it`() {
        show("Famille Martin", 328.dp)
        assertTrue(!buttonUnderText("Famille Martin"))
    }

    @Test
    fun `a name whose longest word has no room puts the buttons under it`() {
        show("Famille Lefèvre-Durand", 328.dp)
        assertTrue(buttonUnderText("Famille Lefèvre-Durand"))
    }

    @Test
    fun `a title kept whole goes over its buttons when it has no room on one line`() {
        show("Les cousins", 300.dp, whole = true)
        assertTrue(buttonUnderText("Les cousins"))
    }
}
