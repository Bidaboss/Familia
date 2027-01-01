package fr.familia.app.core.video

import android.annotation.SuppressLint
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.VideoEncoderSettings
import fr.familia.app.core.model.CrashReport

/**
 * The ways to reduce a video, tried in this order until one works. None asks the encoder for its
 * full speed, as Media3 does by default: with it, the encoder of a Pixel 10 stops before giving any
 * picture, whatever the colours (25/12 and 01/01).
 */
enum class ReduceTry(val label: String) {
    /** The encoder of the chip, at its own pace. */
    Chip("encodeur de la puce"),

    /** The encoder of Android itself: slower, but it does not depend on the chip. */
    Software("encodeur d'Android"),
}

/**
 * Runs [export] with each [ReduceTry] until one works, and returns it; null when none did. Each
 * [VideoNotReadableException] is told to [onFailure]; anything else (a cancellation) stops at once.
 */
suspend fun firstTryThatWorks(onFailure: (ReduceTry, VideoNotReadableException) -> Unit, export: suspend (ReduceTry) -> Unit): ReduceTry? =
    ReduceTry.entries.firstOrNull { attempt ->
        try {
            export(attempt)
            true
        } catch (e: VideoNotReadableException) {
            onFailure(attempt, e)
            false
        }
    }

/** At [bitrate], without the speed Media3 asks of the encoder by default (see [ReduceTry]); also for the films. */
@SuppressLint("VisibleForTests") // Documented for apps too: RATE_UNSET turns the speed off.
@OptIn(UnstableApi::class)
internal fun encoderSettings(bitrate: Int = VideoLimits.VIDEO_BITRATE): VideoEncoderSettings = VideoEncoderSettings.Builder()
    .setBitrate(bitrate)
    .setEncoderPerformanceParameters(VideoEncoderSettings.RATE_UNSET, VideoEncoderSettings.RATE_UNSET)
    .build()

/**
 * [item] in plain colours (SDR). Left to itself, Media3 keeps the colours of an HDR video, and for
 * that quietly writes HEVC instead of the H.264 asked for, which not every phone plays.
 */
@OptIn(UnstableApi::class)
internal fun reduceComposition(item: EditedMediaItem): Composition = Composition.Builder(EditedMediaItemSequence(item))
    .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
    .build()

/** « Essai 1 sur 2 (encodeur de la puce), ERROR_CODE_ENCODING_FAILED, c2.android.avc.encoder »: nothing about the video or the member. */
internal fun reduceTryLine(attempt: ReduceTry, errorCode: String?, codec: String?): String =
    listOfNotNull("Essai ${attempt.ordinal + 1} sur ${ReduceTry.entries.size} (${attempt.label})", errorCode, codec).joinToString(", ")

/** [line] under [trace], still within what a report may hold. */
internal fun withLastLine(trace: String, line: String, max: Int = CrashReport.TRACE_MAX): String =
    trace.take((max - line.length - 1).coerceAtLeast(0)) + "\n" + line
