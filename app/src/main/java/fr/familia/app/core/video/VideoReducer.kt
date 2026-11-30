package fr.familia.app.core.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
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
        val facts = withContext(Dispatchers.IO) { readFacts(uri) }
        if (facts.durationMs > VideoLimits.MAX_DURATION_MS) throw VideoTooLongException(facts.durationMs)
        output.parentFile?.mkdirs()
        output.delete()

        val (width, height) = displayedSize(facts.width, facts.height, facts.rotation)
        val effects = reducedSize(width, height)?.let { (w, h) ->
            Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT)))
        } ?: Effects.EMPTY
        val item = EditedMediaItem.Builder(MediaItem.fromUri(uri)).setEffects(effects).build()
        export(item, output, onProgress)

        val bytes = output.length()
        if (bytes > VideoLimits.MAX_BYTES) {
            output.delete()
            throw VideoTooBigException(bytes)
        }
        val thumbnail = withContext(Dispatchers.IO) { thumbnailOf(output, facts.durationMs) }
        if (thumbnail == null) {
            output.delete()
            throw VideoNotReadableException()
        }
        return ReducedVideo(output, thumbnail, facts.durationMs)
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
    private suspend fun export(item: EditedMediaItem, output: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val encoders = DefaultEncoderFactory.Builder(appContext)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(VideoLimits.VIDEO_BITRATE).build())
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
            transformer.start(item, output.absolutePath)
            mainHandler.postDelayed(poll, PROGRESS_EVERY_MS)
        }
    }

    /** A picture taken one second in (or at the middle of a shorter video), 480 px at most, 64 Ko at most. */
    private fun thumbnailOf(video: File, durationMs: Long): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.absolutePath)
            val atUs = minOf(1_000L, durationMs / 2) * 1000
            val frame = retriever.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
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

    private companion object {
        const val PROGRESS_EVERY_MS = 300L
    }
}
