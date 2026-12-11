package fr.familia.app.core.ui

import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.PublishColors
import org.junit.Assert.assertTrue
import org.junit.Test

/** « Publier » while nothing is written stays readable (audit design du 11/12: 2.7:1 before). */
class PublishOffContrastTest {

    @Test
    fun `the grey Publier reads at 4,5 to 1 at least`() {
        val ratio = contrast(Fam.InkSoft, PublishColors.OffFill)
        assertTrue("$ratio:1", ratio >= 4.5f)
    }
}
