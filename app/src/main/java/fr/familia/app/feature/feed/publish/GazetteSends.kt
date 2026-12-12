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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

/**
 * Publishes a publication of the gazette in the background (AUDIT-8): its photos are reduced on the
 * phone and kept in the files of the app, then a work of WorkManager sends them and writes the
 * publication, even if the app is closed or stopped meanwhile. The ViewModel stays testable on the JVM.
 */
interface GazetteSender {
    /**
     * Reduces the photos ([photos]: content URI to photo id) and hands everything to the background.
     * Returns the id of the send, for [state] and [cancel].
     */
    suspend fun start(post: GazettePost, photos: List<Pair<String, String>>, videos: List<PreparedVideo>): String

    /** Where the send [sendId] stands; null while it is not known yet. */
    fun state(sendId: String): Flow<BackgroundSendState?>

    /** « Annuler l'envoi »: what arrived stays in Storage, the next try skips it. */
    fun cancel(sendId: String)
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

class WorkManagerGazetteSender(context: Context) : GazetteSender {
    private val app = context.applicationContext
    private val encoder = PhotoEncoder(app)

    override suspend fun start(post: GazettePost, photos: List<Pair<String, String>>, videos: List<PreparedVideo>): String {
        val folder = gazetteSendFolder(app, post.id).apply { mkdirs() }
        for ((uri, photoId) in photos) {
            val photo = localPhoto(folder, photoId)
            val thumbnail = localThumbnail(folder, photoId)
            // Reduced before (a try cancelled): kept as it is.
            if (photo.exists() && thumbnail.exists()) continue
            val (big, small) = encoder.encodeForUpload(Uri.parse(uri))
            thumbnail.writeBytes(small)
            photo.writeBytes(big)
        }
        val request = BackgroundSends.request<GazettePublishWorker>(withSendFamily(app, GazetteSendData.of(post, videos)), TAG)
        // REPLACE: a try cancelled before gives way to this one, which skips what already arrived.
        WorkManager.getInstance(app).enqueueUniqueWork(workName(post.id), ExistingWorkPolicy.REPLACE, request).await()
        return request.id.toString()
    }

    override fun state(sendId: String): Flow<BackgroundSendState?> =
        WorkManager.getInstance(app).getWorkInfoByIdFlow(UUID.fromString(sendId)).map { info -> info?.let(BackgroundSends::stateOf) }

    override fun cancel(sendId: String) {
        WorkManager.getInstance(app).cancelWorkById(UUID.fromString(sendId))
    }

    companion object {
        const val TAG = "gazette-publish"

        fun workName(postId: String) = "gazette:$postId"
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
        var sent = 0L
        return try {
            for ((local, path) in files) {
                // Sent at an earlier try: its file on the phone is gone.
                if (!local.exists()) continue
                val bytes = local.readBytes()
                if (!storage.exists(path)) {
                    storage.upload(path, bytes) { part -> setProgressAsync(BackgroundSends.progress((sent + part * bytes.size) / total)) }
                }
                sent += bytes.size
                local.delete()
                setProgress(BackgroundSends.progress(sent / total))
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
            folder.deleteRecursively()
            Result.failure(BackgroundSends.failure(BackgroundSendFailure.Refused))
        } catch (e: Exception) {
            if (runAttemptCount + 1 >= BackgroundSends.MAX_ATTEMPTS) {
                folder.deleteRecursively()
                Result.failure(BackgroundSends.failure(BackgroundSendFailure.Failed))
            } else {
                Result.retry()
            }
        }
    }

    private companion object {
        const val WRITE_TIMEOUT_MS = 10_000L
    }
}
