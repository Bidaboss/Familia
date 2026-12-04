package fr.familia.app.core.photo

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader

/**
 * Puts a photo just sent in the image cache, under its link, with the bytes already compressed on
 * the phone (lot « appli plus rapide »): the album, the gazette or the recipe shows it at once,
 * instead of downloading again from Storage the photo and the thumbnail that were just sent.
 */
fun interface SentPhotoCache {
    fun put(url: String, bytes: ByteArray)
}

/**
 * The disk cache of Coil (FamiliaApplication). The key of a photo is its link, as AsyncImage asks it
 * ([StorageImage]). The entry has no headers: Coil then always reads it from the disk, without the
 * server (« added manually », HttpUriFetcher of Coil 2).
 */
class CoilSentPhotoCache(private val context: Context) : SentPhotoCache {
    @OptIn(ExperimentalCoilApi::class)
    override fun put(url: String, bytes: ByteArray) {
        val cache = context.imageLoader.diskCache ?: return
        val editor = cache.openEditor(url) ?: return
        try {
            cache.fileSystem.write(editor.data) { write(bytes) }
            editor.commit()
        } catch (e: Exception) {
            editor.abort()
        }
    }
}
