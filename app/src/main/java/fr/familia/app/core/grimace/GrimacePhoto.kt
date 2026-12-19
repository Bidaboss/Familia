package fr.familia.app.core.grimace

import android.content.Context
import android.graphics.Canvas
import android.net.Uri
import fr.familia.app.core.photo.PhotoEncoder

/**
 * The copy of a photo with its grimaces, encoded like every photo sent today (longest side 1 600 px,
 * same JPEG compression, its thumbnail). The photo on the phone never changes: the grimaces are
 * drawn into a new picture made from it.
 */
class GrimacePhoto(private val context: Context) {

    /** (photo, thumbnail) of [uri] wearing [outfit] on the faces of [scan]. */
    suspend fun encodeForUpload(uri: Uri, scan: FaceScan, outfit: GrimaceOutfit): Pair<ByteArray, ByteArray> {
        val renderer = GrimaceRenderer(context)
        return PhotoEncoder(context).encodeForUpload(uri) { picture ->
            if (scan.width > 0) renderer.draw(Canvas(picture), scan, outfit, picture.width.toFloat() / scan.width)
        }
    }
}
