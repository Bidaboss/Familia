package fr.familia.app.core.video

import android.content.Context
import java.io.File
import java.util.UUID

/** A video reduced on the phone and its thumbnail, waiting to be sent: their files on the phone. */
data class PreparedVideo(val video: String, val thumbnail: String, val durationMs: Long)

/**
 * What a screen needs to publish videos (récit 120), so its ViewModel stays testable on the JVM:
 * [prepare] reduces one on the phone, [send] hands it to the sending in the background once the
 * document that shows it is written.
 */
interface VideoPublisher {
    /** Throws [VideoTooLongException], [VideoTooBigException] or [VideoNotReadableException]. */
    suspend fun prepare(source: String, onProgress: (Float) -> Unit): PreparedVideo

    fun send(prepared: PreparedVideo, videoPath: String, thumbnailPath: String, documentPath: String)

    /** « Envoyer les vidéos seulement en Wi-Fi » (récit 120 b). */
    var wifiOnly: Boolean
}

/** Reduces into the files of the app (not its cache: Android could empty it before the sending ends). */
class AndroidVideoPublisher(
    context: Context,
    /** Plusieurs familles (audit F3): the family of the container that sends, never just the open one. */
    private val familyId: String? = null,
    private val reducer: VideoReducer = Media3VideoReducer(context),
) : VideoPublisher {
    private val appContext = context.applicationContext
    private val settings = VideoSettings.of(appContext)

    override suspend fun prepare(source: String, onProgress: (Float) -> Unit): PreparedVideo {
        val folder = File(appContext.filesDir, KeptVideos.FOLDER).apply { mkdirs() }
        val name = UUID.randomUUID().toString()
        val reduced = reducer.reduce(source, File(folder, "$name.mp4"), onProgress)
        val thumbnail = File(folder, "$name-thumb.jpg").apply { writeBytes(reduced.thumbnail) }
        return PreparedVideo(reduced.file.absolutePath, thumbnail.absolutePath, reduced.durationMs)
    }

    override fun send(prepared: PreparedVideo, videoPath: String, thumbnailPath: String, documentPath: String) {
        VideoUploads.enqueue(appContext, VideoUpload(prepared.video, prepared.thumbnail, videoPath, thumbnailPath, documentPath), familyId)
    }

    override var wifiOnly: Boolean
        get() = settings.wifiOnly
        set(value) {
            settings.wifiOnly = value
        }
}
