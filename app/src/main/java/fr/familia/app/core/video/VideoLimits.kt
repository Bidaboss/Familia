package fr.familia.app.core.video

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The limits of a video (récit 120), the same in the app and in firebase/storage.rules: reduced on
 * the phone to 720p, H.264 around 1,5 Mbit/s and AAC, about 17 Mo for 1 min 30, never more than
 * 20 Mo; a JPEG thumbnail of 64 Ko at most.
 */
object VideoLimits {
    const val MAX_DURATION_MS = 90_000L
    const val MAX_BYTES = 20L * 1024 * 1024
    const val THUMBNAIL_MAX_BYTES = 64 * 1024
    const val VIDEO_BITRATE = 1_500_000
    const val SHORT_SIDE = 720
    const val THUMBNAIL_LONG_SIDE = 480

    /** The JPEG qualities tried for a thumbnail, best first, until one fits in [THUMBNAIL_MAX_BYTES]. */
    val THUMBNAIL_QUALITIES = listOf(82, 72, 62, 52, 42, 32)
}

/** A video longer than 1 min 30 (récit 120 b): the member is told before anything is made. */
class VideoTooLongException(val durationMs: Long) : Exception("Video of $durationMs ms")

/** A reduced video still over 20 Mo: never sent, Storage would refuse it. */
class VideoTooBigException(val bytes: Long) : Exception("Video of $bytes bytes")

/** The phone could not read or reduce the video (a format it does not know, no room left). */
class VideoNotReadableException(cause: Throwable? = null) : Exception("Video not readable", cause)

/**
 * Whether a video the phone could not reduce may still go as it is: an MP4 (what Storage accepts
 * and every phone plays) of [VideoLimits.MAX_BYTES] at most, its size known.
 */
fun canSendAsIs(mimeType: String?, bytes: Long): Boolean =
    mimeType.equals("video/mp4", ignoreCase = true) && bytes in 1..VideoLimits.MAX_BYTES

/** The size of a frame as it is seen, its rotation applied: a portrait video filmed upright stays upright. */
fun displayedSize(width: Int, height: Int, rotationDegrees: Int): Pair<Int, Int> =
    if (rotationDegrees.mod(180) == 90) height to width else width to height

/**
 * The size of the reduced video: its short side brought down to [shortSide] (720p), its shape kept,
 * both sides even as the H.264 encoders want them; null when it is already small enough, so that it
 * is never made bigger.
 */
fun reducedSize(width: Int, height: Int, shortSide: Int = VideoLimits.SHORT_SIDE): Pair<Int, Int>? {
    if (width <= 0 || height <= 0) return null
    val short = min(width, height)
    if (short <= shortSide) return null
    val scale = shortSide.toDouble() / short
    return even(width * scale) to even(height * scale)
}

/** The size of a thumbnail: its long side brought down to [longSide], never bigger than the frame. */
fun thumbnailSize(width: Int, height: Int, longSide: Int = VideoLimits.THUMBNAIL_LONG_SIDE): Pair<Int, Int> {
    val long = max(width, height)
    if (width <= 0 || height <= 0 || long <= longSide) return max(width, 1) to max(height, 1)
    val scale = longSide.toDouble() / long
    return max((width * scale).roundToInt(), 1) to max((height * scale).roundToInt(), 1)
}

/**
 * The first JPEG of [encode] (given a quality) that fits in [maxBytes], best quality first; null
 * when even the lowest is too big.
 */
fun firstJpegUnder(
    maxBytes: Int = VideoLimits.THUMBNAIL_MAX_BYTES,
    qualities: List<Int> = VideoLimits.THUMBNAIL_QUALITIES,
    encode: (quality: Int) -> ByteArray,
): ByteArray? = qualities.asSequence().map(encode).firstOrNull { it.size in 1..maxBytes }

/** « 1 min 30 », « 45 s »: how long a video is, for its thumbnail and the messages. */
fun videoDurationLabel(durationMs: Long): String {
    val seconds = ((durationMs + 500) / 1000).coerceAtLeast(0)
    val minutes = seconds / 60
    val rest = seconds % 60
    return when {
        minutes == 0L -> "$rest s"
        rest == 0L -> "$minutes min"
        else -> "$minutes min ${rest.toString().padStart(2, '0')}"
    }
}

private fun even(value: Double): Int = max(2, (value / 2).roundToInt() * 2)
