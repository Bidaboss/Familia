package fr.familia.app.core.grimace

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Drawn faces for the tests of récit 160, like those of the mock-up: never a real person, never a
 * real photo (the repository is public). Each face says where ML Kit would see it: its box, its
 * eyes 0.66 r apart and 0.1 r above the centre, its nose 0.12 r below, its lean.
 */
data class DrawnFace(val cx: Float, val cy: Float, val r: Float, val tilt: Float = 0f) {

    private fun turned(dx: Float, dy: Float): FacePoint {
        val a = Math.toRadians(tilt.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        return FacePoint(cx + dx * c - dy * s, cy + dx * s + dy * c)
    }

    fun detected(): DetectedFace = DetectedFace(
        left = cx - 0.92f * r,
        top = cy - r,
        right = cx + 0.92f * r,
        bottom = cy + r,
        leftEye = turned(-0.33f * r, -0.1f * r),
        rightEye = turned(0.33f * r, -0.1f * r),
        nose = turned(0f, 0.12f * r),
        rollDegrees = tilt,
    )
}

/** A sky-blue picture with skin-coloured drawn faces on it. */
fun drawnPhoto(width: Int, height: Int, faces: List<DrawnFace>): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.rgb(156, 198, 230))
    val skin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(242, 201, 168) }
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 30, 24) }
    faces.forEach { f ->
        canvas.save()
        canvas.rotate(f.tilt, f.cx, f.cy)
        canvas.drawOval(RectF(f.cx - 0.92f * f.r, f.cy - f.r, f.cx + 0.92f * f.r, f.cy + f.r), skin)
        canvas.drawCircle(f.cx - 0.33f * f.r, f.cy - 0.1f * f.r, 0.09f * f.r, ink)
        canvas.drawCircle(f.cx + 0.33f * f.r, f.cy - 0.1f * f.r, 0.09f * f.r, ink)
        canvas.restore()
    }
    return bitmap
}

/** A family photo of [count] faces in a row, of different sizes, on a 1 280 × 960 picture. */
fun rowOfFaces(count: Int): List<DrawnFace> = List(count) { i ->
    val step = 1280f / (count + 1)
    DrawnFace(cx = step * (i + 1), cy = 480f, r = minOf(step * 0.42f, 160f) * (1f - 0.04f * (i % 3)))
}
