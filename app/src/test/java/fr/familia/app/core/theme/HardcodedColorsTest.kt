package fr.familia.app.core.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Colors are written once, in core/theme ([Fam]). This counts the `Color(0x` still written by hand
 * elsewhere: the count may only go down. Each module that moves to the tokens lowers [CEILING]
 * (main du 04/12 : 661 ; 649 avec GlassColors sur Fam ; 591 avec Cadeaux ; 574 avec Famille ; 568 avec Albums ; 549 avec Planning et Sondages ; 484 avec Accueil et gazette ; 330 avec Voyages ; 323 avec Publier v1).
 */
class HardcodedColorsTest {

    private val written = Regex("""Color\(0x""")

    private fun counts(): Map<String, Int> {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        return root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.invariantSeparatorsPath.contains("/core/theme/") }
            .associate { it.relativeTo(root).invariantSeparatorsPath to written.findAll(it.readText()).count() }
            .filterValues { it > 0 }
    }

    @Test
    fun `no new color written by hand outside the theme`() {
        val counts = counts()
        val total = counts.values.sum()
        val top = counts.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" }
        assertTrue(
            "$total couleurs écrites à la main hors de core/theme (plafond $CEILING). Utilise Fam.* ; les plus gros : $top",
            total <= CEILING,
        )
    }

    private companion object {
        /** Lower it in the same PR as the module that moves to the tokens; never raise it. */
        const val CEILING = 323
    }
}
