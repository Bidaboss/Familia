package fr.familia.app.feature.a11y

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import fr.familia.app.core.ui.contrast
import fr.familia.app.feature.home.DateCream
import fr.familia.app.feature.home.GREETING_SHADE
import fr.familia.app.feature.trips.list.HERO_SHADE
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Text on a photo (AUDIT-36, ACC-101 and VOA-102): the dark shade behind it keeps 4.5:1 even on a white
 * photo. The contrast pass on the screens cannot see it: no photo loads in a test, and the card of the
 * next trip is read as one sentence.
 */
class ShadeContrastTest {

    @Test
    fun `the date of the Accueil is readable on a white photo`() = check(DateCream, GREETING_SHADE)

    @Test
    fun `the name of the next trip is readable on a white photo`() = check(Color.White, HERO_SHADE)

    private fun check(text: Color, shade: Color) {
        val ratio = contrast(text, shade.compositeOver(Color.White))
        assertTrue("$ratio, il faut 4,5", ratio >= 4.5f)
    }
}
