package fr.familia.app.core.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripKind
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Partage d'un voyage v1 (03/12): the three cards of the mock-up, drawn into the « captures-ecrans »
 * artefact to compare by eye. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TripShareCardDrawTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private fun trip(title: String, kind: TripKind = TripKind.Classic) = Trip(
        id = "t1", title = title, startDate = LocalDate.of(2027, 8, 30), endDate = LocalDate.of(2027, 9, 12),
        participantIds = listOf("m1"), readerIds = listOf("m1"), creatorId = "m1", creatorName = "Camille", kind = kind,
    )

    /** A stand-in for the photo of a trip: a sky over a sea. */
    private fun photo(): Bitmap = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawPaint(
            Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, 900f, intArrayOf(0xFF9CC9E8.toInt(), 0xFFE8D9B5.toInt(), 0xFF2F6E8E.toInt()), null, Shader.TileMode.CLAMP)
            },
        )
    }

    @Test
    fun `a trip says its title and its dates, its kind in the pill, nothing else`() {
        val content = tripShare(context, trip("Croisière fjords", TripKind.Cruise), LocalDate.of(2027, 6, 1))
        assertEquals("🚢 Croisière", content.tripTag)
        assertEquals(listOf("30\u00A0août → 12\u00A0septembre 2027"), content.lines)
        assertNull(content.photo)
        assertNull(content.festiveDate)
        assertEquals("https://familia-93286.web.app/o/trip/t1", content.link)
        assertFalse(content.text.contains("Camille"))
        assertEquals("✈️ Voyage", tripShare(context, trip("Été", TripKind.RoadTrip)).tripTag)
    }

    @Test
    fun `the cards of the mock-up are drawn square`() {
        val cards = listOf(
            "a_photo" to tripShare(context, trip("Croisière fjords", TripKind.Cruise), photo = photo()),
            "b_globe" to tripShare(context, trip("Croisière fjords", TripKind.Cruise)),
            "c_titre_long" to tripShare(context, trip("Grandes vacances d'été en famille au bord de la mer avec les cousins de Val-de-Brume"), photo = photo()),
            "c_titre_long_globe" to tripShare(context, trip("Grandes vacances d'été en famille au bord de la mer avec les cousins de Val-de-Brume")),
        )
        for ((name, content) in cards) {
            assertNotNull(content.tripTag)
            val bitmap = drawShareCard(context, content)
            assertEquals(1080, bitmap.width)
            assertEquals(1080, bitmap.height)
            assertTrue(bitmap.getPixel(1079, 1079) != 0)
            File("build/outputs/roborazzi").mkdirs()
            File("build/outputs/roborazzi/partage_voyage_$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
