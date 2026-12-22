package fr.familia.app.core.ui.form

import org.junit.Assert.assertEquals
import org.junit.Test

class OneLineFieldTest {
    @Test
    fun `a pasted line break becomes a space, the cursor keeps its place`() {
        val pasted = "Gâteau\naux pommes\r\n"
        assertEquals("Gâteau aux pommes  ", pasted.onOneLine())
        assertEquals(pasted.length, pasted.onOneLine().length)
    }
}
