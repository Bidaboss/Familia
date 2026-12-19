package fr.familia.app.core.grimace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which faces get a number: 6 at most, the biggest, none too far away, from left to right. */
class FaceSelectionTest {

    private fun selected(faces: List<DrawnFace>, width: Int = 1280) =
        FaceSelection.select(faces.map { it.detected() }, width)

    @Test
    fun `a photo without a face has no number`() {
        assertTrue(selected(emptyList()).isEmpty())
    }

    @Test
    fun `one face is face 1`() {
        val faces = selected(rowOfFaces(1))
        assertEquals(1, faces.size)
        assertEquals(640f, faces[0].centerX, 0.5f)
    }

    @Test
    fun `three faces are numbered from left to right`() {
        val faces = selected(rowOfFaces(3).reversed())
        assertEquals(3, faces.size)
        assertEquals(faces.sortedBy { it.centerX }, faces)
    }

    @Test
    fun `of eight faces only the six biggest are kept, then numbered from left to right`() {
        val row = rowOfFaces(6).map { it.copy(r = 60f) } +
            listOf(DrawnFace(100f, 100f, 42f), DrawnFace(1180f, 100f, 42f))
        val faces = selected(row)
        assertEquals(6, faces.size)
        assertTrue(faces.all { it.height == 120f })
        assertEquals(faces.sortedBy { it.centerX }, faces)
    }

    @Test
    fun `a face narrower than 6 percent of the photo is left out`() {
        // 1 280 px wide: 6 % is 76.8 px. A face of r = 40 is 73.6 px wide, one of r = 45 is 82.8 px.
        val faces = selected(listOf(DrawnFace(300f, 300f, 40f), DrawnFace(800f, 300f, 45f)))
        assertEquals(1, faces.size)
        assertEquals(800f, faces[0].centerX, 0.5f)
    }

    @Test
    fun `a leaning head is still a face`() {
        assertEquals(1, selected(listOf(DrawnFace(640f, 480f, 150f, tilt = 25f))).size)
    }
}
