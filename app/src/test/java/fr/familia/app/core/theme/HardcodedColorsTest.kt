package fr.familia.app.core.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Colors are written once, in core/theme ([Fam]). This counts the `Color(0x` still written by hand
 * elsewhere: the count may only go down. Each module that moves to the tokens lowers [CEILING]
 * (main du 04/12 : 661 ; 649 avec GlassColors sur Fam ; 591 avec Cadeaux ; 574 avec Famille ; 568 avec Albums ; 549 avec Planning et Sondages ; 484 avec Accueil et gazette ; 330 avec Voyages ; 323 avec Publier v1 ; 315 avec la feuille Tout Familia ; 312 au 22/12).
 *
 * core/theme is counted too, apart (audit design du 11/12) : only [Fam] (FamiliaTokens.kt) may hold
 * colors freely ; the other palettes of core/theme (Clay, gazette « ticket », Publier…) have their
 * own [THEME_CEILING], which may only go down as they melt into [Fam].
 */
class HardcodedColorsTest {

    private val written = Regex("""Color\(0x""")

    private fun counts(inTheme: Boolean): Map<String, Int> {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        return root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.invariantSeparatorsPath.contains("/core/theme/") == inTheme }
            .filter { it.name != "FamiliaTokens.kt" }
            .associate { it.relativeTo(root).invariantSeparatorsPath to written.findAll(it.readText()).count() }
            .filterValues { it > 0 }
    }

    @Test
    fun `no new color written by hand outside the theme`() {
        val counts = counts(inTheme = false)
        val total = counts.values.sum()
        val top = counts.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" }
        assertTrue(
            "$total couleurs écrites à la main hors de core/theme (plafond $CEILING). Utilise Fam.* ; les plus gros : $top",
            total <= CEILING,
        )
    }

    @Test
    fun `no new color written by hand in the theme outside Fam`() {
        val counts = counts(inTheme = true)
        val total = counts.values.sum()
        val top = counts.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value}" }
        assertTrue(
            "$total couleurs écrites à la main dans core/theme hors de Fam (plafond $THEME_CEILING). Ajoute-les à Fam ; détail : $top",
            total <= THEME_CEILING,
        )
    }

    private companion object {
        /** Lower it in the same PR as the module that moves to the tokens; never raise it. */
        const val CEILING = 304

        /** core/theme outside FamiliaTokens.kt (11/12 : 155 after FamTiles and the dark gazette left ; 154 with the grey text of Publier on Fam ; 105 with FamGazette and PublishColors melted into Fam). Never raise it. */
        const val THEME_CEILING = 105
    }
}
