package fr.familia.app.core.photo

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import fr.familia.app.FamiliaApplication
import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.album.PhotoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Récit 148: the photos the OTHER members publish (gazette, albums of events, trips) are copied by
 * themselves into a « Familia » folder of the gallery, like WhatsApp; Google Photos keeps them if
 * the member backs that folder up. Photos only, never videos nor « Qui est-ce ? » (a game whose
 * answer is hidden); only those arrived since it was switched on (no catching up); on Wi-Fi only;
 * one copy per photo, even when it moves to another album. A copy already in the gallery stays
 * when the publication or the member goes. On by default, « Photos dans ma galerie » turns it off.
 *
 * Only reads what the phone already reads: the albums of the member (albums/), and the photos of
 * an album the server read again since the last look (albumPhotos/). No index, rule or function.
 */
const val GALLERY_PHOTOS_FOLDER = "Pictures/Familia"

/** Without any permission from Android 10 on; before, the setting is not offered. */
fun canCopyToGallery(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

/** What is kept on the phone for the copies: the setting, since when, and the photos already copied. */
class GalleryCopySettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val copiedFile = File(context.applicationContext.filesDir, COPIED_FILE)

    /** On by default (l'admin, 06/12). */
    var enabled: Boolean
        get() = prefs.getBoolean(ENABLED, true)
        set(value) {
            // Switched on again: from now on, never the photos of while it was off.
            if (value && !enabled) restart(prefs.getString(MEMBER, null))
            prefs.edit().putBoolean(ENABLED, value).apply()
        }

    /** The sentence of the first opening was shown. */
    var explained: Boolean
        get() = prefs.getBoolean(EXPLAINED, false)
        set(value) = prefs.edit().putBoolean(EXPLAINED, value).apply()

    /** Where the copies start for [memberId]: set at the first look, and again for another member of a shared phone. */
    fun state(memberId: String, now: Instant): GalleryCopyState {
        if (prefs.getString(MEMBER, null) != memberId || !prefs.contains(SINCE)) restart(memberId, now)
        return GalleryCopyState(
            since = Instant.ofEpochMilli(prefs.getLong(SINCE, now.toEpochMilli())),
            lastCheck = Instant.ofEpochMilli(prefs.getLong(LAST_CHECK, now.toEpochMilli())),
            lastRun = prefs.getLong(LAST_RUN, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli),
        )
    }

    fun ran(at: Instant, lastCheck: Instant) {
        prefs.edit().putLong(LAST_RUN, at.toEpochMilli()).putLong(LAST_CHECK, lastCheck.toEpochMilli()).apply()
    }

    fun copied(): Set<String> = runCatching { copiedFile.readLines().filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())

    /** Keeps the newest keys only: a photo that old does not come back in a new look. */
    fun addCopied(keys: List<String>) {
        if (keys.isEmpty()) return
        val all = runCatching { copiedFile.readLines() }.getOrDefault(emptyList()).filter { it.isNotBlank() } + keys
        copiedFile.writeText(all.takeLast(COPIED_MAX).joinToString("\n"))
    }

    private fun restart(memberId: String?, now: Instant = Instant.now()) {
        // Another member on a shared phone: their photos are not those of the member before.
        if (memberId != prefs.getString(MEMBER, null)) copiedFile.delete()
        prefs.edit()
            .putString(MEMBER, memberId)
            .putLong(SINCE, now.toEpochMilli())
            .putLong(LAST_CHECK, now.toEpochMilli())
            .remove(LAST_RUN)
            .apply()
    }

    private companion object {
        const val PREFS = "gallery_copy"
        const val ENABLED = "enabled"
        const val EXPLAINED = "explained"
        const val MEMBER = "member"
        const val SINCE = "since"
        const val LAST_CHECK = "lastCheck"
        const val LAST_RUN = "lastRun"
        const val COPIED_FILE = "gallery-copied.txt"
        const val COPIED_MAX = 20_000
    }
}

data class GalleryCopyState(val since: Instant, val lastCheck: Instant, val lastRun: Instant?)

/** The albums the server read again after [lastCheck]: only their photos are read. */
fun albumsToRead(albums: List<IndexedAlbum>, lastCheck: Instant): List<IndexedAlbum> =
    albums.filter { album -> album.photoCount > 0 && album.updatedAt?.isAfter(lastCheck) == true }

/**
 * The photos of an album to copy: photos (no video), of someone else than [me], not a « Qui
 * est-ce ? », arrived after [since], never copied before, each once.
 */
fun photosToCopy(photos: List<IndexedPhoto>, me: String, since: Instant, copied: Set<String>): List<IndexedPhoto> =
    photos.filter { photo ->
        !photo.isVideo &&
            photo.authorId != me &&
            photo.source != PhotoSource.WhoIsIt &&
            photo.createdAt?.isAfter(since) == true &&
            photo.key !in copied
    }.distinctBy { it.key }

/**
 * Where the next look starts: after the newest album fully read, but never past an album that
 * failed (read again next time; the photos already copied are not copied twice).
 */
fun nextLastCheck(previous: Instant, done: List<Instant>, failed: List<Instant>): Instant {
    val newest = (done + previous).max()
    val firstFailed = failed.minOrNull() ?: return newest
    return minOf(newest, firstFailed.minusMillis(1)).coerceAtLeast(previous)
}

/** The name of the copy in the gallery: « familia-<key>.jpg », letters, digits and dashes only. */
fun galleryPhotoName(key: String): String = "familia-" + key.replace(Regex("[^A-Za-z0-9_-]+"), "-").take(80) + ".jpg"

/** Writes [jpeg] in Images › Familia, dated [takenAt] so it sorts where it was taken; false when it could not. */
suspend fun savePhotoToGallery(context: Context, displayName: String, jpeg: ByteArray, takenAt: Instant?): Boolean {
    if (!canCopyToGallery()) return false
    return withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, GALLERY_PHOTOS_FOLDER)
                takenAt?.let { put(MediaStore.Images.Media.DATE_TAKEN, it.toEpochMilli()) }
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            try {
                (resolver.openOutputStream(uri) ?: error("no output")).use { it.write(jpeg) }
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                true
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }
}

/** One look: reads the albums changed, copies their new photos. */
class GalleryCopier(
    private val albums: AlbumIndexRepository,
    private val storage: PhotoStorage,
    private val save: suspend (IndexedPhoto, ByteArray) -> Boolean,
) {
    /** The keys copied, and where the next look starts. */
    suspend fun run(me: String, state: GalleryCopyState, copied: Set<String>): Pair<List<String>, Instant> {
        val all = withTimeoutOrNull(READ_TIMEOUT_MS) { albums.observeAlbums(me).first() } ?: return emptyList<String>() to state.lastCheck
        val done = mutableListOf<Instant>()
        val failed = mutableListOf<Instant>()
        val newlyCopied = mutableListOf<String>()
        for (album in albumsToRead(all, state.lastCheck)) {
            val updated = album.updatedAt ?: continue
            val ok = try {
                val photos = readAll(album, me)
                var allSaved = true
                for (photo in photosToCopy(photos, me, state.since, copied + newlyCopied)) {
                    val bytes = storage.bytes(photo.path)
                    if (bytes != null && save(photo, bytes)) newlyCopied += photo.key else allSaved = false
                }
                allSaved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (ok) done += updated else failed += updated
        }
        return newlyCopied to nextLastCheck(state.lastCheck, done, failed)
    }

    private suspend fun readAll(album: IndexedAlbum, me: String): List<IndexedPhoto> {
        val photos = mutableListOf<IndexedPhoto>()
        var after: Any? = null
        do {
            val page = albums.photoPage(album, me, after, PAGE)
            photos += page.photos
            after = page.next
        } while (after != null && photos.size < READ_MAX)
        return photos
    }

    private companion object {
        const val PAGE = 100
        const val READ_MAX = 2_000
        const val READ_TIMEOUT_MS = 30_000L
    }
}

/** The look in the background, on Wi-Fi: every 6 hours, and at the opening of the app (at most once an hour). */
class GalleryCopyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val me = inputData.getString(MEMBER_ID) ?: return Result.success()
        val settings = GalleryCopySettings(applicationContext)
        if (!canCopyToGallery() || !settings.enabled) return Result.success()
        val container = (applicationContext as? FamiliaApplication)?.container ?: return Result.success()
        val albums = container.albumIndexRepository ?: return Result.success()
        val storage = container.photoStorage ?: return Result.success()
        val now = Instant.now()
        val state = settings.state(me, now)
        if (inputData.getBoolean(AT_OPENING, false) && state.lastRun?.let { Duration.between(it, now) < MIN_GAP } == true) {
            return Result.success()
        }
        val copier = GalleryCopier(albums, storage) { photo, bytes ->
            savePhotoToGallery(applicationContext, galleryPhotoName(photo.key), bytes, photo.shotAt)
        }
        return try {
            val (copied, lastCheck) = copier.run(me, state, settings.copied())
            settings.addCopied(copied)
            settings.ran(now, lastCheck)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Signed out, no network: the next look tries again.
            Result.success()
        }
    }

    companion object {
        const val MEMBER_ID = "memberId"
        const val AT_OPENING = "atOpening"
        private val MIN_GAP: Duration = Duration.ofHours(1)
    }
}

/** Starts and stops the looks of [GalleryCopyWorker]. */
object GalleryCopies {
    private const val PERIODIC = "galleryCopy"
    private const val OPENING = "galleryCopyOpening"

    private val wifi = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.UNMETERED)
        .setRequiresBatteryNotLow(true)
        .build()

    /** A member is signed in: the looks go on for them, or stop when the setting is off. */
    fun schedule(context: Context, memberId: String) {
        if (!canCopyToGallery()) return
        val work = WorkManager.getInstance(context)
        if (!GalleryCopySettings(context).enabled) {
            stop(context)
            return
        }
        val input = workDataOf(GalleryCopyWorker.MEMBER_ID to memberId)
        work.enqueueUniquePeriodicWork(
            PERIODIC,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<GalleryCopyWorker>(6, TimeUnit.HOURS).setConstraints(wifi).setInputData(input).build(),
        )
        work.enqueueUniqueWork(
            OPENING,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<GalleryCopyWorker>()
                .setConstraints(wifi)
                .setInputData(workDataOf(GalleryCopyWorker.MEMBER_ID to memberId, GalleryCopyWorker.AT_OPENING to true))
                .build(),
        )
    }

    /** Signed out, or the setting turned off. */
    fun stop(context: Context) {
        val work = WorkManager.getInstance(context)
        work.cancelUniqueWork(PERIODIC)
        work.cancelUniqueWork(OPENING)
    }
}
