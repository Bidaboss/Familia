package fr.familia.app.core.video

import android.content.Context
import androidx.work.Data
import com.google.firebase.storage.StorageException
import fr.familia.app.core.crash.PendingCrash
import fr.familia.app.core.crash.PendingCrashStore
import fr.familia.app.core.crash.pendingCrash
import fr.familia.app.core.crash.shortDigest
import java.io.File

/**
 * The videos still to send, kept beside their files until they arrive (01/01: a video « en cours
 * d'envoi » all day, given up in silence): what the work needs, so the member can start it again
 * even once WorkManager has given up. One small file per video, named after its place in Storage.
 */
internal class KeptVideos(private val folder: File) {

    private fun file(videoPath: String) = File(folder, "${shortDigest(videoPath)}.send")

    fun keep(upload: VideoUpload) {
        folder.mkdirs()
        file(upload.videoPath).writeBytes(upload.toData().toByteArray())
    }

    /** What was kept for [videoPath], if its video is still on the phone. */
    fun find(videoPath: String): VideoUpload? {
        val kept = file(videoPath).takeIf { it.exists() } ?: return null
        return runCatching { VideoUpload.from(Data.fromByteArray(kept.readBytes())) }.getOrNull()
            ?.takeIf { File(it.localVideo).exists() && File(it.localThumbnail).exists() }
    }

    fun forget(videoPath: String) {
        file(videoPath).delete()
    }

    /** What nobody sent again for a month leaves the phone. */
    fun sweep(nowMillis: Long) {
        folder.listFiles().orEmpty().filter { nowMillis - it.lastModified() > KEPT_MS }.forEach { it.delete() }
    }

    companion object {
        const val FOLDER = "videos-to-send"
        private const val KEPT_MS = 30L * 24 * 60 * 60 * 1000

        fun of(context: Context) = KeptVideos(File(context.applicationContext.filesDir, FOLDER))
    }
}

/** What to say when the video is not in Storage. */
enum class VideoAbsence {
    /** This phone is not the one that sends it, or knows nothing of it. */
    Elsewhere,

    /** Leaving this phone now. */
    Sending,

    /** On this phone, waiting for the network, the Wi-Fi or its next try. */
    Waiting,

    /** Given up by this phone, which still has it. */
    Failed,

    /** Given up by this phone, which has it no more. */
    Lost,
}

/** Pure: why the video is not there, from its work on this phone and whether its file is [kept]. */
internal fun videoAbsence(state: VideoUploadState?, kept: Boolean): VideoAbsence = when (state) {
    is VideoUploadState.Sending -> VideoAbsence.Sending
    VideoUploadState.Waiting -> VideoAbsence.Waiting
    VideoUploadState.Failed -> if (kept) VideoAbsence.Failed else VideoAbsence.Lost
    // WorkManager forgets a finished work after a while; the file kept says it never arrived.
    null -> if (kept) VideoAbsence.Failed else VideoAbsence.Elsewhere
    VideoUploadState.Sent -> VideoAbsence.Elsewhere
}

/** After an error: try again later, or stop and let the member decide. */
internal fun stopsAfter(attempt: Int, refused: Boolean): Boolean = attempt >= if (refused) MAX_REFUSED else MAX_ATTEMPTS

/** A refusal can come from a moment without a fresh sign-in: a few tries before it is believed. */
private const val MAX_REFUSED = 3
private const val MAX_ATTEMPTS = 20

/** The kind of the report of a video given up, in « Plantages »: the app did not close. */
class VideoNotSent : Exception()

/** Nothing of the member or of the video: the error, the tries and the size. One kind per error. */
internal fun videoNotSentReport(error: Exception, attempts: Int, bytes: Long): PendingCrash {
    val code = (error as? StorageException)?.errorCode
    val reason = listOfNotNull(error.javaClass.name, code?.let { "code $it" }).joinToString(", ")
    val name = VideoNotSent::class.java.name
    return pendingCrash(VideoNotSent(), "video", System.currentTimeMillis()).copy(
        trace = listOf(name, "\tErreur : $reason", "\tEssais : $attempts", "\tTaille : ${bytes / 1024} Ko").joinToString("\n"),
        signature = shortDigest("$name|$reason"),
    )
}

/** Goes with the crashes kept on the phone; never lets the report hide the failure itself. */
internal fun reportVideoNotSent(context: Context, error: Exception, attempts: Int, bytes: Long) {
    runCatching { PendingCrashStore(context.applicationContext).add(videoNotSentReport(error, attempts, bytes)) }
}
