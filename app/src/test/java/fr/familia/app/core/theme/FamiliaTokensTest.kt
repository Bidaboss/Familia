package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Color
import fr.familia.app.core.ui.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one palette (maquette « palette et états », DESIGN-3): each text color reads on cream and on white. */
class FamiliaTokensTest {

    private val texts = mapOf(
        "Ink" to Fam.Ink,
        "InkSoft" to Fam.InkSoft,
        "Accent" to Fam.Accent,
        "Success" to Fam.Success,
        "Danger" to Fam.Danger,
        "Mention" to Fam.Mention,
    )

    @Test
    fun `every text color reads on cream and on white`() {
        val low = texts.flatMap { (name, color) ->
            listOf("crème" to Fam.Cream, "blanc" to Fam.Surface).mapNotNull { (back, b) ->
                contrast(color, b).takeIf { it < 4.5f }?.let { "$name sur $back : ${"%.2f".format(it)}:1" }
            }
        }
        assertTrue("Contraste trop faible : $low", low.isEmpty())
    }

    @Test
    fun `white reads on the filled colors`() {
        val low = listOf(Fam.Ink, Fam.Accent, Fam.Success, Fam.Danger, Fam.Mention).filter { contrast(Color.White, it) < 4.5f }
        assertTrue("Texte blanc illisible sur : $low", low.isEmpty())
    }

    @Test
    fun `pale backgrounds keep their own ink readable`() {
        assertTrue(contrast(Fam.Success, Fam.SuccessPale) >= 4.5f)
        assertTrue(contrast(Fam.Danger, Fam.DangerPale) >= 4.5f)
        assertTrue(contrast(Fam.Ink, Fam.AccentPale) >= 4.5f)
        // Accent text on AccentPale is 4.46:1: it stays in ink (tile « Fête » of the Planning).
        assertTrue(contrast(Fam.Accent, Fam.AccentPale) < 4.5f)
        assertTrue(contrast(Fam.Ink, Fam.Sand) >= 4.5f)
        assertTrue(contrast(Fam.Ink, Fam.Highlight) >= 4.5f)
    }

    @Test
    fun `a field border stands out at 3 to 1`() {
        assertTrue(contrast(Fam.Edge, Fam.Cream) >= 3f)
    }

    @Test
    fun `four corners, 12 16 24 and round`() {
        assertEquals(listOf(12f, 16f, 24f), listOf(FamRadius.Small, FamRadius.Card, FamRadius.Large).map { it.value })
    }
}
