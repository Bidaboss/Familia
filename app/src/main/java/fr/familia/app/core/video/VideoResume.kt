package fr.familia.app.core.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.Player

/**
 * Where a video is. Turning the phone makes the screen again, with a new player: without this it
 * started again from the beginning (retour d'essai du 01/01). The place is read from the player when
 * Android saves the screen, and given to the next player.
 */
class VideoResume(private var positionMs: Long = 0L, private var playing: Boolean = true) {
    private var player: Player? = null

    /** [player] takes up the video where the one before left it, playing or paused as it was. */
    fun attach(player: Player) {
        if (positionMs > 0) player.seekTo(positionMs)
        player.playWhenReady = playing
        this.player = player
    }

    /** To call before the release of [player]: its place is kept. */
    fun detach(player: Player) {
        if (this.player !== player) return
        read()
        this.player = null
    }

    private fun read() {
        val player = player ?: return
        positionMs = player.currentPosition
        playing = player.playWhenReady
    }

    private fun save(): List<Any> {
        read()
        return listOf(positionMs, playing)
    }

    companion object {
        val Saver: Saver<VideoResume, Any> = Saver(
            save = { it.save() },
            restore = { saved -> (saved as List<*>).let { VideoResume(it[0] as Long, it[1] as Boolean) } },
        )
    }
}

/** The place in the video of [key] (its path), kept when the phone turns; another video starts at its beginning. */
@Composable
fun rememberVideoResume(key: String): VideoResume = rememberSaveable(key, saver = VideoResume.Saver) { VideoResume() }

/**
 * Opens the video of a path, the whole screen, from the page and not from the tile touched: once the
 * phone is turned, a tile of a list may be out of the screen, and its video closed with it. Null: no
 * such page, the tile opens it itself.
 */
val LocalVideoOpener = staticCompositionLocalOf<((path: String) -> Unit)?> { null }
