package fr.familia.app.feature.feed.publish

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import fr.familia.app.FamiliaApplication
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.BackgroundSends
import fr.familia.app.core.photo.PhotoEncoder
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.photo.forSend
import fr.familia.app.core.photo.withSendFamily
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoUpload
import fr.familia.app.core.video.VideoUploads
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Publishes a publication of the gazette in the background (AUDIT-8): its photos are reduced on the
 * phone and kept in the files of the app, then a work of WorkManager sends them and writes the
 * publication, even if the app is closed or stopped meanwhile. The ViewModel stays testable on the JVM.
 *
 * Since the 12/12 (l'admin: « l'upload est long, en tâche de fond »), the window « Publier » closes as
 * soon as the work has the photos: the gazette shows the publication on its way at its top
 * ([pending]), with « Réessayer » when it could not go.
 */
interface GazetteSender {
    /**
     * Reduces the photos ([photos]: content URI to photo id) and hands everything to the background.
     * [onReduced] hears how many are ready, one by one. Returns the id of the send.
     */
    suspend fun start(post: GazettePost, photos: List<Pair<String, String>>, videos: List<PreparedVideo>, onReduced: (Int) -> Unit = {}): String

    /** The publications on their way, or stopped and still on the phone, newest last. */
    fun pending(): Flow<List<PendingGazetteSend>> = flowOf(emptyList())

    /** « Réessayer »: the same publication goes again, from where it stopped. */
    suspend fun retry(postId: String) = Unit

    /** « Annuler » or « Retirer »: the send stops and what waited on the phone goes. */
    suspend fun abandon(postId: String) = Unit
}

/** A publication of the gazette still on its way ([state] Waiting or Sending), or stopped (Failed). */
data class PendingGazetteSend(
    val postId: String,
    val state: BackgroundSendState,
    /** The small copy of its first photo still on the phone, if any: shown in the strip. */
    val thumbnail: String? = null,
)

/** One work of the gazette as WorkManager tells it: the publication it sends, and where it stands. */
internal data class GazetteWork(val postId: String, val state: BackgroundSendState)

/**
 * What the strip of the gazette shows, one line per publication: the live work if there is one (a
 * « Réessayer » replaces the work that failed), else the failed one while its photos are still on the
 * phone ([kept]). Sent or abandoned: nothing. Pure, tested on the JVM.
 */
internal fun pendingSends(works: List<GazetteWork>, kept: (String) -> Boolean): List<Pair<String, BackgroundSendState>> =
    works.groupBy { it.postId }.mapNotNull { (postId, all) ->
        val live = all.firstOrNull { it.state is BackgroundSendState.Sending } ?: all.firstOrNull { it.state == BackgroundSendState.Waiting }
        when {
            live != null -> postId to live.state
            all.any { it.state == BackgroundSendState.Done } -> null
            kept(postId) -> postId to (all.firstOrNull { it.state is BackgroundSendState.Failed }?.state ?: return@mapNotNull null)
            else -> null
        }
    }

/** What the work needs, as WorkManager keeps it (10 Ko at most: 1 000 characters of text fit). */
internal object GazetteSendData {
    private const val ID = "id"
    private const val AUTHOR = "authorId"
    private const val AUTHOR_NAME = "authorName"
    private const val TEXT = "text"
    private const val PHOTOS = "photoIds"
    private const val MENTIONS = "mentionIds"
    private const val PLACE_LABEL = "placeLabel"
    private const val PLACE_LAT = "placeLat"
    private const val PLACE_LNG = "placeLng"
    private const val DEFI = "defi"
    private const val VIDEOS = "videoIds"
    private const val EVENT = "eventId"
    private const val GAZETTE_ONLY = "gazetteOnly"
    private const val GRIMACE_COPIES = "grimaceCopies"
    private const val GRIMACE_ORIGINS = "grimaceOrigins"
    private const val VIDEO_FILES = "videoFiles"
    private const val VIDEO_THUMBS = "videoThumbs"

    fun of(post: GazettePost, videos: List<PreparedVideo>): Data = Data.Builder()
        .putString(ID, post.id)
        .putString(AUTHOR, post.authorId)
        .putString(AUTHOR_NAME, post.authorName)
        .putString(TEXT, post.text)
        .putStringArray(PHOTOS, post.photoIds.toTypedArray())
        .putStringArray(MENTIONS, post.mentionIds.toTypedArray())
        .putString(DEFI, post.defi)
        .putStringArray(VIDEOS, post.videoIds.toTypedArray())
        .putString(EVENT, post.eventId)
        .putStringArray(GAZETTE_ONLY, post.gazetteOnly.toTypedArray())
        .putStringArray(GRIMACE_COPIES, post.grimaceOf.keys.toTypedArray())
        .putStringArray(GRIMACE_ORIGINS, post.grimaceOf.keys.map { post.grimaceOf.getValue(it) }.toTypedArray())
        .putStringArray(VIDEO_FILES, videos.map { it.video }.toTypedArray())
        .putStringArray(VIDEO_THUMBS, videos.map { it.thumbnail }.toTypedArray())
        .apply {
            post.place?.let { place ->
                putString(PLACE_LABEL, place.label)
                place.lat?.let { putDouble(PLACE_LAT, it) }
                place.lng?.let { putDouble(PLACE_LNG, it) }
            }
        }
        .build()

    fun post(data: Data): GazettePost? {
        val id = data.getString(ID) ?: return null
        val author = data.getString(AUTHOR) ?: return null
        return GazettePost(
            id = id,
            authorId = author,
            authorName = data.getString(AUTHOR_NAME).orEmpty(),
            text = data.getString(TEXT).orEmpty(),
            photoIds = data.getStringArray(PHOTOS)?.toList().orEmpty(),
            mentionIds = data.getStringArray(MENTIONS)?.toList().orEmpty(),
            place = data.getString(PLACE_LABEL)?.let { label ->
                PostPlace(
                    label,
                    data.takeIf { it.hasKeyWithValueOfType(PLACE_LAT, Double::class.javaObjectType) }?.getDouble(PLACE_LAT, 0.0),
                    data.takeIf { it.hasKeyWithValueOfType(PLACE_LNG, Double::class.javaObjectType) }?.getDouble(PLACE_LNG, 0.0),
                )
            },
            defi = data.getString(DEFI),
            videoIds = data.getStringArray(VIDEOS)?.toList().orEmpty(),
            eventId = data.getString(EVENT),
            gazetteOnly = data.getStringArray(GAZETTE_ONLY)?.toList().orEmpty(),
            grimaceOf = data.getStringArray(GRIMACE_COPIES).orEmpty().zip(data.getStringArray(GRIMACE_ORIGINS).orEmpty()).toMap(),
        )
    }

    /** The reduced videos, by the id each one takes in the publication. */
    fun videos(data: Data): List<Pair<String, PreparedVideo>> {
        val ids = data.getStringArray(VIDEOS).orEmpty()
        val files = data.getStringArray(VIDEO_FILES).orEmpty()
        val thumbs = data.getStringArray(VIDEO_THUMBS).orEmpty()
        return ids.indices.filter { it < files.size && it < thumbs.size }.map { i -> ids[i] to PreparedVideo(files[i], thumbs[i], 0) }
    }
}

/** Each reduced photo of a publication waits in files/gazette-sends/{id}/ until it is sent. */
internal fun gazetteSendFolder(context: Context, postId: String): File = File(context.filesDir, "gazette-sends/$postId")

internal fun localPhoto(folder: File, photoId: String) = File(folder, "$photoId.jpg")

internal fun localThumbnail(folder: File, photoId: String) = File(folder, "$photoId-thumb.jpg")

/** The data of the work, kept beside the photos: « Réessayer » starts it again from there. */
internal fun sendDataFile(folder: File) = File(folder, "send.data")

/** Written by the first try of the work: from the next one, a file may already be in Storage. */
internal fun triedMark(folder: File) = File(folder, ".tried")

/** The tag that names the publication of a work: « gazette-post|{id} ». */
internal fun postTag(postId: String) = "gazette-post|$postId"

class WorkManagerGazetteSender(context: Context) : GazetteSender {
    private val app = context.applicationContext
    private val encoder = PhotoEncoder(app)

    override suspend fun start(post: GazettePost, photos: List<Pair<String, String>>, videos: List<PreparedVideo>, onReduced: (Int) -> Unit): String {
        val folder = gazetteSendFolder(app, post.id).apply { mkdirs() }
        photos.forEachIndexed { index, (uri, photoId) ->
            val photo = localPhoto(folder, photoId)
            val thumbnail = localThumbnail(folder, photoId)
            // Reduced before (a try cancelled): kept as it is.
            if (!photo.exists() || !thumbnail.exists()) {
                val (big, small) = encoder.encodeForUpload(Uri.parse(uri))
                thumbnail.writeBytes(small)
                photo.writeBytes(big)
            }
            onReduced(index + 1)
        }
        // The family the publication is written in goes with it, also for « Réessayer ».
        val data = withSendFamily(app, GazetteSendData.of(post, videos))
        withContext(Dispatchers.IO) { sendDataFile(folder).writeBytes(data.toByteArray()) }
        return enqueue(post.id, data)
    }

    private suspend fun enqueue(postId: String, data: Data): String {
        val request = BackgroundSends.request<GazettePublishWorker>(data, TAG, tags = listOf(postTag(postId)))
        // REPLACE: a try cancelled or failed before gives way to this one, which skips what already arrived.
        WorkManager.getInstance(app).enqueueUniqueWork(workName(postId), ExistingWorkPolicy.REPLACE, request).await()
        changes.update { it + 1 }
        return request.id.toString()
    }

    /** Goes up when a send is abandoned: its failed work stays in WorkManager, the strip forgets it. */
    private val changes = MutableStateFlow(0)

    override fun pending(): Flow<List<PendingGazetteSend>> =
        combine(WorkManager.getInstance(app).getWorkInfosByTagFlow(TAG), changes) { infos, _ -> infos }
            .map { infos ->
                val works = infos.mapNotNull { info ->
                    info.tags.firstOrNull { it.startsWith(POST_TAG) }?.let { GazetteWork(it.removePrefix(POST_TAG), BackgroundSends.stateOf(info)) }
                }
                pendingSends(works) { postId -> sendDataFile(gazetteSendFolder(app, postId)).exists() }.map { (postId, state) ->
                    val thumb = gazetteSendFolder(app, postId).listFiles { f -> f.name.endsWith("-thumb.jpg") }?.minByOrNull { it.name }
                    PendingGazetteSend(postId, state, thumb?.absolutePath)
                }
            }
            .flowOn(Dispatchers.IO)

    override suspend fun retry(postId: String) {
        val file = sendDataFile(gazetteSendFolder(app, postId))
        val bytes = withContext(Dispatchers.IO) { file.takeIf { it.exists() }?.readBytes() } ?: return
        enqueue(postId, Data.fromByteArray(bytes))
    }

    override suspend fun abandon(postId: String) {
        WorkManager.getInstance(app).cancelUniqueWork(workName(postId)).await()
        withContext(Dispatchers.IO) {
            val folder = gazetteSendFolder(app, postId)
            // The reduced videos waited for this publication: they go with it.
            sendDataFile(folder).takeIf { it.exists() }?.let { file ->
                runCatching { Data.fromByteArray(file.readBytes()) }.getOrNull()?.let { data ->
                    GazetteSendData.videos(data).forEach { (_, video) ->
                        File(video.video).delete()
                        File(video.thumbnail).delete()
                    }
                }
            }
            folder.deleteRecursively()
        }
        changes.update { it + 1 }
    }

    companion object {
        const val TAG = "gazette-publish"

        fun workName(postId: String) = "gazette:$postId"

        private const val POST_TAG = "gazette-post|"
    }
}

/**
 * Sends the photos kept on the phone (the thumbnail, then the photo; one already in Storage is not
 * sent again, Storage never replaces a file), writes the publication, then hands its videos to
 * their own sending. Each file on the phone is removed once sent: a new try goes on from there.
 */
class GazettePublishWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val post = GazetteSendData.post(inputData) ?: return Result.failure()
        // The family the publication was written in, even if another one is open now.
        val container = (applicationContext as? FamiliaApplication)?.container?.forSend(inputData) ?: return Result.failure()
        val storage = container.photoStorage ?: return Result.failure()
        val posts = container.gazettePostRepository ?: return Result.failure()
        val folder = gazetteSendFolder(applicationContext, post.id)
        val files = post.photoIds.flatMap { id ->
            listOf(localThumbnail(folder, id) to post.thumbnailPath(id), localPhoto(folder, id) to post.photoPath(id))
        }
        val total = files.sumOf { (local, _) -> local.length() }.coerceAtLeast(1).toFloat()
        // The first try sends at once; a later one first asks Storage, which never replaces a file.
        val mark = triedMark(folder)
        val mayBeThere = mark.exists()
        if (folder.exists()) mark.createNewFile()
        val sent = AtomicLong(0)
        val parts = ConcurrentHashMap<String, Long>()
        fun progress() = BackgroundSends.progress((sent.get() + parts.values.sum()) / total)
        return try {
            // A few files at a time rather than one after the other (l'admin, 12/12: « l'upload est long »).
            val lanes = Semaphore(PARALLEL_UPLOADS)
            coroutineScope {
                files.filter { (local, _) -> local.exists() }.map { (local, path) ->
                    async {
                        lanes.withPermit {
                            val bytes = local.readBytes()
                            if (!mayBeThere || !storage.exists(path)) {
                                storage.upload(path, bytes) { part ->
                                    parts[path] = (part * bytes.size).toLong()
                                    setProgressAsync(progress())
                                }
                            }
                            parts.remove(path)
                            sent.addAndGet(bytes.size.toLong())
                            local.delete()
                            setProgressAsync(progress())
                        }
                    }
                }.awaitAll()
            }
            // The write reaches the local cache at once; past the wait it is queued and goes later.
            withTimeoutOrNull(WRITE_TIMEOUT_MS) { posts.publish(post) }
            // The publication is there (or queued): each video goes in the background, from where it stops.
            for ((videoId, video) in GazetteSendData.videos(inputData)) {
                VideoUploads.enqueue(
                    applicationContext,
                    VideoUpload(video.video, video.thumbnail, post.videoPath(videoId), post.thumbnailPath(videoId), "gazettePosts/${post.id}"),
                    container.openFamilyId,
                )
            }
            folder.deleteRecursively()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: PhotoRefusedException) {
            // Kept on the phone: the gazette offers « Réessayer » or « Retirer ».
            Result.failure(BackgroundSends.failure(BackgroundSendFailure.Refused))
        } catch (e: Exception) {
            if (runAttemptCount + 1 >= BackgroundSends.MAX_ATTEMPTS) {
                Result.failure(BackgroundSends.failure(BackgroundSendFailure.Failed))
            } else {
                Result.retry()
            }
        }
    }

    private companion object {
        const val WRITE_TIMEOUT_MS = 10_000L

        /** Files sent at the same time: the thumbnails and photos of a publication of 3 go together. */
        const val PARALLEL_UPLOADS = 4
    }
}
