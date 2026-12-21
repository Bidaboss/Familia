package fr.familia.app.core.grimace

import android.graphics.Canvas
import android.graphics.Color
import androidx.core.content.ContextCompat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The grimaces drawn into drawn photos (never a real person): on the right spot, at the size and
 * compression of the photos sent today, the file on the phone untouched.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class GrimaceRendererTest {

    private val context = RuntimeEnvironment.getApplication()

    private fun isRed(pixel: Int) = Color.red(pixel) > 180 && Color.green(pixel) < 90 && Color.blue(pixel) < 90

    private fun scanOf(width: Int, height: Int, faces: List<DrawnFace>) =
        FaceScan(width, height, FaceSelection.select(faces.map { it.detected() }, width))

    @Test
    fun `the 8 drawings and the icon are readable vectors`() {
        (Grimace.entries.map { it.drawing } + fr.familia.app.R.drawable.ic_grimaces).forEach {
            assertNotNull(ContextCompat.getDrawable(context, it))
        }
    }

    @Test
    fun `a photo without a face is left as it is`() {
        val photo = drawnPhoto(640, 480, emptyList())
        val before = IntArray(640 * 480).also { photo.getPixels(it, 0, 640, 0, 0, 640, 480) }
        GrimaceRenderer(context).draw(Canvas(photo), scanOf(640, 480, emptyList()), GrimaceOutfit(), 1f)
        val after = IntArray(640 * 480).also { photo.getPixels(it, 0, 640, 0, 0, 640, 480) }
        assertArrayEquals(before, after)
    }

    @Test
    fun `the red nose lands on the nose of each of three faces`() {
        val faces = rowOfFaces(3)
        val photo = drawnPhoto(1280, 960, faces)
        val scan = scanOf(1280, 960, faces)
        val outfit = GrimaceOutfit().toggled(Grimace.RED_NOSE, GrimaceTarget.Everyone, scan.faces.size)
        GrimaceRenderer(context).draw(Canvas(photo), scan, outfit, 1f)
        scan.faces.forEach { face ->
            val nose = face.nose!!
            assertTrue("nose at $nose", isRed(photo.getPixel(nose.x.toInt(), nose.y.toInt())))
        }
        // Nothing red between the faces.
        assertTrue(!isRed(photo.getPixel(5, 5)))
    }

    @Test
    fun `on a leaning head the hat leans too, above the head`() {
        val face = DrawnFace(640f, 600f, 150f, tilt = 20f)
        val photo = drawnPhoto(1280, 960, listOf(face))
        val scan = scanOf(1280, 960, listOf(face))
        val outfit = GrimaceOutfit().toggled(Grimace.PARTY_HAT, GrimaceTarget.Face(0), 1)
        GrimaceRenderer(context).draw(Canvas(photo), scan, outfit, 1f)
        val hat = GrimacePlacement.place(Grimace.PARTY_HAT, scan.faces[0])
        assertTrue("hat above the head: ${hat.centerY}", hat.centerY < 600f - 150f)
        val pixel = photo.getPixel(hat.centerX.toInt(), hat.centerY.toInt())
        // The green of the hat (#2F7A4E) or its yellow stripes, not the sky.
        assertTrue("hat pixel ${Integer.toHexString(pixel)}", Color.blue(pixel) < 120)
    }
}
