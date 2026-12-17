package fr.familia.app.core.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One window to ask before an action (audit design du 17/12, AUDIT-2): [FamConfirmDialog], with
 * buttons of 56 dp and a red button for a deletion. The windows written screen by screen
 * (`AlertDialog(` outside core/ui) may only go down, module by module: Voyages, Cadeaux,
 * Événements, Membres, Sondages, then the rest. In a part already passed ([DONE]), no window of its
 * own is left, except the ones that keep their layout ([KEPT]: a choice of several, a picker),
 * and every TextButton is 56 dp high.
 */
class DialogsTest {

    private val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }

    private fun files(where: (String) -> Boolean) = root.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .map { it.relativeTo(root).invariantSeparatorsPath to it }
        .filter { where(it.first) }

    private val dialog = Regex("""\bAlertDialog\(""")

    @Test
    fun `no new window written screen by screen`() {
        val counts = files { !it.contains("/core/ui/") }
            .associate { (path, file) -> path to dialog.findAll(file.readText()).count() }
            .filterValues { it > 0 }
        val total = counts.values.sum()
        val top = counts.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" }
        assertTrue("$total AlertDialog hors de core/ui (plafond $DIALOG_CEILING). Utilise FamConfirmDialog ; les plus gros : $top", total <= DIALOG_CEILING)
    }

    @Test
    fun `the parts already passed use the common window and buttons of 56 dp`() {
        val passed = files { path -> DONE.any { path.contains(it) } && !path.endsWith("core/ui/FamDialog.kt") }.toList()
        val ownWindows = passed.filter { (path, file) -> path !in KEPT && dialog.containsMatchIn(file.readText()) }.map { it.first }
        assertTrue("Fenêtres à passer sur FamConfirmDialog : $ownWindows", ownWindows.isEmpty())
        val small = passed.flatMap { (path, file) ->
            file.readLines().withIndex()
                .filter { (_, line) -> "TextButton(" in line && "56.dp" !in line }
                .map { "$path:${it.index + 1}" }
        }
        assertTrue("Boutons de fenêtre sous 56 dp (utilise FamDialogButton) : $small", small.isEmpty())
    }

    companion object {
        /** Goes down with each module passed; never up. */
        const val DIALOG_CEILING = 133

        /** The parts passed, as a piece of their path under the source root. */
        val DONE = listOf("fr/familia/app/core/")

        /** Windows that keep their own layout, their buttons through FamDialogButton. */
        val KEPT = setOf("fr/familia/app/core/ui/form/TimeBox.kt")
    }
}
