package fr.familia.app.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BalancedRowsTest {

    @Test
    fun `the 13 colors never leave one alone on the last line`() {
        assertEquals(listOf(5, 4, 4), balancedLines(13, 5))
        assertEquals(listOf(4, 3, 3, 3), balancedLines(13, 4))
        assertEquals(listOf(7, 6), balancedLines(13, 7))
        assertEquals(listOf(13), balancedLines(13, 20))
    }

    @Test
    fun `nothing to show gives no line`() {
        assertEquals(emptyList<Int>(), balancedLines(0, 5))
    }
}
