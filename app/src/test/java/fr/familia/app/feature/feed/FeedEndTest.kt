package fr.familia.app.feature.feed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** « Voir plus ancien » disparaît à la fin de la gazette (retour du 29/11). */
class FeedEndTest {

    @Test
    fun `the first window always offers more`() {
        assertFalse(feedEnded(1, mapOf(1 to 0)))
    }

    @Test
    fun `going back with no card more is the end`() {
        assertTrue(feedEnded(2, mapOf(1 to 7, 2 to 7)))
    }

    @Test
    fun `going back with new cards is not the end`() {
        assertFalse(feedEnded(2, mapOf(1 to 7, 2 to 12)))
    }

    @Test
    fun `while the window loads there may be more`() {
        assertFalse(feedEnded(3, mapOf(1 to 7, 2 to 12)))
        assertFalse(feedEnded(2, mapOf(2 to 5)))
    }
}
