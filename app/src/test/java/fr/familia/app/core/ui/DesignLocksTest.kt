package fr.familia.app.core.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Locks of the design audit of 11/12 (AUDIT-9): a message goes through [LocalSnackbarHost], never a
 * Toast ([AppMessages] or [LocalSay]), and no text is drawn under 14 sp. Both stay at 0.
 * Locks of AUDIT-25 (18/12): buttons side by side go through [SideBySide], and the threshold of
 * large text is [isLargeText], never a number written on a screen. Both only go down.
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
            file.readLines().flatMapIndexed { i, line -> smallSizes(line).map { "${file.path()}:${i + 1} ($it sp)" } }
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
    fun `buttons side by side go through SideBySide`() {
        val found = sources().flatMap { file -> weightedButtons(file.readText()).map { "${file.path()}:$it" } }.toList()
        assertTrue(
            "${found.size} boutons en weight(1f) hors SideBySide (plafond $WEIGHTED_BUTTON_CEILING). " +
                "Passe par SideBySide { item -> … }, qui les empile en grande police : ${found.joinToString()}",
            found.size <= WEIGHTED_BUTTON_CEILING,
        )
    }

    @Test
    fun `SideBySide gets the same height by its parameter, never by hand`() {
        val found = sources().flatMap { file -> handMadeSameHeight(file.readText()).map { "${file.path()}:$it" } }.toList()
        assertTrue(
            "Hauteur commune à la main dans SideBySide (AUDIT-34 : en grande police, le 1er bouton prend toute la hauteur, " +
                "les autres 0 dp). Utilise SideBySide(sameHeight = true) : ${found.joinToString()}",
            found.isEmpty(),
        )
    }

    @Test
    fun `the reader of SideBySide sees the height made by hand`() {
        assertTrue(handMadeSameHeight("SideBySide(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) { item -> A(item) }") == listOf(1))
        assertTrue(handMadeSameHeight("SideBySide(spacing = 12.dp) { item ->\n  QuickButton(tool, item.fillMaxHeight())\n}") == listOf(2))
        assertTrue(handMadeSameHeight("SideBySide(Modifier.fillMaxWidth(), sameHeight = true) { item -> A(item) }").isEmpty())
        assertTrue(handMadeSameHeight("Row(Modifier.height(IntrinsicSize.Min)) { A(Modifier.weight(1f).fillMaxHeight()) }").isEmpty())
    }

    @Test
    fun `a TextStyle written on a screen keeps the font of the theme`() {
        val found = sources().filterNot { it.path() == "fr/familia/app/core/theme/Type.kt" }
            .flatMap { file -> bareTextStyles(file.readText()).map { "${file.path()}:$it" } }.toList()
        assertTrue(
            "${found.size} TextStyle(...) sans police, donc en Roboto (audit design 20/12). " +
                "Ajoute .inRunningFont(), .inLabelFont() ou .inTitleFont() : ${found.joinToString()}",
            found.isEmpty(),
        )
    }

    @Test
    fun `no calendar emoji in the code, the app draws it`() {
        // 🗓️ (and the old 📅) shows « July 17 » on many Android phones (audit design 21/12): the code names
        // Picto.Calendar.emoji and draws it through PictoText, ModuleEmoji or FamiliaPicto.
        val found = sources().filterNot { it.path() == "fr/familia/app/core/ui/FamiliaPicto.kt" }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (calendarInCode(line)) "${file.path()}:${i + 1}" else null }
        }.toList()
        assertTrue(
            "${found.size} 🗓️ écrits dans le code (« July 17 » sur Android). Utilise Picto.Calendar.emoji, " +
                "affiché par PictoText, ModuleEmoji ou FamiliaPicto : ${found.joinToString()}",
            found.isEmpty(),
        )
        val res = listOf(File("src/main/res/values"), File("app/src/main/res/values")).first { it.exists() }
        val name = Regex("""<string name="([^"]+)">""")
        val texts = res.listFiles().orEmpty().filter { it.extension == "xml" }.flatMap { file ->
            file.readLines().filter { line -> CALENDARS.any { it in line } }.mapNotNull { name.find(it)?.groupValues?.get(1) }
        }
        val unknown = texts.filterNot { it in CALENDAR_TEXTS }
        assertTrue(
            "Textes avec 🗓️ hors de la liste des textes dessinés par PictoText ou GlassButton : ${unknown.joinToString()}",
            unknown.isEmpty(),
        )
    }

    @Test
    fun `the reader of calendars skips the comments`() {
        assertTrue(calendarInCode("    Text(\"🗓️\", style = big)"))
        assertTrue(!calendarInCode("    /** « 🗓️ Événement »: the pill. */"))
        assertTrue(!calendarInCode("    * « 🗓️ Choisir le sam. 19 »"))
        assertTrue(!calendarInCode("    val a = 1 // ☀️ and 🗓️"))
        assertTrue(!calendarInCode("    MyDayLine(\"day\", Picto.Calendar.emoji, label)"))
    }

    @Test
    fun `the threshold of large text is isLargeText`() {
        val written = Regex("""fontScale\s*(>=|>|<=|<)\s*\d""")
        val found = sources().flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (written.containsMatchIn(line)) "${file.path()}:${i + 1}" else null }
        }.toList()
        assertTrue(
            "${found.size} seuils de police écrits à la main (plafond $THRESHOLD_CEILING). " +
                "Utilise isLargeText() ou LARGE_TEXT_SCALE : ${found.joinToString()}",
            found.size <= THRESHOLD_CEILING,
        )
    }

    /**
     * AUDIT-36 (TRA-103): a field of words on one line hides what was typed in large text. It takes
     * oneLineField() and oneLineFieldMaxLines(); numbers, years and searches keep `singleLine = true`.
     */
    @Test
    fun `no new field stays on one line in large text`() {
        val found = sources().flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if ("singleLine = true" in line && !line.trimStart().startsWith("*")) "${file.path()}:${i + 1}" else null }
        }.toList()
        assertTrue(
            "${found.size} champs « singleLine = true » (plafond $SINGLE_LINE_CEILING). " +
                "Pour un champ de texte, utilise oneLineField() : ${found.joinToString()}",
            found.size <= SINGLE_LINE_CEILING,
        )
    }

    @Test
    fun `the reader of buttons sees a pair in weight, not the one in SideBySide`() {
        assertTrue(weightedButtons("Row { GlassButton(a, onClick = b, modifier = Modifier.weight(1f)) }") == listOf(1))
        assertTrue(weightedButtons("Row {\n  Button(\n    onClick = b,\n    modifier = Modifier.weight(1f).heightIn(min = 56.dp),\n  ) { Text(a) }\n}") == listOf(2))
        assertTrue(weightedButtons("SideBySide { item -> GlassButton(a, onClick = b, modifier = item) }").isEmpty())
        assertTrue(weightedButtons("Row { Text(a, Modifier.weight(1f)); BackButton(onClick = b) }").isEmpty())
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

        /** 🗓️ with or without its variation selector, and 📅. */
        val CALENDARS = listOf("\uD83D\uDDD3", "\uD83D\uDCC5")

        /** The texts that begin with 🗓️ and are drawn by PictoText or GlassButton, which draw the picto. */
        val CALENDAR_TEXTS = setOf("post_event_chip", "post_event_chosen", "poll_choose_leader", "bring_see_event", "capsule_shortcut_pick")

        /** A 🗓️ on a line of code, not in a comment. */
        fun calendarInCode(line: String): Boolean {
            val trimmed = line.trimStart()
            if (trimmed.startsWith("*") || trimmed.startsWith("/*") || trimmed.startsWith("//")) return false
            val code = line.substringBefore("// ")
            return CALENDARS.any { it in code }
        }

        /** 14 on 11/12, 0 since « Toast et petits textes » (AUDIT-9). */
        const val TOAST_CEILING = 0

        /** 37 on 11/12, 0 since « Toast et petits textes » (AUDIT-9). */
        const val SMALL_CEILING = 0

        /** 25 on 18/12, 0 since the PR Voyages of AUDIT-25. */
        const val WEIGHTED_BUTTON_CEILING = 0

        /** 16 on 18/12, 0 since the PR Voyages of AUDIT-25. */
        const val THRESHOLD_CEILING = 0

        /** The numbers, years, searches, sizes and durations left on 22/12. */
        const val SINGLE_LINE_CEILING = 26

        private val buttonCall = Regex("""\b((?:[A-Z]\w*)?Button)\(""")

        /** The lines of [source] where a call to a «…Button» gets Modifier.weight(1f) among its arguments. */
        fun weightedButtons(source: String): List<Int> = buttonCall.findAll(source).mapNotNull { call ->
            var end = call.range.last + 1
            var depth = 1
            while (depth > 0 && end < source.length) {
                when (source[end]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                end++
            }
            val args = source.substring(call.range.last + 1, end)
            if ("Modifier.weight(1f)" in args) source.substring(0, call.range.first).count { it == '\n' } + 1 else null
        }.toList()

        private val sideBySideCall = Regex("""\bSideBySide\(""")
        private val itemStretched = Regex("""\bitem\.fillMax(Height|Size)\(""")

        /** The lines where a SideBySide gets IntrinsicSize in its arguments, or an item is stretched by hand. */
        fun handMadeSameHeight(source: String): List<Int> {
            fun lineOf(index: Int) = source.substring(0, index).count { it == '\n' } + 1
            val inArgs = sideBySideCall.findAll(source).mapNotNull { call ->
                var end = call.range.last + 1
                var depth = 1
                while (depth > 0 && end < source.length) {
                    when (source[end]) {
                        '(' -> depth++
                        ')' -> depth--
                    }
                    end++
                }
                if ("IntrinsicSize" in source.substring(call.range.last + 1, end)) lineOf(call.range.first) else null
            }
            val stretched = itemStretched.findAll(source).map { lineOf(it.range.first) }
            return (inArgs + stretched).distinct().sorted().toList()
        }

        private val textStyleCall = Regex("""(?<![\w.])(?:androidx\.compose\.ui\.text\.)?TextStyle\(""")
        private val themedFont = Regex("""^\.in(Running|Label|Title)Font\(\)""")

        /**
         * The lines of [source] where a TextStyle(...) has no fontFamily and is neither given the font of
         * the theme (.inRunningFont() and its sisters) nor merged into a style that has one. A measure
         * (an emoji, a drop) needs no font.
         */
        fun bareTextStyles(source: String): List<Int> = textStyleCall.findAll(source).mapNotNull { call ->
            val lineStart = source.lastIndexOf('\n', call.range.first) + 1
            val before = source.substring(lineStart, call.range.first)
            var end = call.range.last + 1
            var depth = 1
            while (depth > 0 && end < source.length) {
                when (source[end]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                end++
            }
            val args = source.substring(call.range.last + 1, end)
            val skip = before.trimStart().startsWith("import") || "fontFamily" in args || "merge(" in before || "measure(" in before ||
                themedFont.containsMatchIn(source.substring(end, minOf(source.length, end + 20)))
            if (skip) null else source.substring(0, call.range.first).count { it == '\n' } + 1
        }.toList()

        /** The edit forms dressed in glass (AUDIT-12, maquette validée le 11/12). */
        val GLASS_FORMS = listOf(
            "fr/familia/app/feature/events/edit/EventEditScreen.kt",
            "fr/familia/app/feature/members/edit/MemberEditScreen.kt",
            "fr/familia/app/feature/members/profile/FicheParts.kt",
            "fr/familia/app/feature/trips/TripFormParts.kt",
            "fr/familia/app/feature/trips/edit/TripEditScreen.kt",
            "fr/familia/app/feature/trips/place/PlaceEditScreen.kt",
            "fr/familia/app/feature/trips/step/StepEditScreen.kt",
        )
    }
}
