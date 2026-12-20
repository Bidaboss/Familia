package fr.familia.app.core.grimace

import android.content.Context
import android.graphics.Canvas
import androidx.core.content.ContextCompat

/**
 * Draws the grimaces into a picture (récit 160): the copy sent to the gazette carries them in its
 * pixels, so nothing about the faces travels next to it.
 */
class GrimaceRenderer(private val context: Context) {

    /**
     * Draws the [outfit] of [scan] on [canvas], a picture [scale] times as big as the scanned one, in
     * the order of [GrimaceOutfit.drawn]: the head first, the nose last, those put by hand on top.
     */
    fun draw(canvas: Canvas, scan: FaceScan, outfit: GrimaceOutfit, scale: Float) {
        outfit.drawn(scan).forEach { draw(canvas, it.grimace, it.placement, scale) }
    }

    private fun draw(canvas: Canvas, grimace: Grimace, placement: Placement, scale: Float) {
        val drawing = ContextCompat.getDrawable(context, grimace.drawing)?.mutate() ?: return
        val half = placement.size * scale / 2f
        if (half < 1f) return
        drawing.setBounds(-half.toInt(), -half.toInt(), half.toInt(), half.toInt())
        val saved = canvas.save()
        canvas.translate(placement.centerX * scale, placement.centerY * scale)
        canvas.rotate(placement.rotationDegrees)
        drawing.draw(canvas)
        canvas.restoreToCount(saved)
    }
}
