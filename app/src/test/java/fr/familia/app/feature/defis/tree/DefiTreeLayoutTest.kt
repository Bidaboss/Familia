package fr.familia.app.feature.defis.tree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The challenge tree's geometry: fixed draw, never shrinks, guests never overlap. */
class DefiTreeLayoutTest {
    private val all = (1..12).toSet()

    @Test
    fun sameInputsGiveTheSameTree() {
        DefiTreeSpecies.entries.forEach { species ->
            assertEquals(defiTreeLayout(species, 7, setOf(2, 5), 4), defiTreeLayout(species, 7, setOf(2, 5), 4))
        }
    }

    @Test
    fun theTrunkNeverGetsSmaller() {
        DefiTreeSpecies.entries.forEach { species ->
            var lastHeight = 0f
            var lastWidth = 0f
            for (stage in 2..12) {
                val trunk = defiTreeLayout(species, stage).branches.first()
                val height = trunk.y0 - trunk.y1
                assertTrue("$species $stage height", height >= lastHeight - 0.5f)
                assertTrue("$species $stage width", trunk.width >= lastWidth - 0.1f)
                lastHeight = height
                lastWidth = trunk.width
            }
        }
    }

    @Test
    fun everyStageAddsBranches() {
        DefiTreeSpecies.entries.forEach { species ->
            val counts = (2..11).map { defiTreeLayout(species, it).branches.size }
            assertTrue("$species $counts", counts.zipWithNext().all { (a, b) -> b >= a })
        }
    }

    @Test
    fun theTreeStaysInsideItsBox() {
        DefiTreeSpecies.entries.forEach { species ->
            for (stage in 1..12) {
                val l = defiTreeLayout(species, stage, all, 12)
                l.leaves.forEach {
                    assertTrue("$species $stage", it.x - it.rx >= 0f && it.x + it.rx <= DefiTreeLayout.WIDTH && it.y - it.rx >= 0f)
                }
            }
        }
    }

    @Test
    fun fruitsHangOnlyForWonMonths() {
        DefiTreeSpecies.entries.forEach { species ->
            assertTrue(defiTreeLayout(species, 12, emptySet()).fruits.isEmpty())
            val won = setOf(3, 8)
            val fruits = defiTreeLayout(species, 12, won).fruits
            assertTrue(fruits.isNotEmpty())
            assertTrue(fruits.all { it.month in won })
            // A month not reached yet hangs nothing.
            assertTrue(defiTreeLayout(species, 5, setOf(8)).fruits.isEmpty())
        }
    }

    @Test
    fun guestsArriveInOrderAndNeverOverlap() {
        DefiTreeSpecies.entries.forEach { species ->
            for (stage in 1..12) {
                for (count in 0..12) {
                    val slots = defiTreeLayout(species, stage, emptySet(), count).animals
                    assertEquals(DefiAnimal.entries.take(count), slots.map { it.animal })
                    slots.forEach {
                        assertTrue(it.size <= it.cellWidth + 0.01f && it.size <= it.cellHeight + 0.01f)
                        assertTrue(it.size <= DefiTreeLayout.MAX_ANIMAL_SIZE)
                    }
                    for (i in slots.indices) for (j in i + 1 until slots.size) {
                        val a = slots[i]
                        val b = slots[j]
                        val apart = abs(a.x - b.x) >= (a.size + b.size) / 2f - 0.01f ||
                            abs(a.y - b.y) >= (a.size + b.size) / 2f - 0.01f
                        assertTrue("$species $stage $count ${a.animal} ${b.animal}", apart)
                    }
                }
            }
        }
    }

    @Test
    fun theFiveTreesTakeTurnsFromTheOliveTree() {
        assertEquals(DefiTreeSpecies.OLIVE, DefiTreeSpecies.ofYear(1))
        assertEquals(DefiTreeSpecies.OAK, DefiTreeSpecies.ofYear(2))
        assertEquals(DefiTreeSpecies.APPLE, DefiTreeSpecies.ofYear(5))
        assertEquals(DefiTreeSpecies.OLIVE, DefiTreeSpecies.ofYear(6))
    }
}
