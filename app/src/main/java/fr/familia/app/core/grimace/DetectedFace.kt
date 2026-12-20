package fr.familia.app.core.grimace

import kotlin.math.hypot

/** A point of a photo, in the pixels of the picture the faces were looked for in. */
data class FacePoint(val x: Float, val y: Float)

/**
 * One face found on a photo, in the pixels of the scanned picture (longest side 1 280 px, upright).
 * Only what places a grimace is kept: the box, the eyes, the nose, and how much the head leans.
 * Nothing that describes the person, and nothing is saved or sent (récit 160).
 *
 * [leftEye] and [rightEye] are the eyes on the left and on the right of the picture, whatever the
 * photo was taken with. [rollDegrees] is how much the head leans, clockwise on the screen.
 */
data class DetectedFace(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val leftEye: FacePoint? = null,
    val rightEye: FacePoint? = null,
    val nose: FacePoint? = null,
    val rollDegrees: Float = 0f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    /** The distance between the eyes, or null when one eye was not found. */
    val eyeDistance: Float?
        get() {
            val a = leftEye ?: return null
            val b = rightEye ?: return null
            return hypot(b.x - a.x, b.y - a.y).takeIf { it > 0f }
        }
}

/**
 * The faces of one photo, in the pixels of the [width] × [height] picture they were found in.
 * [found] counts every face seen, also those left out by [FaceSelection] (« 8 visages, j'en ai pris 6 »).
 */
data class FaceScan(val width: Int, val height: Int, val faces: List<DetectedFace>, val found: Int = faces.size) {
    companion object {
        /** No face: nothing found in time, or the photo could not be read. */
        fun none(width: Int = 0, height: Int = 0) = FaceScan(width, height, emptyList())
    }
}

/**
 * Which faces get a number (récit 160): at most [MAX_FACES], the biggest ones; a face narrower than
 * [MIN_WIDTH_RATIO] of the photo is left out (a face far in the back of the photo); the faces kept
 * are numbered from left to right, 1 being the first of the list.
 */
object FaceSelection {
    const val MAX_FACES = 6
    const val MIN_WIDTH_RATIO = 0.06f

    fun select(faces: List<DetectedFace>, photoWidth: Int): List<DetectedFace> {
        val minWidth = photoWidth * MIN_WIDTH_RATIO
        return faces
            .filter { it.width > 0f && it.height > 0f && it.width >= minWidth }
            .sortedByDescending { it.width * it.height }
            .take(MAX_FACES)
            .sortedBy { it.centerX }
    }
}
