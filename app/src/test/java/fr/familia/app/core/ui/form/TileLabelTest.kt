package fr.familia.app.core.ui.form

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileLabelTest {
    @Test
    fun aLineThatCutsAWordIsSeen() {
        // AUDIT-14: « Destinatio » then « n » cuts the word.
        assertTrue(breaksInsideWord("Destination", 10))
        // Between two words, at the end, or after a hyphen: no cut.
        assertFalse(breaksInsideWord("Mon voyage", 4))
        assertFalse(breaksInsideWord("Destination", 11))
        assertFalse(breaksInsideWord("Aller-retour", 6))
    }
}
