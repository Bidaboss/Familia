package fr.familia.app.core.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EncoderSelector
import androidx.media3.transformer.EncoderUtil
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import fr.familia.app.core.crash.PendingCrashStore
import fr.familia.app.core.crash.pendingCrash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A video ready to be sent: the reduced MP4 on the phone, its thumbnail, and how long it lasts. */
data class ReducedVideo(val file: File, val thumbnail: ByteArray, val durationMs: Long) {
    override fun equals(other: Any?): Boolean =
        other is ReducedVideo && file == other.file && durationMs == other.durationMs && thumbnail.contentEquals(other.thumbnail)

    override fun hashCode(): Int = 31 * (31 * file.hashCode() + thumbnail.contentHashCode()) + durationMs.hashCode()
}

/**
 * Reduces a video chosen on the phone before it is sent (récit 120 a): nothing is done on a server.
 * [source] is the content URI as text, so ViewModels stay testable on the JVM.
 */
interface VideoReducer {
    /**
     * Writes the reduced video to [output] and returns it with its thumbnail, telling the progress
     * from 0 to 1. Throws [VideoTooLongException] over 1 min 30, before anything is made,
     * [VideoTooBigException] over 20 Mo, [VideoNotReadableException] when the phone cannot read it.
     */
    suspend fun reduce(source: String, output: File, onProgress: (Float) -> Unit = {}): ReducedVideo
}

/** Through Media3 Transformer, already used for the films of the trips (récit 108). */
@OptIn(UnstableApi::class)
class Media3VideoReducer(context: Context) : VideoReducer {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    override suspend fun reduce(source: String, output: File, onProgress: (Float) -> Unit): ReducedVideo {
        val uri = Uri.parse(source)
        // Unknown facts are no reason to give up: Transformer often reads what the retriever cannot.
        val facts = withContext(Dispatchers.IO) { runCatching { readFacts(uri) }.onFailure { report(it) }.getOrNull() }
        if (facts != null && facts.durationMs > VideoLimits.MAX_DURATION_MS) throw VideoTooLongException(facts.durationMs)
        output.parentFile?.mkdirs()
        output.delete()

        val effects = facts?.let { displayedSize(it.width, it.height, it.rotation) }
            ?.let { (width, height) -> reducedSize(width, height) }
            ?.let { (w, h) -> Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))) }
            ?: Effects.EMPTY
        val item = EditedMediaItem.Builder(MediaItem.fromUri(uri)).setEffects(effects).build()
        val worked = firstTryThatWorks(onFailure = { attempt, error -> report(error, attempt) }) { export(item, output, onProgress, it) }
        if (worked == null) withContext(Dispatchers.IO) { copyAsIs(uri, output) }

        val durationMs = facts?.durationMs ?: withContext(Dispatchers.IO) { runCatching { readFacts(Uri.fromFile(output)).durationMs }.getOrNull() }
        if (durationMs == null) {
            output.delete()
            throw VideoNotReadableException()
        }
        if (durationMs > VideoLimits.MAX_DURATION_MS) {
            output.delete()
            throw VideoTooLongException(durationMs)
        }
        val bytes = output.length()
        if (bytes > VideoLimits.MAX_BYTES) {
            output.delete()
            throw VideoTooBigException(bytes)
        }
        // The thumbnail from the reduced video, else from the chosen one, else a plain dark picture:
        // a video that plays is never refused for its thumbnail.
        val thumbnail = withContext(Dispatchers.IO) {
            thumbnailOf(output.absolutePath, durationMs) ?: thumbnailOf(source, durationMs) ?: plainThumbnail()
        }
        return ReducedVideo(output, thumbnail, durationMs)
    }

    /**
     * When the phone cannot reduce it, the chosen video is sent as it is if it already fits: an MP4
     * of 20 Mo at most (a short video filmed by the phone). Otherwise [VideoNotReadableException].
     */
    private fun copyAsIs(uri: Uri, output: File) {
        val resolver = appContext.contentResolver
        val bytes = runCatching { resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull()?.takeIf { it >= 0 }
            ?: runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else null }
            }.getOrNull()
            ?: -1L
        if (!canSendAsIs(resolver.getType(uri), bytes)) {
            output.delete()
            throw VideoNotReadableException()
        }
        try {
            resolver.openInputStream(uri)?.use { input -> output.outputStream().use { input.copyTo(it) } }
                ?: throw VideoNotReadableException()
        } catch (e: VideoNotReadableException) {
            output.delete()
            throw e
        } catch (e: Exception) {
            output.delete()
            throw VideoNotReadableException(e)
        }
    }

    /**
     * A video the phone could not reduce leaves a report in « Plantages » (without any name or
     * message), so that the admin sees on which phone and why: which [attempt], which encoder.
     */
    private fun report(error: Throwable, attempt: ReduceTry? = null) {
        runCatching {
            val crash = pendingCrash(error, REPORT_SCREEN, System.currentTimeMillis())
            val failure = error.cause as? ExportException
            val line = attempt?.let { reduceTryLine(it, failure?.errorCodeName, failure?.codecInfo?.name) }
            PendingCrashStore(appContext).add(if (line == null) crash else crash.copy(trace = withLastLine(crash.trace, line)))
        }
    }

    private data class Facts(val durationMs: Long, val width: Int, val height: Int, val rotation: Int)

    private fun readFacts(uri: Uri): Facts {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull() ?: 0L
            val duration = number(MediaMetadataRetriever.METADATA_KEY_DURATION)
            if (duration <= 0L) throw VideoNotReadableException()
            return Facts(
                durationMs = duration,
                width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt(),
                height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt(),
                rotation = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION).toInt(),
            )
        } catch (e: VideoNotReadableException) {
            throw e
        } catch (e: Exception) {
            throw VideoNotReadableException(e)
        } finally {
            retriever.release()
        }
    }

    /** H.264 around 1,5 Mbit/s and AAC, driven from the main thread as Transformer wants. */
    private suspend fun export(item: EditedMediaItem, output: File, onProgress: (Float) -> Unit, attempt: ReduceTry) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val encoders = DefaultEncoderFactory.Builder(appContext)
                .setRequestedVideoEncoderSettings(encoderSettings(attempt))
                .apply { if (attempt == ReduceTry.Software) setVideoEncoderSelector(SOFTWARE_ENCODERS) }
                .build()
            val progress = ProgressHolder()
            lateinit var poll: Runnable
            val transformer = Transformer.Builder(appContext)
                .setEncoderFactory(encoders)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        mainHandler.removeCallbacks(poll)
                        onProgress(1f)
                        continuation.resume(Unit)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        mainHandler.removeCallbacks(poll)
                        output.delete()
                        continuation.resumeWithException(VideoNotReadableException(exportException))
                    }
                })
                .build()
            poll = Runnable {
                if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(progress.progress / 100f)
                mainHandler.postDelayed(poll, PROGRESS_EVERY_MS)
            }
            continuation.invokeOnCancellation {
                // Called on any thread; Transformer wants the one it was started on.
                mainHandler.post {
                    mainHandler.removeCallbacks(poll)
                    transformer.cancel()
                    output.delete()
                }
            }
            output.delete()
            val hdrMode = if (attempt == ReduceTry.Fast) Composition.HDR_MODE_KEEP_HDR else Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
            val composition = Composition.Builder(EditedMediaItemSequence(item)).setHdrMode(hdrMode).build()
            transformer.start(composition, output.absolutePath)
            mainHandler.postDelayed(poll, PROGRESS_EVERY_MS)
        }
    }

    /** A picture taken one second in (or at the middle of a shorter video), 480 px at most, 64 Ko at most. */
    private fun thumbnailOf(video: String, durationMs: Long): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (video.startsWith("content:")) retriever.setDataSource(appContext, Uri.parse(video)) else retriever.setDataSource(video)
            val atUs = minOf(1_000L, durationMs / 2) * 1000
            val frame = retriever.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: return null
            val (w, h) = thumbnailSize(frame.width, frame.height)
            val small = if (w == frame.width && h == frame.height) frame else Bitmap.createScaledBitmap(frame, w, h, true)
            firstJpegUnder { quality ->
                ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
            }
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    /** A small dark picture, when no frame of the video could be read. */
    private fun plainThumbnail(): ByteArray {
        val picture = Bitmap.createBitmap(PLAIN_WIDTH, PLAIN_HEIGHT, Bitmap.Config.ARGB_8888).apply { eraseColor(PLAIN_COLOR) }
        return ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    }

    private companion object {
        const val PROGRESS_EVERY_MS = 300L
        const val REPORT_SCREEN = "video"
        const val PLAIN_WIDTH = 320
        const val PLAIN_HEIGHT = 180
        const val PLAIN_COLOR = 0xFF2B2420.toInt()

        /** The encoders of Android itself, which do not depend on the chip of the phone. */
        val SOFTWARE_ENCODERS = EncoderSelector { mimeType ->
            ImmutableList.copyOf(EncoderUtil.getSupportedEncoders(mimeType).filterNot { EncoderUtil.isHardwareAccelerated(it, mimeType) })
        }
    }
}
