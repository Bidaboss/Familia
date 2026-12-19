package fr.familia.app.core.grimace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Touching the tiles of the editor, for everyone or for one face. */
class GrimaceOutfitTest {

    private val everyone = GrimaceTarget.Everyone
    private fun face(n: Int) = GrimaceTarget.Face(n - 1)

    @Test
    fun `a grimace touched for everyone goes on every face`() {
        val outfit = GrimaceOutfit().toggled(Grimace.RED_NOSE, everyone, 3)
        assertTrue((0 until 3).all { outfit.wears(it, Grimace.RED_NOSE) })
        assertTrue(outfit.isTicked(Grimace.RED_NOSE, everyone, 3))
    }

    @Test
    fun `touched again for everyone it leaves every face`() {
        val outfit = GrimaceOutfit().toggled(Grimace.RED_NOSE, everyone, 3).toggled(Grimace.RED_NOSE, everyone, 3)
        assertTrue(outfit.isEmpty)
    }

    @Test
    fun `for everyone the tile is ticked only when all wear it`() {
        val outfit = GrimaceOutfit().toggled(Grimace.MOUSTACHE, face(2), 3)
        assertFalse(outfit.isTicked(Grimace.MOUSTACHE, everyone, 3))
        assertTrue(outfit.isTicked(Grimace.MOUSTACHE, face(2), 3))
        // Touched for everyone while one face wears it: it goes on all of them.
        val all = outfit.toggled(Grimace.MOUSTACHE, everyone, 3)
        assertTrue(all.isTicked(Grimace.MOUSTACHE, everyone, 3))
    }

    @Test
    fun `another grimace at the same place replaces the first`() {
        val outfit = GrimaceOutfit()
            .toggled(Grimace.RED_NOSE, face(1), 2)
            .toggled(Grimace.PIG_NOSE, face(1), 2)
        assertEquals(listOf(Grimace.PIG_NOSE), outfit.grimacesOf(0))
    }

    @Test
    fun `a face wears one grimace per place, in the order nose, mouth, eyes, head`() {
        val outfit = Grimace.entries.fold(GrimaceOutfit()) { o, g -> o.toggled(g, face(1), 1) }
        assertEquals(
            listOf(Grimace.PIG_NOSE, Grimace.MOUSTACHE, Grimace.STAR_GLASSES, Grimace.PARTY_HAT),
            outfit.grimacesOf(0),
        )
    }

    @Test
    fun `removing the grimaces of one face keeps the others`() {
        val outfit = GrimaceOutfit().toggled(Grimace.CAT_EARS, everyone, 3).withoutFace(1)
        assertEquals(setOf(0, 2), outfit.dressedFaces)
        assertFalse(outfit.isTicked(Grimace.CAT_EARS, everyone, 3))
    }

    @Test
    fun `everything removed`() {
        val outfit = GrimaceOutfit().toggled(Grimace.CAT_EARS, everyone, 3).cleared()
        assertTrue(outfit.isEmpty)
    }

    @Test
    fun `with no face nothing is ticked for everyone`() {
        assertFalse(GrimaceOutfit().isTicked(Grimace.RED_NOSE, everyone, 0))
        assertTrue(GrimaceOutfit().toggled(Grimace.RED_NOSE, everyone, 0).isEmpty)
    }
}
