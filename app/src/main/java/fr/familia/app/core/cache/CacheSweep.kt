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

    /**
     * A file untouched for a week is removed: a film is made again when asked, a photo taken was sent
     * long ago (kept until then: a « Réessayer » after a failed save sends it again, note B de #907).
     */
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
}
