package fr.familia.app.core.cache

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The files the app leaves in its cache folder and nobody empties (lot « appli plus rapide ») : the
 * photos taken with the camera (cache/photos, full size, one per picture) and the films made on the
 * phone (cache/films, one per album, trip or month). Pure, so it is tested on the JVM.
 */
object CacheSweep {
    /** The two folders of the cache emptied at each start of the app. */
    val FOLDERS = listOf("photos", "films")

    /** A file untouched for a week is removed: a film is made again when asked, a photo is already sent. */
    val MAX_AGE_MILLIS: Long = TimeUnit.DAYS.toMillis(7)

    /**
     * Removes, in each of [folders] and their sub-folders, the files last changed more than [maxAgeMillis]
     * before [nowMillis], then the sub-folders left empty. A file in use (being written, a film just made)
     * was changed a moment ago, so it stays. Returns how many files were removed.
     */
    fun sweep(folders: List<File>, nowMillis: Long, maxAgeMillis: Long = MAX_AGE_MILLIS): Int =
        folders.sumOf { folder -> if (folder.isDirectory) sweepFolder(folder, nowMillis - maxAgeMillis) else 0 }

    private fun sweepFolder(folder: File, oldest: Long): Int {
        var removed = 0
        folder.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                removed += sweepFolder(file, oldest)
                // An empty folder of title cards (titres-…, jours-…) goes too.
                if (file.listFiles()?.isEmpty() == true) file.delete()
            } else if (file.lastModified() < oldest && file.delete()) {
                removed++
            }
        }
        return removed
    }

    /**
     * The name of the file behind [source] when it is a picture taken with the camera for a photo of
     * the app (PhotoField.newCameraUri: content://{package}.photos/photos/taken-{id}.jpg), else null.
     * Only those are removed once sent: a photo of the gallery belongs to the member.
     */
    fun takenPhotoName(source: String, packageName: String): String? {
        val prefix = "content://$packageName.photos/photos/"
        if (!source.startsWith(prefix)) return null
        val name = source.removePrefix(prefix)
        return name.takeIf { TAKEN.matches(it) }
    }

    /** Removes the camera picture behind [source] from [photosFolder] (cache/photos), once it is sent. */
    fun forgetTakenPhoto(source: String, packageName: String, photosFolder: File): Boolean {
        val name = takenPhotoName(source, packageName) ?: return false
        return File(photosFolder, name).delete()
    }

    private val TAKEN = Regex("taken-[A-Za-z0-9_-]+\\.jpg")
}
