package fr.familia.app.core.video

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.family.OpenFamily
import fr.familia.app.core.usage.metered
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * One video to send (récit 120): the reduced MP4 and its thumbnail, on the phone, and where they go
 * in Storage. [documentPath] is the Firestore document that shows the video, written before: when
 * it is removed meanwhile, nothing is sent, or what was sent is taken back.
 */
data class VideoUpload(
    val localVideo: String,
    val localThumbnail: String,
    val videoPath: String,
    val thumbnailPath: String,
    val documentPath: String?,
) {
    fun toData(): Data = workDataOf(
        KEY_LOCAL_VIDEO to localVideo,
        KEY_LOCAL_THUMBNAIL to localThumbnail,
        KEY_VIDEO_PATH to videoPath,
        KEY_THUMBNAIL_PATH to thumbnailPath,
        KEY_DOCUMENT_PATH to documentPath,
    )

    companion object {
        private const val KEY_LOCAL_VIDEO = "localVideo"
        private const val KEY_LOCAL_THUMBNAIL = "localThumbnail"
        private const val KEY_VIDEO_PATH = "videoPath"
        private const val KEY_THUMBNAIL_PATH = "thumbnailPath"
        private const val KEY_DOCUMENT_PATH = "documentPath"

        fun from(data: Data): VideoUpload? {
            return VideoUpload(
                localVideo = data.getString(KEY_LOCAL_VIDEO) ?: return null,
                localThumbnail = data.getString(KEY_LOCAL_THUMBNAIL) ?: return null,
                videoPath = data.getString(KEY_VIDEO_PATH) ?: return null,
                thumbnailPath = data.getString(KEY_THUMBNAIL_PATH) ?: return null,
                documentPath = data.getString(KEY_DOCUMENT_PATH),
            )
        }
    }
}

/** Where a video stands, for the screen that shows it while it goes. */
sealed interface VideoUploadState {
    data class Sending(val progress: Float) : VideoUploadState
    data object Waiting : VideoUploadState
    data object Sent : VideoUploadState
    data object Failed : VideoUploadState
}

/**
 * « Envoyer les vidéos seulement en Wi-Fi » (récit 120 b): off by default, so a video goes on Wi-Fi
 * and on mobile data; on, it waits for a Wi-Fi (a network that does not count the data).
 */
class VideoSettings(private val prefs: SharedPreferences) {
    var wifiOnly: Boolean
        get() = prefs.getBoolean(KEY_WIFI_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_WIFI_ONLY, value).apply()

    companion object {
        private const val KEY_WIFI_ONLY = "videosWifiOnly"

        fun of(context: Context) = VideoSettings(context.getSharedPreferences("videos", Context.MODE_PRIVATE))
    }
}

/** The network a video waits for, as the member chose it. */
fun videoNetwork(wifiOnly: Boolean): NetworkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

/**
 * Sends the videos in the background with WorkManager: the app can be closed, the phone can lose
 * the network, the sending goes on when it comes back, from where it stopped.
 */
/** The folder of [familyId] (« families/f2/ », « » for the family of today), null when not given. */
fun familyFolder(familyId: String?): String? = when (familyId) {
    null -> null
    FamilyRoot.ROOT_FAMILY -> ""
    else -> "${FamilyRoot.FAMILIES}/$familyId/"
}

object VideoUploads {
    private const val TAG = "video-upload"

    private fun workName(videoPath: String) = "video:$videoPath"

    /**
     * Plusieurs familles (récit 145): the paths given are those of the open family; the work keeps
     * them with its folder, so a video still sending after a change of family stays in its own.
     */
    private fun inFamily(context: Context, path: String, familyId: String? = null): String {
        val folder = familyFolder(familyId) ?: OpenFamily.of(context).folder
        return if (folder.isEmpty() || path.startsWith("${FamilyRoot.FAMILIES}/")) path else folder + path
    }

    /** [familyId]: the family the paths belong to (a container fixed on one); null, the open family. */
    fun enqueue(context: Context, given: VideoUpload, familyId: String? = null) {
        val upload = given.copy(
            videoPath = inFamily(context, given.videoPath, familyId),
            thumbnailPath = inFamily(context, given.thumbnailPath, familyId),
            documentPath = given.documentPath?.let { inFamily(context, it, familyId) },
        )
        // No room left for it: the video goes all the same.
        runCatching { KeptVideos.of(context).keep(upload) }
        start(context, upload, videoNetwork(VideoSettings.of(context).wifiOnly), ExistingWorkPolicy.KEEP)
    }

    /**
     * « Envoyer maintenant » (01/01): the video kept on this phone goes at once, on mobile data too,
     * whether its work waits or was given up. What already arrived is not sent again.
     */
    fun sendNow(context: Context, videoPath: String) {
        val upload = KeptVideos.of(context).find(inFamily(context, videoPath)) ?: return
        start(context, upload, NetworkType.CONNECTED, ExistingWorkPolicy.REPLACE)
    }

    /** Whether this phone still has the video of [videoPath], not arrived yet. */
    fun isKept(context: Context, videoPath: String): Boolean = KeptVideos.of(context).find(inFamily(context, videoPath)) != null

    private fun start(context: Context, upload: VideoUpload, network: NetworkType, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<VideoUploadWorker>()
            .setInputData(upload.toData())
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(upload.videoPath), policy, request)
    }

    /** Where the video of [videoPath] stands on this phone; null when this phone is not sending it. */
    fun state(context: Context, videoPath: String): Flow<VideoUploadState?> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(workName(inFamily(context, videoPath))).map { infos ->
            infos.firstOrNull()?.let(::stateOf)
        }

    private fun stateOf(info: WorkInfo): VideoUploadState = when (info.state) {
        WorkInfo.State.RUNNING -> VideoUploadState.Sending(info.progress.getFloat(VideoUploadWorker.PROGRESS, 0f))
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> VideoUploadState.Waiting
        WorkInfo.State.SUCCEEDED -> VideoUploadState.Sent
        WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> VideoUploadState.Failed
    }
}

/**
 * Sends the thumbnail, then the video through a resumable session of Firebase Storage: the address
 * of the session is kept on the phone, so a new try goes on from the last part received. A file
 * already in Storage (sent before the app was closed) is not sent again, since Storage never
 * replaces a file. The files on the phone are deleted once sent, or when the document that shows the
 * video is removed; given up, they stay there ([KeptVideos]) and « Plantages » says why.
 */
class VideoUploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val kept = KeptVideos.of(context)
    private val sessions = context.getSharedPreferences("video-sessions", Context.MODE_PRIVATE)

    override suspend fun doWork(): Result {
        val upload = VideoUpload.from(inputData) ?: return Result.failure()
        val video = File(upload.localVideo)
        val thumbnail = File(upload.localThumbnail)
        val root = FirebaseStorage.getInstance().reference
        return try {
            if (!stillShown(upload)) return giveUp(upload, root, video, thumbnail)
            if (!exists(root.child(upload.thumbnailPath))) {
                root.child(upload.thumbnailPath).putBytes(thumbnail.readBytes(), JPEG).await()
            }
            if (!exists(root.child(upload.videoPath))) sendVideo(root.child(upload.videoPath), video, upload.videoPath)
            // Removed while it was going: what was sent goes too.
            if (!stillShown(upload)) return giveUp(upload, root, video, thumbnail)
            forgetSession(upload.videoPath)
            kept.forget(upload.videoPath)
            video.delete()
            thumbnail.delete()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.io.FileNotFoundException) {
            // The files on the phone are gone (data cleared): nothing left to send.
            kept.forget(upload.videoPath)
            stop(upload, video, e)
        } catch (e: Exception) {
            val refused = (e as? StorageException)?.errorCode == StorageException.ERROR_NOT_AUTHORIZED
            if (stopsAfter(runAttemptCount, refused)) stop(upload, video, e) else Result.retry()
        }
    }

    /** No more tries by itself: the member is told, and can send it again while the phone has it. */
    private fun stop(upload: VideoUpload, video: File, error: Exception): Result {
        forgetSession(upload.videoPath)
        reportVideoNotSent(applicationContext, error, runAttemptCount + 1, video.length())
        return Result.failure()
    }

    private suspend fun sendVideo(ref: StorageReference, video: File, videoPath: String) {
        if (!video.exists()) throw java.io.FileNotFoundException(video.path)
        val session = sessions.getString(videoPath, null)?.let(Uri::parse)
        val task = if (session != null) {
            ref.putFile(Uri.fromFile(video), MP4, session)
        } else {
            ref.putFile(Uri.fromFile(video), MP4)
        }
        task.addOnProgressListener { snapshot ->
            snapshot.uploadSessionUri?.let { uri ->
                if (sessions.getString(videoPath, null) != uri.toString()) sessions.edit().putString(videoPath, uri.toString()).apply()
            }
            if (snapshot.totalByteCount > 0) {
                setProgressAsync(workDataOf(PROGRESS to snapshot.bytesTransferred.toFloat() / snapshot.totalByteCount))
            }
        }
        try {
            task.await()
        } catch (e: CancellationException) {
            // WorkManager stopped the work (the Wi-Fi went away): the session stays for the next try.
            task.pause()
            throw e
        } catch (e: StorageException) {
            // A session too old (Storage keeps one about a week): the next try starts again.
            if (session != null && e.errorCode != StorageException.ERROR_NOT_AUTHORIZED) forgetSession(videoPath)
            throw e
        }
    }

    private suspend fun exists(ref: StorageReference): Boolean = try {
        ref.metadata.await()
        true
    } catch (e: StorageException) {
        if (fr.familia.app.core.photo.notThereYet(e.errorCode)) false else throw e
    }

    private suspend fun stillShown(upload: VideoUpload): Boolean {
        val path = upload.documentPath ?: return true
        return FirebaseFirestore.getInstance().document(path).get().metered("VideoUploads:212").await().exists()
    }

    /** No longer shown: nothing half sent stays in Storage, nothing stays on the phone. */
    private suspend fun giveUp(upload: VideoUpload, root: StorageReference, video: File, thumbnail: File): Result {
        for (path in listOf(upload.videoPath, upload.thumbnailPath)) {
            try {
                root.child(path).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not there, or not ours any more: the server removes it with its document.
            }
        }
        forgetSession(upload.videoPath)
        kept.forget(upload.videoPath)
        video.delete()
        thumbnail.delete()
        return Result.failure()
    }

    private fun forgetSession(videoPath: String) {
        sessions.edit().remove(videoPath).apply()
    }

    companion object {
        const val PROGRESS = "progress"
        private val MP4: StorageMetadata = StorageMetadata.Builder().setContentType("video/mp4").build()
        private val JPEG: StorageMetadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
    }
}
