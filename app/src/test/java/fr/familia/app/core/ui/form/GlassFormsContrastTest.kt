package fr.familia.app.core.ui.form

import androidx.compose.ui.graphics.Color
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.contrast
import org.junit.Assert.assertTrue
import org.junit.Test

/** The new colors of the forms in glass read at 4.5:1 at least (AUDIT-12). */
class GlassFormsContrastTest {

    private fun assertReadable(name: String, text: Color, back: Color) {
        val ratio = contrast(text, back)
        assertTrue("$name : $ratio:1", ratio >= 4.5f)
    }

    @Test
    fun `a chosen pill of a trip, the failed save and « Changer » are readable`() {
        assertReadable("pastille choisie d'un voyage", Color.White, Fam.TripBlue)
        assertReadable("échec d'enregistrement", Fam.Danger, Fam.DangerPale)
        assertReadable("bouton du bas d'un voyage", Fam.TripNavy, FamiliaFabDefaults.Container)
        assertReadable("« Changer » de la date de naissance", Fam.Accent, Fam.Surface)
    }
}
