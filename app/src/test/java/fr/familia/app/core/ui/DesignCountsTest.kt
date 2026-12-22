package fr.familia.app.core.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * What the counts of the design left out (audit design du 21/12, TRA-109): colors named in white and
 * black, buttons of Material used raw, loading screens, corners and weights written by hand. Each
 * count is the one of today and may only go down: whoever lowers one lowers its ceiling in the same
 * PR, whoever goes over it uses the common part named in the message.
 */
class DesignCountsTest {

    private val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }

    private fun check(what: String, regex: Regex, ceiling: Int, instead: String, where: (String) -> Boolean) {
        val counts = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .associate { it.relativeTo(root).invariantSeparatorsPath to it }
            .filterKeys(where)
            .mapValues { (_, file) -> regex.findAll(file.readText()).count() }
            .filterValues { it > 0 }
        val total = counts.values.sum()
        val top = counts.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" }
        assertTrue("$total $what (plafond $ceiling). $instead ; les plus gros : $top", total <= ceiling)
    }

    private fun outOfTheme(path: String) = !path.contains("/core/theme/")

    @Test
    fun `no new Color White or Black`() =
        check("Color.White ou Color.Black hors de core/theme", Regex("""\bColor\.(White|Black)\b"""), 484, "Utilise Fam.*", ::outOfTheme)

    @Test
    fun `no new raw button of Material`() =
        check(
            "boutons Material bruts dans feature/", Regex("""\b(Button|OutlinedButton|TextButton|FilledTonalButton)\("""), 102,
            "Utilise FamButton ou FamDialogButton (AUDIT-32)",
        ) { it.contains("/feature/") }

    @Test
    fun `no new LoadingState`() =
        check("LoadingState(", Regex("""\bLoadingState\("""), 27, "Montre un squelette de la page", ::outOfTheme)

    @Test
    fun `no new corner written by hand`() =
        check("RoundedCornerShape(N.dp) hors de core/theme", Regex("""RoundedCornerShape\(\d+(\.\d+)?\.dp\)"""), 141, "Utilise FamRadius.*", ::outOfTheme)

    @Test
    fun `no new FontWeight Black`() =
        check("FontWeight.Black hors de core/theme", Regex("""\bFontWeight\.Black\b"""), 39, "La plus grosse graisse des titres est ExtraBold", ::outOfTheme)
}
