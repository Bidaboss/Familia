package fr.familia.app.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * What TalkBack says of a touch (audit design du 18/12, TRA-22): every `clickable` and
 * `combinedClickable` names its role or its action, in its arguments or in a `semantics` of the same
 * chain, and every long press names what it does. A touch that means nothing to TalkBack (the dark
 * part around a sheet) is a `pointerInput`, not a `clickable`. Both stay at 0.
 */
class TouchLabelsTest {

    private val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }

    private fun found(reader: (String) -> List<Int>): List<String> = root.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .flatMap { file -> reader(file.readText()).map { "${file.relativeTo(root).invariantSeparatorsPath}:$it" } }
        .toList()

    @Test
    fun `every touch says its role or its action`() {
        val bare = found(::bareTouches)
        assertTrue("${bare.size} clickable sans role ni onClickLabel : ${bare.joinToString()}", bare.isEmpty())
    }

    @Test
    fun `every long press says what it does`() {
        val silent = found(::silentLongPresses)
        assertTrue("${silent.size} onLongClick sans onLongClickLabel : ${silent.joinToString()}", silent.isEmpty())
    }

    @Test
    fun `the reader of touches sees the bare ones`() {
        assertEquals(listOf(1), bareTouches("Modifier.clickable(onClick = open)"))
        assertEquals(listOf(2), bareTouches("Modifier\n  .clickable { open() }\n  .padding(8.dp)"))
        assertEquals(listOf(1), bareTouches("Row(Modifier.clickable(onClick = open)) { Text(a, Modifier.semantics { role = Role.Button }) }"))
    }

    @Test
    fun `the reader of touches accepts the named ones`() {
        assertEquals(emptyList<Int>(), bareTouches("Modifier.clickable(role = Role.Button, onClick = open)"))
        assertEquals(emptyList<Int>(), bareTouches("Modifier.clickable(onClickLabel = see) { open() }"))
        assertEquals(emptyList<Int>(), bareTouches("Modifier.clickable(onClick = open)\n  // The name.\n  .clearAndSetSemantics {\n    role = Role.Button\n  }"))
        assertEquals(emptyList<Int>(), bareTouches("// Modifier.clickable(onClick = open)"))
        assertEquals(emptyList<Int>(), bareTouches("import androidx.compose.foundation.clickable"))
    }

    @Test
    fun `the reader of long presses sees the silent ones`() {
        assertEquals(listOf(1), silentLongPresses("Modifier.combinedClickable(role = Role.Button, onLongClick = choose, onClick = open)"))
        assertEquals(emptyList<Int>(), silentLongPresses("Modifier.combinedClickable(onLongClickLabel = a, onLongClick = choose, onClick = open)"))
        assertEquals(emptyList<Int>(), silentLongPresses("Modifier.combinedClickable(onClickLabel = a, onClick = open)"))
    }

    private companion object {
        val touch = Regex("""\.(clickable|combinedClickable)\b(?=\s*[({])""")
        val named = Regex("""\b(role|onClickLabel|onLongClickLabel)\s*=""")

        fun lineOf(source: String, at: Int): Int = source.substring(0, at).count { it == '\n' } + 1

        fun inComment(source: String, at: Int): Boolean {
            val line = source.substring(source.lastIndexOf('\n', at) + 1, at).trimStart()
            return line.startsWith("*") || line.startsWith("/*") || "//" in line
        }

        fun touches(source: String): List<MatchResult> = touch.findAll(source).filterNot { inComment(source, it.range.first) }.toList()

        fun bareTouches(source: String): List<Int> = touches(source)
            .filterNot { call ->
                val args = argumentsEnd(source, call.range.last + 1)
                named.containsMatchIn(source.substring(call.range.first, args)) || chainNamesRole(source, args)
            }
            .map { lineOf(source, it.range.first) }

        fun silentLongPresses(source: String): List<Int> = touches(source)
            .filter { call ->
                val args = source.substring(call.range.first, argumentsEnd(source, call.range.last + 1))
                Regex("""\bonLongClick\s*=""").containsMatchIn(args) && "onLongClickLabel" !in args
            }
            .map { lineOf(source, it.range.first) }

        /** Past the (...) and the {...} that follow [from]. */
        fun argumentsEnd(source: String, from: Int): Int {
            var at = from
            while (true) {
                var next = at
                while (next < source.length && source[next] in " \t") next++
                if (next >= source.length || source[next] !in "({") return at
                at = closing(source, next)
            }
        }

        fun closing(source: String, open: Int): Int {
            var depth = 0
            for (i in open until source.length) {
                if (source[i] in "({") depth++
                if (source[i] in ")}" && --depth == 0) return i + 1
            }
            return source.length
        }

        /** True when a `semantics` of the same chain of modifiers, after [from], sets the role. */
        fun chainNamesRole(source: String, from: Int): Boolean {
            val link = Regex("""\G(?:\s|//[^\n]*\n)*\.(\w+)""")
            var at = from
            while (true) {
                val next = link.find(source, at) ?: return false
                val end = argumentsEnd(source, next.range.last + 1)
                if (next.groupValues[1].endsWith("emantics") && Regex("""\brole\s*=""").containsMatchIn(source.substring(next.range.first, end))) return true
                at = end
            }
        }
    }
}
