package fr.familia.app.core.grimace

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import fr.familia.app.core.photo.PhotoEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Finds the faces of a photo on the phone itself (récit 160), with the face model of ML Kit built
 * into the app: no network, no Google Play services, nothing sent. Only when the member opens
 * « Grimaces » in « Publier », never by itself.
 */
class FaceFinder(private val context: Context) {

    /**
     * The faces of [uri], numbered as [FaceSelection] says, in the pixels of the upright picture of
     * longest side [SCAN_MAX_SIDE]. No face (and no message) when nothing answers within
     * [TIMEOUT_MS], or when the photo cannot be read.
     */
    suspend fun scan(uri: Uri): FaceScan {
        val picture = try {
            PhotoEncoder(context).decodeUpright(uri, SCAN_MAX_SIDE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return FaceScan.none()
        } catch (e: OutOfMemoryError) {
            return FaceScan.none()
        }
        return try {
            scan(picture)
        } finally {
            picture.recycle()
        }
    }

    /** The faces of an upright [picture], already at most [SCAN_MAX_SIDE] px. */
    suspend fun scan(picture: Bitmap): FaceScan = withContext(Dispatchers.Default) {
        val detector = FaceDetection.getClient(OPTIONS)
        try {
            val found = withTimeoutOrNull(TIMEOUT_MS) {
                detector.process(InputImage.fromBitmap(picture, 0)).await()
            }
            val faces = found.orEmpty().map { it.toDetectedFace() }
            FaceScan(picture.width, picture.height, FaceSelection.select(faces, picture.width), found = faces.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The model failed (a phone without the processor it needs, a damaged picture): no face.
            FaceScan.none(picture.width, picture.height)
        } finally {
            detector.close()
        }
    }

    companion object {
        /** The photo is made this small before the faces are looked for. */
        const val SCAN_MAX_SIDE = 1280

        /** After this, « aucun visage ». */
        const val TIMEOUT_MS = 3_000L

        /**
         * Accurate, with the eyes, nose and mouth and the lean of the head. No classification (smiles,
         * eyes open), no contours, no tracking.
         */
        private val OPTIONS: FaceDetectorOptions = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setMinFaceSize(FaceSelection.MIN_WIDTH_RATIO)
            .build()
    }
}

/**
 * ML Kit says which eye is the left one of the person; [DetectedFace] wants the eye on the left of
 * the picture, which stays right for a mirrored selfie too. The lean of ML Kit (Euler Z) is
 * counter-clockwise: it is turned into a clockwise angle for the canvas.
 */
private fun Face.toDetectedFace(): DetectedFace {
    val box = boundingBox
    val eyes = listOfNotNull(
        getLandmark(FaceLandmark.LEFT_EYE)?.position,
        getLandmark(FaceLandmark.RIGHT_EYE)?.position,
    ).map { FacePoint(it.x, it.y) }.sortedBy { it.x }
    val nose = getLandmark(FaceLandmark.NOSE_BASE)?.position?.let { FacePoint(it.x, it.y) }
    return DetectedFace(
        left = box.left.toFloat(),
        top = box.top.toFloat(),
        right = box.right.toFloat(),
        bottom = box.bottom.toFloat(),
        leftEye = eyes.takeIf { it.size == 2 }?.get(0),
        rightEye = eyes.takeIf { it.size == 2 }?.get(1),
        nose = nose,
        rollDegrees = -headEulerAngleZ,
    )
}
