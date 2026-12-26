package fr.familia.app.core.video

import android.annotation.SuppressLint
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.VideoEncoderSettings
import fr.familia.app.core.model.CrashReport

/**
 * The ways to reduce a video, tried in this order until one works. On some phones (a Pixel 10,
 * 25/12) the encoder of the chip stops before giving any picture, whatever the colours.
 */
enum class ReduceTry(val label: String) {
    /** The encoder of the chip, asked to go as fast as it can: what Media3 does by default. */
    Fast("rapide"),

    /** The same encoder at its own pace, in plain colours (an HDR video on a phone that cannot edit it). */
    Calm("sans forcer la vitesse"),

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

/** Around 1,5 Mbit/s; past the first try, the speed Media3 asks of the encoder is left out. */
@SuppressLint("VisibleForTests") // Documented for apps too: RATE_UNSET turns the speed off.
@OptIn(UnstableApi::class)
internal fun encoderSettings(attempt: ReduceTry): VideoEncoderSettings = VideoEncoderSettings.Builder()
    .setBitrate(VideoLimits.VIDEO_BITRATE)
    .apply {
        if (attempt != ReduceTry.Fast) setEncoderPerformanceParameters(VideoEncoderSettings.RATE_UNSET, VideoEncoderSettings.RATE_UNSET)
    }
    .build()

/** « Essai 1 sur 3 (rapide), ERROR_CODE_ENCODING_FAILED, c2.android.avc.encoder »: nothing about the video or the member. */
internal fun reduceTryLine(attempt: ReduceTry, errorCode: String?, codec: String?): String =
    listOfNotNull("Essai ${attempt.ordinal + 1} sur ${ReduceTry.entries.size} (${attempt.label})", errorCode, codec).joinToString(", ")

/** [line] under [trace], still within what a report may hold. */
internal fun withLastLine(trace: String, line: String, max: Int = CrashReport.TRACE_MAX): String =
    trace.take((max - line.length - 1).coerceAtLeast(0)) + "\n" + line
