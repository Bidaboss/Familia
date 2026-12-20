package fr.familia.app.core.grimace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import fr.familia.app.core.photo.PhotoEncoder
import fr.familia.app.core.photo.PhotoSizing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * What « Publier » needs for the grimaces (récit 160): find the faces of a photo, make its copy with
 * grimaces, throw a copy away. An interface, so the tests of « Publier » need no ML Kit.
 */
interface GrimaceStudio {
    /** The faces of [photo]; no face when nothing was found in time. */
    suspend fun scan(photo: String): FaceScan

    /**
     * A new picture of [photo] wearing [outfit], kept in the app until it is sent: its URI, or null
     * when it could not be made (the original stays, nothing else changes).
     */
    suspend fun makeCopy(photo: String, scan: FaceScan, outfit: GrimaceOutfit): String?

    /** Throws away a copy no longer in the publication. */
    fun forget(copy: String)

    /** Whether the member already opened the editor once on this phone (the blue edge of the line goes then). */
    val openedOnce: Boolean

    fun markOpened()
}

/**
 * The phone's studio: faces by [FaceFinder], copies drawn by [GrimaceRenderer] at the size of the
 * photos sent (1 600 px), saved in the app's own files (never in the gallery). They stay until they are
 * sent: a copy older than [KEEP_DAYS] days is thrown away at the next opening.
 */
class AndroidGrimaceStudio(private val context: Context) : GrimaceStudio {

    private val folder: File get() = File(context.filesDir, FOLDER).apply { mkdirs() }
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override suspend fun scan(photo: String): FaceScan {
        withContext(Dispatchers.IO) { cleanOld() }
        return FaceFinder(context).scan(Uri.parse(photo))
    }

    override suspend fun makeCopy(photo: String, scan: FaceScan, outfit: GrimaceOutfit): String? = withContext(Dispatchers.IO) {
        try {
            val picture = PhotoEncoder(context).decodeUpright(Uri.parse(photo), PhotoSizing.PHOTO_MAX_SIDE)
            val canvasPicture = if (picture.isMutable) picture else picture.copy(Bitmap.Config.ARGB_8888, true).also { picture.recycle() }
            try {
                if (scan.width > 0) {
                    GrimaceRenderer(context).draw(Canvas(canvasPicture), scan, outfit, canvasPicture.width.toFloat() / scan.width)
                }
                val file = File(folder, "${UUID.randomUUID()}.jpg")
                file.outputStream().use { canvasPicture.compress(Bitmap.CompressFormat.JPEG, COPY_QUALITY, it) }
                Uri.fromFile(file).toString()
            } finally {
                canvasPicture.recycle()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    override fun forget(copy: String) {
        val path = Uri.parse(copy).path ?: return
        val file = File(path)
        // Only our own copies, never a photo of the phone.
        if (file.parentFile?.canonicalPath == folder.canonicalPath) file.delete()
    }

    override val openedOnce: Boolean get() = prefs.getBoolean(KEY_OPENED, false)

    override fun markOpened() {
        prefs.edit().putBoolean(KEY_OPENED, true).apply()
    }

    private fun cleanOld() {
        val limit = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(KEEP_DAYS)
        folder.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.delete() }
    }

    companion object {
        /**
         * Keeps the photo of an album [jpeg] in the app's own files, for « Ajouter des grimaces » (l'admin,
         * 20/12): its address, or null when it cannot be written. Forgotten like a copy.
         */
        suspend fun keepAlbumPhoto(context: Context, jpeg: ByteArray): String? = withContext(Dispatchers.IO) {
            try {
                val folder = File(context.filesDir, FOLDER).apply { mkdirs() }
                val file = File(folder, "album-${UUID.randomUUID()}.jpg")
                file.writeBytes(jpeg)
                Uri.fromFile(file).toString()
            } catch (e: java.io.IOException) {
                null
            }
        }

        private const val FOLDER = "grimaces"
        private const val PREFS = "grimaces"
        private const val KEY_OPENED = "openedOnce"
        private const val KEEP_DAYS = 3L

        /** Encoded again at sending (300 Ko): a high quality here, so the photo loses nothing twice. */
        const val COPY_QUALITY = 95
    }
}
