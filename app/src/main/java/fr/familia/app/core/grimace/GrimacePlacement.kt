package fr.familia.app.core.grimace

import kotlin.math.cos
import kotlin.math.sin

/**
 * Where one grimace is drawn: the centre of its square drawing, the side of the square, and its
 * rotation clockwise in degrees, all in the pixels of the scanned picture.
 */
data class Placement(val centerX: Float, val centerY: Float, val size: Float, val rotationDegrees: Float)

/**
 * Places a grimace on a face (brief of récit 160). The size follows the distance between the eyes
 * and the rotation follows the head. The proportions are those of the frozen mock-up, with
 * r = half the height of the face: nose 0.62 r on the nose, moustache 1.15 r under the nose,
 * glasses 1.75 r on the eyes, cat ears 2 r above the forehead, bunny ears 1.5 r, party hat 1.05 r
 * leaning by -14°.
 */
object GrimacePlacement {

    /** On the drawn faces of the mock-up the eyes are 0.66 r apart, and 0.1 r above the centre. */
    private const val EYES_APART = 0.66f
    private const val EYES_ABOVE_CENTER = 0.1f

    /** The extra lean of the party hat. */
    const val HAT_LEAN = -14f

    /** Half the height of [face]: from its eyes when both were found, else from its box. */
    fun halfHeight(face: DetectedFace): Float =
        face.eyeDistance?.let { it / EYES_APART } ?: (face.height / 2f)

    fun place(grimace: Grimace, face: DetectedFace): Placement {
        val r = halfHeight(face)
        val angle = face.rollDegrees
        val eyes = eyesMiddle(face)
        // The centre of the face: under the eyes when they were found, else the middle of the box.
        val center = eyes?.let { offset(it, angle, 0f, EYES_ABOVE_CENTER * r) }
            ?: FacePoint(face.centerX, face.centerY)
        return when (grimace) {
            Grimace.RED_NOSE, Grimace.PIG_NOSE -> {
                val at = face.nose ?: offset(center, angle, 0f, 0.12f * r)
                Placement(at.x, at.y, 0.62f * r, angle)
            }
            Grimace.MOUSTACHE -> {
                val at = face.nose?.let { offset(it, angle, 0f, 0.28f * r) } ?: offset(center, angle, 0f, 0.40f * r)
                Placement(at.x, at.y, 1.15f * r, angle)
            }
            Grimace.GIANT_GLASSES, Grimace.STAR_GLASSES -> {
                val at = eyes ?: offset(center, angle, 0f, -0.12f * r)
                Placement(at.x, at.y, 1.75f * r, angle)
            }
            Grimace.CAT_EARS -> {
                val size = 2f * r
                val at = offset(center, angle, 0f, -0.45f * r - 0.45f * size)
                Placement(at.x, at.y, size, angle)
            }
            Grimace.BUNNY_EARS -> {
                val size = 1.5f * r
                val at = offset(center, angle, 0f, -0.55f * r - 0.42f * size)
                Placement(at.x, at.y, size, angle)
            }
            Grimace.PARTY_HAT -> {
                // The mock-up turns the whole hat by -14° around the centre of the face.
                val size = 1.05f * r
                val leaning = angle + HAT_LEAN
                val at = offset(center, leaning, 0.15f * r, -0.78f * r - 0.44f * size)
                Placement(at.x, at.y, size, leaning)
            }
        }
    }

    private fun eyesMiddle(face: DetectedFace): FacePoint? {
        val a = face.leftEye ?: return null
        val b = face.rightEye ?: return null
        return FacePoint((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }

    /** [from] moved by ([dx], [dy]) in the frame of a face turned by [degrees] clockwise. */
    private fun offset(from: FacePoint, degrees: Float, dx: Float, dy: Float): FacePoint {
        val a = Math.toRadians(degrees.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        return FacePoint(from.x + dx * c - dy * s, from.y + dx * s + dy * c)
    }
}
