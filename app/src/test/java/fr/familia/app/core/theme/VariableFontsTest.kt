package fr.familia.app.core.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.R
import fr.familia.app.core.ui.Caveat
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A variable font keeps its weight whatever was loaded just before it (retour du 30/12: « J'aime » and
 * the « ? » of « Qui est-ce ? » came out thin, Fredoka Bold being loaded right after Nunito Bold).
 * One order only: the phone, and the test, load a font once and keep it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class VariableFontsTest {

    /** How much ink a « ? » takes: a thin font draws less of it than a bold one. */
    private fun ink(family: FontFamily, weight: FontWeight): Int {
        val typeface = createFontFamilyResolver(ApplicationProvider.getApplicationContext()).resolve(family, weight).value as Typeface
        val drawn = Bitmap.createBitmap(200, 260, Bitmap.Config.ARGB_8888)
        Canvas(drawn).drawText("?", 40f, 200f, Paint().apply { this.typeface = typeface; textSize = 200f })
        val pixels = IntArray(200 * 260).also { drawn.getPixels(it, 0, 200, 0, 0, 200, 260) }
        return pixels.count { it != 0 }
    }

    @Test
    fun `bold fonts loaded one right after the other are all bold`() {
        val fonts = listOf(Nunito to R.font.nunito, Fredoka to R.font.fredoka, Fraunces to R.font.fraunces, Caveat to R.font.caveat)
        val bold = fonts.map { (family, _) -> ink(family, FontWeight.Bold) }
        // The file as it is, at its default weight: what a font left without its settings draws.
        val left = fonts.map { (_, file) -> ink(FontFamily(Font(file)), FontWeight.Normal) }
        fonts.indices.forEach { assertNotEquals("font $it", left[it], bold[it]) }
        assertTrue("Fredoka: bold ${bold[1]}, normal", bold[1] > ink(Fredoka, FontWeight.Normal))
    }
}
