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

    private fun oneFace() = DetectedFace(400f, 300f, 600f, 560f, FacePoint(460f, 400f), FacePoint(540f, 400f), FacePoint(500f, 460f), 0f)
    private val scan get() = FaceScan(1000, 800, listOf(oneFace()))
    private val empty = FaceScan(1000, 800, emptyList())

    @Test
    fun `by hand a grimace arrives in the middle, a quarter of the shorter side`() {
        val at = GrimaceOutfit.handPlacement(empty)
        val outfit = GrimaceOutfit().toggled(Grimace.RED_NOSE, GrimaceTarget.ByHand, 0, at)
        assertEquals(Placement(500f, 400f, 200f, 0f), outfit.free[Grimace.RED_NOSE])
        assertTrue(outfit.isTicked(Grimace.RED_NOSE, GrimaceTarget.ByHand, 0))
        assertTrue(outfit.toggled(Grimace.RED_NOSE, GrimaceTarget.ByHand, 0, at).isEmpty)
    }

    @Test
    fun `a grimace by hand is moved and resized, never below its smallest size`() {
        val outfit = GrimaceOutfit().toggled(Grimace.MOUSTACHE, GrimaceTarget.ByHand, 0, GrimaceOutfit.handPlacement(empty))
        val pick = GrimacePick.Free(Grimace.MOUSTACHE)
        val moved = outfit.adjusted(pick, 30f, -20f, 2f)
        assertEquals(Placement(530f, 380f, 400f, 0f), moved.free[Grimace.MOUSTACHE])
        val tiny = moved.adjusted(pick, 0f, 0f, 0.0001f)
        assertEquals(GrimaceOutfit.MIN_FREE_SIZE, tiny.free.getValue(Grimace.MOUSTACHE).size)
    }

    @Test
    fun `a worn grimace moved by hand keeps its tweak until it is put again`() {
        val outfit = GrimaceOutfit().toggled(Grimace.RED_NOSE, everyone, 1)
        val pick = GrimacePick.Worn(0, GrimacePlace.NOSE)
        val base = outfit.drawn(scan).single().placement
        val moved = outfit.adjusted(pick, 10f, 5f, 10f).drawn(scan).single().placement
        assertEquals(base.centerX + 10f, moved.centerX, 0.01f)
        assertEquals(base.centerY + 5f, moved.centerY, 0.01f)
        assertEquals(base.size * GrimaceOutfit.MAX_SCALE, moved.size, 0.01f)
        val again = outfit.adjusted(pick, 10f, 5f, 1f).toggled(Grimace.PIG_NOSE, face(1), 1)
        assertEquals(GrimacePlacement.place(Grimace.PIG_NOSE, oneFace()), again.drawn(scan).single().placement)
    }

    @Test
    fun `removing the grimace touched keeps the others`() {
        val outfit = GrimaceOutfit()
            .toggled(Grimace.RED_NOSE, everyone, 1)
            .toggled(Grimace.CAT_EARS, everyone, 1)
            .toggled(Grimace.STAR_GLASSES, GrimaceTarget.ByHand, 1, GrimaceOutfit.handPlacement(scan))
        val noNose = outfit.without(GrimacePick.Worn(0, GrimacePlace.NOSE))
        assertEquals(listOf(Grimace.CAT_EARS), noNose.grimacesOf(0))
        assertTrue(Grimace.STAR_GLASSES in noNose.free)
        assertEquals(null, noNose.grimaceOf(GrimacePick.Worn(0, GrimacePlace.NOSE)))
        val noGlasses = noNose.without(GrimacePick.Free(Grimace.STAR_GLASSES))
        assertTrue(noGlasses.free.isEmpty())
    }

    @Test
    fun `drawn puts the head first, the nose last, and the grimaces by hand on top`() {
        val outfit = GrimaceOutfit()
            .toggled(Grimace.RED_NOSE, everyone, 1)
            .toggled(Grimace.PARTY_HAT, everyone, 1)
            .toggled(Grimace.GIANT_GLASSES, everyone, 1)
            .toggled(Grimace.MOUSTACHE, GrimaceTarget.ByHand, 1, GrimaceOutfit.handPlacement(scan))
        assertEquals(
            listOf(Grimace.PARTY_HAT, Grimace.GIANT_GLASSES, Grimace.RED_NOSE, Grimace.MOUSTACHE),
            outfit.drawn(scan).map { it.grimace },
        )
    }
}
