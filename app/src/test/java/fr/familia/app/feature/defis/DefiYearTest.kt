package fr.familia.app.feature.defis

import fr.familia.app.core.model.DefiYear
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

/** The years of the tree (arbres-defis-v2): December to November, 12 stages, fruits and animals. */
class DefiYearTest {

    @Test
    fun `December 2026 is the first stage of the first year, November 2027 the last`() {
        val first = DefiYear.of(YearMonth.of(2026, 12), emptyList())
        assertEquals(1, first.index)
        assertEquals(1, first.stage)
        val last = DefiYear.of(YearMonth.of(2027, 11), emptyList())
        assertEquals(1, last.index)
        assertEquals(12, last.stage)
        assertEquals(YearMonth.of(2027, 11), last.end)
        val second = DefiYear.of(YearMonth.of(2027, 12), emptyList())
        assertEquals(2, second.index)
        assertEquals(1, second.stage)
    }

    @Test
    fun `fruits on the months that bloomed, an animal once such a month is over, other years ignored`() {
        val bloomed = listOf("2026-11", "2026-12", "2027-02", "2027-03")
        val march = DefiYear.of(YearMonth.of(2027, 3), bloomed)
        assertEquals(setOf(1, 3, 4), march.fruitedStages)
        assertEquals(2, march.animals)
        val april = DefiYear.of(YearMonth.of(2027, 4), bloomed)
        assertEquals(3, april.animals)
        assertEquals(emptySet<Int>(), DefiYear.of(YearMonth.of(2027, 12), bloomed).fruitedStages)
    }

    @Test
    fun `the forest holds the years over, each with all its animals`() {
        val bloomed = listOf("2026-12", "2027-11", "2028-01")
        assertEquals(emptyList<DefiYear>(), DefiYear.pastYears(YearMonth.of(2027, 11), bloomed))
        val forest = DefiYear.pastYears(YearMonth.of(2028, 1), bloomed)
        assertEquals(1, forest.size)
        assertEquals(12, forest.single().stage)
        assertEquals(setOf(1, 12), forest.single().fruitedStages)
        assertEquals(2, forest.single().animals)
    }
}
