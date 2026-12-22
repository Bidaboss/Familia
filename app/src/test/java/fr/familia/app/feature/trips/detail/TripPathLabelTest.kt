package fr.familia.app.feature.trips.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the label of the chosen day goes on the drawn path (VOA-103, AUDIT-36). */
class TripPathLabelTest {

    private val canvas = Size(300f, 200f)
    private val stops = listOf(Offset(50f, 100f), Offset(150f, 100f))

    private fun faults(box: Rect, cut: Boolean = false) = labelFaults(box, stops, round = 20f, canvas = canvas, cut = cut)

    @Test
    fun `beside every stop and whole, it is a good place`() = assertEquals(0, faults(Rect(180f, 80f, 290f, 120f)))

    @Test
    fun `a stop counts from the edge of its round`() = assertEquals(10, faults(Rect(165f, 80f, 290f, 120f)))

    @Test
    fun `cut words are better than a hidden stop, a hidden stop better than out of the drawing`() {
        val cut = faults(Rect(180f, 80f, 290f, 120f), cut = true)
        val covering = faults(Rect(60f, 80f, 290f, 120f))
        val outside = faults(Rect(180f, 80f, 320f, 120f))
        assertTrue("$cut < $covering < $outside", cut < covering && covering < outside)
    }
}
