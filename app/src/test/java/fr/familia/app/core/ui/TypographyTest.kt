package fr.familia.app.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * French typography of every text of the app (audit du 18/12, AUDIT-33, TRA-11 et FAM-25): no ordinary
 * space before « : ; ? ! » nor inside « », so a sign never goes alone to the next line, and one
 * apostrophe for the whole app (’). To fix the texts: `node scripts/typographie-textes.mjs`.
 */
class TypographyTest {

    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }

    /** Every text of a <string> or an <item>, with its file and line. */
    private val texts: List<Pair<String, String>> = res.listFiles().orEmpty()
        .filter { it.isDirectory && it.name.startsWith("values") }
        .flatMap { dir -> dir.listFiles().orEmpty().filter { it.name.startsWith("strings") && it.extension == "xml" } }
        .flatMap { file ->
            val xml = file.readText()
            BODY.findAll(xml).map { match ->
                val line = xml.take(match.range.first).count { it == '\n' } + 1
                "${file.parentFile.name}/${file.name}:$line" to match.groupValues[2]
            }.toList()
        }

    @Test
    fun `the texts are found`() {
        assertTrue("Aucun texte lu dans ${res.absolutePath}", texts.size > 1000)
    }

    @Test
    fun `no ordinary space before a sign nor inside the quotes`() {
        val wrong = texts.filter { (_, text) -> SPACE_BEFORE_SIGN.containsMatchIn(text) || SPACE_IN_QUOTES.containsMatchIn(text) }
        assertEquals(
            "Espace ordinaire avant « : ; ? ! » ou dans « » (lance node scripts/typographie-textes.mjs) : " +
                wrong.take(10).joinToString { it.first },
            0,
            wrong.size,
        )
    }

    @Test
    fun `no thin space that the fonts cannot draw`() {
        // Nunito and the other fonts of the app have no U+202F: Android draws it, and the sign after it,
        // with a fallback font (thinner, greyer). U+00A0 is in every font of the app.
        val wrong = texts.filter { (_, text) -> '\u202F' in text || "&#8239;" in text || "&#x202F;" in text }
        assertEquals(
            "Espace fine U+202F au lieu de U+00A0 (lance node scripts/typographie-textes.mjs) : " + wrong.take(10).joinToString { it.first },
            0,
            wrong.size,
        )
    }

    @Test
    fun `one apostrophe for the whole app`() {
        val wrong = texts.filter { (_, text) -> '\'' in text }
        assertEquals(
            "Apostrophe droite au lieu de ’ (lance node scripts/typographie-textes.mjs) : " + wrong.take(10).joinToString { it.first },
            0,
            wrong.size,
        )
    }

    private companion object {
        val BODY = Regex("""<(string|item)\b[^>]*>([\s\S]*?)</\1>""")
        val SPACE_BEFORE_SIGN = Regex(""" [:;?!]""")
        val SPACE_IN_QUOTES = Regex("""« | »""")
    }
}
