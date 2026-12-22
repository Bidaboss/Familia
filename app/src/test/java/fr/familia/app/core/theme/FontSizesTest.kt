package fr.familia.app.core.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One scale of text and one button (audit design du 11/12, AUDIT-11). Counts the `fontSize = N.sp`
 * written by hand outside core/theme (use [FamSize] or a style of the theme) and the buttons drawn
 * screen by screen in feature/ (use FamButton or FamRoundButton). Both counts may only go down,
 * module by module: Accueil et gazette, Famille, Cadeaux, Planning et Sondages, Albums, Voyages.
 */
class FontSizesTest {

    private val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }

    private fun count(regex: Regex, where: (String) -> Boolean): Map<String, Int> = root.walkTopDown()
        .filter { it.isFile && it.extension == "kt" && where(it.invariantSeparatorsPath) }
        .associate { it.relativeTo(root).invariantSeparatorsPath to regex.findAll(it.readText()).count() }
        .filterValues { it > 0 }

    private fun top(counts: Map<String, Int>) = counts.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" }

    @Test
    fun `no new text size written by hand`() {
        val counts = count(Regex("""fontSize = \d+(\.\d+)?\.sp""")) { !it.contains("/core/theme/") }
        val total = counts.values.sum()
        assertTrue("$total fontSize en dur (plafond $SIZE_CEILING). Utilise FamSize.* ; les plus gros : ${top(counts)}", total <= SIZE_CEILING)
    }

    @Test
    fun `no new button drawn screen by screen`() {
        val counts = count(Regex("""(?m)^\s*((private|internal) )?fun \w*Button\(""")) { it.contains("/feature/") }
        val total = counts.values.sum()
        assertTrue("$total boutons maison dans feature/ (plafond $BUTTON_CEILING). Utilise FamButton ; les plus gros : ${top(counts)}", total <= BUTTON_CEILING)
    }

    private companion object {
        /** 11/12 : 629 ; 469 with Accueil et gazette ; 452 with Famille ; 446 with Cadeaux ; 414 with Planning et Sondages ; 116 with Voyages ; 38 with the rest (left: sizes off the scale, emojis, drawings) ; 37 on 22/12 ; 3 with the emojis on FamEmoji. Lower it in each module PR; never raise it. */
        const val SIZE_CEILING = 3

        /** 11/12 : 50 ; 49 without TripDeleteButton (AUDIT-12) ; 48 then 45 on 22/12. Lower it in each module PR; never raise it. */
        const val BUTTON_CEILING = 45
    }
}
