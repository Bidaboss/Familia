package fr.familia.app.core.grimace

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.content.ContextCompat
import fr.familia.app.core.photo.PhotoSizing
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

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

    @Test
    fun `the copy sent wears its grimaces, at the size of today, and the photo on the phone does not change`() = runTest {
        // A big photo (2 560 px): faces are found at 1 280 px, the copy is sent at 1 600 px.
        val faces = listOf(DrawnFace(1280f, 900f, 300f))
        val big = drawnPhoto(2560, 1920, faces)
        val file = File(context.cacheDir, "drawn-family.png").apply { outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val original = file.readBytes()
        val scanned = faces.map { it.copy(cx = it.cx / 2f, cy = it.cy / 2f, r = it.r / 2f) }
        val scan = scanOf(1280, 960, scanned)
        val outfit = GrimaceOutfit().toggled(Grimace.RED_NOSE, GrimaceTarget.Everyone, 1)

        val (photo, thumb) = GrimacePhoto(context).encodeForUpload(Uri.fromFile(file), scan, outfit)

        val sent = BitmapFactory.decodeByteArray(photo, 0, photo.size)
        assertEquals(PhotoSizing.PHOTO_MAX_SIDE, sent.width)
        assertTrue(photo.size <= PhotoSizing.PHOTO_LIMIT_BYTES)
        assertTrue(thumb.size <= PhotoSizing.THUMB_LIMIT_BYTES)
        val nose = scan.faces[0].nose!!
        val scale = sent.width / 1280f
        assertTrue(isRed(sent.getPixel((nose.x * scale).toInt(), (nose.y * scale).toInt())))
        assertArrayEquals(original, file.readBytes())
    }
}
