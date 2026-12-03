package fr.familia.app.core.photo

import android.net.Uri
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Encodes a photo chosen on the phone and sends it with its thumbnail to the two Storage paths
 * given by the module. [source] is the content URI as text, so ViewModels stay testable on the JVM.
 */
fun interface PhotoUploader {
    suspend fun upload(source: String, photoPath: String, thumbnailPath: String)

    /** The same, telling how much is sent, from 0 to 1, for a progress bar. */
    suspend fun upload(source: String, photoPath: String, thumbnailPath: String, onProgress: (Float) -> Unit) {
        upload(source, photoPath, thumbnailPath)
        onProgress(1f)
    }

    /** When the photo at [source] was taken, from its EXIF, or null (récit 36, « Il y a N ans »). */
    suspend fun takenAt(source: String): Instant? = null
}

class StoragePhotoUploader(
    private val encoder: PhotoEncoder,
    private val storage: PhotoStorage,
    /** Told once the photo at this source is sent: the picture taken with the camera is removed from the cache. */
    private val sent: (source: String) -> Unit = {},
) : PhotoUploader {
    override suspend fun upload(source: String, photoPath: String, thumbnailPath: String) = upload(source, photoPath, thumbnailPath) { }

    override suspend fun upload(source: String, photoPath: String, thumbnailPath: String, onProgress: (Float) -> Unit) {
        val (photo, thumbnail) = encoder.encodeForUpload(Uri.parse(source))
        // The photo and its thumbnail count by their size, so the bar moves evenly.
        val total = (photo.size + thumbnail.size).coerceAtLeast(1).toFloat()
        // The two files go together: the thumbnail is small, the photo is not made to wait for it.
        var photoDone = 0f
        var thumbnailDone = 0f
        coroutineScope {
            launch { storage.upload(photoPath, photo) { done -> photoDone = done; onProgress((photoDone * photo.size + thumbnailDone * thumbnail.size) / total) } }
            launch { storage.upload(thumbnailPath, thumbnail) { done -> thumbnailDone = done; onProgress((photoDone * photo.size + thumbnailDone * thumbnail.size) / total) } }
        }
        sent(source)
    }

    override suspend fun takenAt(source: String): Instant? = encoder.takenAt(Uri.parse(source))
}
