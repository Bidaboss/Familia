package fr.familia.app.core.share

import org.junit.Assert.assertEquals
import org.junit.Test

/** AUDIT-29 (TRA-04): a title too long for the share image is cut after a whole word, never inside one. */
class ShareTextTest {

    /** A line holds [perLine] letters; words never break across lines, as StaticLayout does. */
    private fun lines(perLine: Int): (String) -> Int = lines@{ text ->
        // A word longer than the line would break inside: never accepted.
        if (text.split(" ").any { it.length > perLine }) return@lines Int.MAX_VALUE
        var count = 1
        var used = 0
        for (word in text.split(" ")) {
            val need = if (used == 0) word.length else used + 1 + word.length
            if (need <= perLine || used == 0) {
                used = need
            } else {
                count++
                used = word.length
            }
        }
        count
    }

    @Test
    fun `a long title ends after its last whole word`() {
        assertEquals("Les grandes vacances…", fitWords("Les grandes vacances en Bretagne", 2, lines(11)))
    }

    @Test
    fun `a punctuation before the cut is dropped`() {
        assertEquals("Le pique-nique…", fitWords("Le pique-nique, puis la plage du soir", 1, lines(16)))
    }

    @Test
    fun `a single word longer than the line is the only one cut by letters`() {
        assertEquals("Anticonst…", fitWords("Anticonstitutionnellement", 1, lines(10)))
    }
}
