package fr.familia.app.feature.tree

import fr.familia.app.core.model.FamilyTree
import fr.familia.app.core.model.MonthChallenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class TreeTest {
    private val december = YearMonth.of(2026, 12)

    @Test
    fun `the levels follow the leaves, like the server`() {
        assertEquals(0, FamilyTree(0).level)
        assertEquals(20, FamilyTree(0).leavesToNextLevel)
        assertEquals(1, FamilyTree(20).level)
        assertEquals(6, FamilyTree(1000).level)
        assertNull(FamilyTree(1000).leavesToNextLevel)
    }

    @Test
    fun `the tree blooms the month of a challenge achieved`() {
        assertTrue(FamilyTree(10, listOf("2026-12")).bloomed(december))
        assertFalse(FamilyTree(10, listOf("2026-12")).bloomed(YearMonth.of(2027, 1)))
    }

    @Test
    fun `the gauge never goes past its target`() {
        assertEquals(0.35f, MonthChallenge(december, "20 photos de Noël", "🎄", 20, 7, false).fraction, 0.001f)
        assertEquals(1f, MonthChallenge(december, "x", "", 20, 25, true).fraction, 0.001f)
        assertEquals(0f, MonthChallenge(december, "x", "", 0, 3, false).fraction, 0.001f)
    }
}
