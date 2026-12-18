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
        val ownWindows = passed.mapNotNull { (path, file) ->
            val count = dialog.findAll(file.readText()).count()
            if (count > (KEPT[path] ?: 0)) "$path $count" else null
        }
        assertTrue("Fenêtres à passer sur FamConfirmDialog : $ownWindows", ownWindows.isEmpty())
        val small = passed.flatMap { (path, file) ->
            val text = file.readText()
            Regex("""\bTextButton\(""").findAll(text)
                .filter { "56.dp" !in callOf(text, it.range.last + 1) }
                .map { "$path:${text.take(it.range.first).count { c -> c == '\n' } + 1}" }
                .toList()
        }
        assertTrue("Boutons sous 56 dp (utilise FamDialogButton) : $small", small.isEmpty())
    }

    /** The arguments of the call opened just before [from], up to its closing parenthesis. */
    private fun callOf(text: String, from: Int): String {
        var depth = 1
        var i = from
        while (i < text.length && depth > 0) {
            when (text[i]) {
                '(' -> depth++
                ')' -> depth--
            }
            i++
        }
        return text.substring(from, i)
    }

    companion object {
        /** Goes down with each module passed; never up. */
        const val DIALOG_CEILING = 46

        /** The parts passed, as a piece of their path under the source root. */
        val DONE = listOf(
            "fr/familia/app/core/",
            "fr/familia/app/feature/trips/",
            "fr/familia/app/feature/gifts/",
            "fr/familia/app/feature/events/",
            "fr/familia/app/feature/members/",
            "fr/familia/app/feature/polls/",
            "fr/familia/app/feature/feed/",
            "fr/familia/app/feature/recipes/",
            "fr/familia/app/feature/goodnews/",
            "fr/familia/app/feature/albums/",
            "fr/familia/app/feature/announcements/",
            "fr/familia/app/feature/capsules/",
            "fr/familia/app/feature/yearago/",
            "fr/familia/app/feature/whoisit/",
            "fr/familia/app/feature/firststeps/",
        )

        /** Windows that keep their own layout (a picker, a recorder, a list to choose from), with how many; their buttons through FamDialogButton. */
        val KEPT = mapOf(
            "fr/familia/app/core/ui/form/TimeBox.kt" to 1,
            "fr/familia/app/feature/trips/TripPickers.kt" to 1,
            "fr/familia/app/feature/trips/voice/VoiceNotes.kt" to 1,
            "fr/familia/app/feature/trips/enrich/TripEnrichScreen.kt" to 1,
            "fr/familia/app/feature/gifts/surprise/admin/OfferedSurprisesScreen.kt" to 1,
            "fr/familia/app/feature/gifts/notebook/NotebookScreen.kt" to 1,
            "fr/familia/app/feature/events/bring/BringPanel.kt" to 1,
            "fr/familia/app/feature/events/carpool/CarpoolSection.kt" to 1,
            "fr/familia/app/feature/events/edit/EventRepeatSection.kt" to 1,
            "fr/familia/app/feature/members/MembersScreen.kt" to 1,
            "fr/familia/app/feature/members/admin/AdministrationScreen.kt" to 2,
            "fr/familia/app/feature/members/manage/ManageFamilyScreen.kt" to 1,
            "fr/familia/app/feature/members/photo/MemberPhotoEditor.kt" to 1,
            "fr/familia/app/feature/polls/detail/PollDetailScreen.kt" to 1,
            "fr/familia/app/feature/polls/edit/HelpFormSections.kt" to 1,
            "fr/familia/app/feature/polls/edit/PollEditScreen.kt" to 1,
            "fr/familia/app/feature/recipes/RecipePicker.kt" to 1,
            "fr/familia/app/feature/firststeps/FirstStepsHomeCard.kt" to 1,
        )
    }
}
