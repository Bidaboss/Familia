package fr.familia.app.core.theme

import fr.familia.app.core.ui.contrast
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The « ticket » of the gazette and of Publier on the tokens of [Fam] (AUDIT-10, 11/12): every text
 * stays at 4.5:1 at least, as before.
 */
class TicketContrastTest {

    private fun assertReadable(name: String, text: Color, back: Color) {
        val ratio = contrast(text, back)
        assertTrue("$name : $ratio:1", ratio >= 4.5f)
    }

    @Test
    fun `the white text of the bands`() {
        assertReadable("terracotta", Color.White, Fam.BandTerracotta)
        assertReadable("bleu", Color.White, Fam.BandBlue)
        assertReadable("vert", Color.White, Fam.BandGreen)
        assertReadable("étiquette", Fam.Ink, Fam.BandLabel)
    }

    @Test
    fun `the texts of the body, the foot and Publier`() {
        assertReadable("texte doux sur la crème", Fam.InkSoft, Fam.Cream)
        assertReadable("pilule des réactions", Fam.InkSoft, Fam.Sand)
        assertReadable("lien", Fam.Accent, Fam.Cream)
        assertReadable("Publier grisé", Fam.InkSoft, Fam.Sand)
        assertReadable("choix coché de Publier", Fam.Ink, Fam.AccentPale)
        assertReadable("pastel d'avatar", Fam.Ink, FamPastels.minBy { contrast(Fam.Ink, it) })
    }
}
