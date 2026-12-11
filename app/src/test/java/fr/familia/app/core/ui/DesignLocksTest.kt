package fr.familia.app.core.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Locks of the design audit of 11/12 (AUDIT-9): a message goes through [LocalSnackbarHost], never a
 * Toast ([AppMessages] or [LocalSay]), and no text is drawn under 14 sp. Both stay at 0.
 */
class DesignLocksTest {

    private val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }

    private fun sources(): Sequence<File> = root.walkTopDown().filter { it.isFile && it.extension == "kt" }

    private fun File.path(): String = relativeTo(root).invariantSeparatorsPath

    @Test
    fun `no Toast, the snackbar of the app says it`() {
        val toast = Regex("""Toast\.makeText""")
        val found = sources().flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (toast.containsMatchIn(line)) "${file.path()}:${i + 1}" else null }
        }.toList()
        assertTrue(
            "${found.size} Toast (plafond $TOAST_CEILING). Passe par AppMessages.say ou LocalSay : ${found.joinToString()}",
            found.size <= TOAST_CEILING,
        )
    }

    @Test
    fun `no text under 14 sp`() {
        val found = sources().flatMap { file ->
            file.readLines().flatMapIndexed { i, line ->
                if (file.path() in SMALL_ALLOWED) emptyList() else smallSizes(line).map { "${file.path()}:${i + 1} ($it sp)" }
            }
        }.toList()
        assertTrue(
            "${found.size} textes sous 14 sp (plafond $SMALL_CEILING) : ${found.joinToString()}",
            found.size <= SMALL_CEILING,
        )
    }

    @Test
    fun `the edit forms are in glass, no clay left`() {
        val clay = Regex("""\b(LocalClayColors|ClayCard|ClaySpacing)\b""")
        val found = GLASS_FORMS.flatMap { path ->
            File(root, path).readLines().mapIndexedNotNull { i, line -> if (clay.containsMatchIn(line)) "$path:${i + 1}" else null }
        }
        assertTrue("Argile dans un formulaire en Verre (AUDIT-12) : ${found.joinToString()}", found.isEmpty())
    }

    @Test
    fun `the reader of sizes sees the plain and the conditional sizes`() {
        assertTrue(smallSizes("Text(a, fontSize = 12.sp)") == listOf(12.0))
        assertTrue(smallSizes("fontSize = if (big) 16.sp else 13.5.sp,") == listOf(13.5))
        assertTrue(smallSizes("style = x.copy(fontSize = 14.sp, letterSpacing = 0.8.sp)").isEmpty())
        assertTrue(smallSizes("lineHeight = 12.sp").isEmpty())
    }

    private companion object {
        val size = Regex("""fontSize\s*=\s*(?:if\s*\([^)]*\)\s*)?(\d+(?:\.\d+)?)\.sp(?:\s*else\s*(\d+(?:\.\d+)?)\.sp)?""")

        fun smallSizes(line: String): List<Double> =
            size.findAll(line).flatMap { it.groupValues.drop(1) }.filter { it.isNotEmpty() }.map { it.toDouble() }.filter { it < 14 }.toList()

        /** 14 on 11/12, 0 since « Toast et petits textes » (AUDIT-9). */
        const val TOAST_CEILING = 0

        /** 37 on 11/12, 0 since « Toast et petits textes » (AUDIT-9). */
        const val SMALL_CEILING = 0

        /** The edit forms dressed in glass (AUDIT-12, maquette validée le 11/12). */
        val GLASS_FORMS = listOf(
            "fr/familia/app/feature/events/edit/EventEditScreen.kt",
            "fr/familia/app/feature/expenses/ExpenseEditScreen.kt",
            "fr/familia/app/feature/members/edit/MemberEditScreen.kt",
            "fr/familia/app/feature/members/profile/FicheParts.kt",
            "fr/familia/app/feature/trips/TripFormParts.kt",
            "fr/familia/app/feature/trips/edit/TripEditScreen.kt",
            "fr/familia/app/feature/trips/place/PlaceEditScreen.kt",
            "fr/familia/app/feature/trips/step/StepEditScreen.kt",
        )

        /** The counters of the round of « Tout Familia » stay at 12 sp, in their small pill (audit 11/12). */
        val SMALL_ALLOWED = setOf("fr/familia/app/core/navigation/AllFamiliaRound.kt")
    }
}
