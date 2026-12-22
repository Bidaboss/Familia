package fr.familia.app.core.ui

import androidx.compose.ui.graphics.Color
import fr.familia.app.core.theme.Fam
import org.junit.Assert.assertTrue
import org.junit.Test

/** FamButton reads at 4.5:1 at least, on and off, in both tones (AUDIT-11). */
class FamButtonContrastTest {

    private fun assertReadable(name: String, text: Color, back: Color) {
        val ratio = contrast(text, back)
        assertTrue("$name : $ratio:1", ratio >= 4.5f)
    }

    @Test
    fun `every state of the button is readable`() {
        assertReadable("principal", Color.White, FamButtonTone.Family.strong)
        assertReadable("principal voyage", Color.White, FamButtonTone.Trip.strong)
        assertReadable("éteint", Fam.InkSoft, Fam.Sand)
        assertReadable("secondaire", Fam.Ink, Fam.Surface)
        assertReadable("secondaire voyage", Fam.TripNavy, Fam.Surface)
        assertReadable("supprimer", Fam.Danger, Fam.Surface)
        assertReadable("éteint sans fond", Fam.InkSoft, Fam.Cream)
        assertReadable("lien", FamButtonTone.Family.strong, Fam.Cream)
        assertReadable("lien voyage", FamButtonTone.Trip.strong, Fam.TripSky)
    }
}
