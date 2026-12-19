package fr.familia.app.core.grimace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where each grimace goes on a drawn face, upright or leaning. */
class GrimacePlacementTest {

    private val face = DrawnFace(cx = 500f, cy = 400f, r = 100f)

    @Test
    fun `the size follows the distance between the eyes`() {
        assertEquals(100f, GrimacePlacement.halfHeight(face.detected()), 0.01f)
        assertEquals(200f, GrimacePlacement.halfHeight(face.copy(r = 200f).detected()), 0.01f)
    }

    @Test
    fun `without the eyes the size comes from the box`() {
        val box = face.detected().copy(leftEye = null, rightEye = null)
        assertEquals(100f, GrimacePlacement.halfHeight(box), 0.01f)
    }

    @Test
    fun `the red nose is 0,62 r and centred on the nose`() {
        val p = GrimacePlacement.place(Grimace.RED_NOSE, face.detected())
        assertEquals(500f, p.centerX, 0.01f)
        assertEquals(412f, p.centerY, 0.01f)
        assertEquals(62f, p.size, 0.01f)
        assertEquals(0f, p.rotationDegrees, 0.01f)
    }

    @Test
    fun `the moustache is 1,15 r under the nose`() {
        val p = GrimacePlacement.place(Grimace.MOUSTACHE, face.detected())
        assertEquals(500f, p.centerX, 0.01f)
        assertEquals(440f, p.centerY, 0.01f)
        assertEquals(115f, p.size, 0.01f)
    }

    @Test
    fun `the glasses are 1,75 r on the eyes`() {
        val p = GrimacePlacement.place(Grimace.GIANT_GLASSES, face.detected())
        assertEquals(500f, p.centerX, 0.01f)
        assertEquals(390f, p.centerY, 0.01f)
        assertEquals(175f, p.size, 0.01f)
    }

    @Test
    fun `the ears and the hat sit above the forehead`() {
        val cat = GrimacePlacement.place(Grimace.CAT_EARS, face.detected())
        assertEquals(200f, cat.size, 0.01f)
        assertEquals(400f - 45f - 90f, cat.centerY, 0.01f)
        val bunny = GrimacePlacement.place(Grimace.BUNNY_EARS, face.detected())
        assertEquals(150f, bunny.size, 0.01f)
        assertEquals(400f - 55f - 63f, bunny.centerY, 0.01f)
        val hat = GrimacePlacement.place(Grimace.PARTY_HAT, face.detected())
        assertEquals(105f, hat.size, 0.01f)
        assertEquals(-14f, hat.rotationDegrees, 0.01f)
        assertTrue("the hat is above the head: ${hat.centerY}", hat.centerY < 400f - 100f)
    }

    @Test
    fun `on a leaning head every grimace turns with it`() {
        val leaning = face.copy(tilt = 30f).detected()
        Grimace.entries.forEach { grimace ->
            val expected = if (grimace == Grimace.PARTY_HAT) 30f + GrimacePlacement.HAT_LEAN else 30f
            assertEquals(grimace.name, expected, GrimacePlacement.place(grimace, leaning).rotationDegrees, 0.01f)
        }
        // Leaning clockwise, the top of the head goes to the right: so do the ears.
        val ears = GrimacePlacement.place(Grimace.CAT_EARS, leaning)
        assertTrue("ears at ${ears.centerX}", ears.centerX > 500f + 50f)
        // The nose stays on the nose.
        val nose = GrimacePlacement.place(Grimace.RED_NOSE, leaning)
        val expectedNose = leaning.nose!!
        assertEquals(expectedNose.x, nose.centerX, 0.01f)
        assertEquals(expectedNose.y, nose.centerY, 0.01f)
    }

    @Test
    fun `a face found without eyes nor nose still gets its grimaces inside its box area`() {
        val bare = face.detected().copy(leftEye = null, rightEye = null, nose = null)
        val nose = GrimacePlacement.place(Grimace.PIG_NOSE, bare)
        assertEquals(500f, nose.centerX, 0.01f)
        assertEquals(412f, nose.centerY, 0.01f)
    }
}
