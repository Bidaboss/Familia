package fr.familia.app.feature.secrets

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.animationsOff
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** The song chosen by the admin, as the admin page shows it. */
data class SecretSongInfo(val name: String?, val sizeBytes: Long)

/**
 * The song of the long press (secrets/song in Cloud Storage, read by the family of today). Each phone keeps
 * a copy in its own files and fetches it again only when the admin changed it (its MD5).
 */
class SecretSongStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("familia", Context.MODE_PRIVATE)
    private val kept = File(appContext.filesDir, "secret_song")
    private val reference get() = FirebaseStorage.getInstance().reference.child(SecretSongRules.STORAGE_PATH)

    /** The copy on this phone, or null while there is none. */
    fun keptFile(): File? = kept.takeIf { it.isFile && it.length() > 0 }

    /** Fetches the song again if the admin changed it; true when a copy is on the phone afterwards. */
    suspend fun refresh(): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val remote = reference.metadata.await()
                if (SecretSongRules.needsDownload(prefs.getString(HASH_KEY, null), keptFile() != null, remote.md5Hash)) {
                    val part = File(appContext.filesDir, "secret_song.part")
                    reference.getFile(part).await()
                    if (!part.renameTo(kept)) part.delete()
                    prefs.edit { putString(HASH_KEY, remote.md5Hash) }
                }
            }.onFailure { error ->
                // The admin has not chosen a song (or removed it): nothing plays.
                if ((error as? StorageException)?.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) {
                    kept.delete()
                    prefs.edit { remove(HASH_KEY) }
                }
            }
            keptFile() != null
        }
    }

    /** The song in place, for the admin page; null when there is none (or it cannot be read now). */
    suspend fun current(): SecretSongInfo? = runCatching {
        val meta = reference.metadata.await()
        SecretSongInfo(meta.getCustomMetadata(NAME_KEY), meta.sizeBytes)
    }.getOrNull()

    /** Sends the file picked by the admin in place of the song; the next refresh of each phone takes it. */
    suspend fun send(uri: Uri, mimeType: String, name: String?) {
        val metadata = StorageMetadata.Builder().setContentType(mimeType)
            .apply { if (name != null) setCustomMetadata(NAME_KEY, name.take(100)) }
            .build()
        reference.putFile(uri, metadata).await()
    }

    companion object {
        private const val HASH_KEY = "secretSongMd5"
        private const val NAME_KEY = "name"
        private val lock = Mutex()

        /** The phone checks once per launch of the app: a new song arrives at the next launch. */
        @Volatile
        private var checked = false

        internal fun firstCheck(): Boolean = !checked.also { checked = true }

        /** The name and size of a file picked in the system picker. */
        fun describe(context: Context, uri: Uri): Pair<String?, Long?> =
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (!c.moveToFirst()) return@use null to null
                    val name = c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { c.getString(it) }
                    val size = c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { c.getLong(it) }
                    name to size
                }
            }.getOrNull() ?: (null to null)
    }
}

private val SONG_AUDIO: AudioAttributes =
    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

/** Plays the kept song once, to its end, and keeps the screen on while it plays. */
@Stable
private class SecretSongPlayer(context: Context) {
    var playing by mutableStateOf(false)
        private set
    private var player: MediaPlayer? = null
    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    // The music of another app pauses, and a call stops the song (ACC-111).
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(SONG_AUDIO)
        .setOnAudioFocusChangeListener { change -> if (change < 0) stop() }
        .build()

    fun play(file: File) {
        stop()
        if (audio?.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_FAILED) return
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(SONG_AUDIO)
                setDataSource(file.absolutePath)
                setOnCompletionListener { stop() }
                prepare()
                start()
            }
        }.getOrNull()
        playing = player != null
        if (player == null) audio?.abandonAudioFocusRequest(focus)
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        if (player != null) audio?.abandonAudioFocusRequest(focus)
        player = null
        playing = false
    }
}

/**
 * The hidden song of the Accueil: a finger held 5 s on the 👋 of « Bonjour » ([hand], in the
 * coordinates of the root) starts the song the admin chose; the screen stays on while it plays, and
 * the next touch anywhere on the Accueil stops it (that touch does nothing else). Off in « Voir
 * comme » ([enabled] false). Leaving the Accueil or the app stops the song.
 */
@Composable
fun Modifier.secretSongHold(enabled: Boolean, hand: () -> Rect?): Modifier {
    val context = LocalContext.current
    val store = remember(context) { SecretSongStore(context) }
    val player = remember(context) { SecretSongPlayer(context) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    LaunchedEffect(store, enabled) {
        if (enabled && SecretSongStore.firstCheck()) store.refresh()
    }
    val playing = player.playing
    val mark = songMark(playing)
    DisposableEffect(playing, view) {
        if (playing) view.keepScreenOn = true
        onDispose { if (playing) view.keepScreenOn = false }
    }
    DisposableEffect(player) { onDispose { player.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }
    val start by rememberUpdatedState {
        val file = store.keptFile()
        if (file != null) {
            player.play(file)
        } else {
            scope.launch { if (store.refresh()) store.keptFile()?.let(player::play) }
        }
    }
    if (!enabled && !playing) return this
    return this.then(mark).secretSongGesture(
        playing = { player.playing },
        hand = { if (enabled) hand() else null },
        onHeld = { start() },
        onStop = player::stop,
    )
}

/**
 * The gesture of the song. A touch, 5 touches in a row or a scroll that starts on the 👋 work as
 * before: the finger is only watched at first. Once it has stayed still as long as a long press, the
 * gesture is a hold: its small drifts no longer scroll the page, which cancelled it within the 5 s.
 */
@Composable
internal fun Modifier.secretSongGesture(playing: () -> Boolean, hand: () -> Rect?, onHeld: () -> Unit, onStop: () -> Unit): Modifier {
    val windowInfo = LocalWindowInfo.current
    val isPlaying by rememberUpdatedState(playing)
    val zone by rememberUpdatedState(hand)
    val held by rememberUpdatedState(onHeld)
    val stop by rememberUpdatedState(onStop)
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this.onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(windowInfo) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (isPlaying()) {
                // « Un clic ailleurs et la musique s'arrête »: this touch only stops the song.
                stop()
                down.consume()
                consumeUntilUp()
                return@awaitEachGesture
            }
            if (zone()?.contains(down.position + origin) != true) return@awaitEachGesture
            val focused = { windowInfo.isWindowFocused }
            val released = withTimeoutOrNull(SecretSongRules.HOLD_MS) {
                val touched = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    watchFinger(down, viewConfiguration.touchSlop, PointerEventPass.Final, take = false, focused)
                    true
                }
                if (touched == null) watchFinger(down, HOLD_DRIFT.toPx(), PointerEventPass.Initial, take = true, focused)
                true
            }
            if (released == null && windowInfo.isWindowFocused) {
                held()
                // The finger lifts on whatever lies under it: that lift opens nothing.
                consumeUntilUp()
            }
        }
    }
}

/** How far a thumb may drift on the 👋 once it is held. */
private val HOLD_DRIFT = 24.dp

/** Returns once the finger of [down] is no longer held; meanwhile its moves are taken if [take]. */
private suspend fun AwaitPointerEventScope.watchFinger(down: PointerInputChange, slopPx: Float, pass: PointerEventPass, take: Boolean, focused: () -> Boolean) {
    while (true) {
        val event = awaitPointerEvent(pass)
        val finger = event.changes.firstOrNull { it.id == down.id }
        if (finger == null || !finger.pressed) return
        val moved = (finger.position - down.position).getDistance()
        if (!SecretSongRules.stillHeld(event.changes.count { it.pressed }, moved, slopPx, focused())) return
        if (take) event.changes.forEach { it.consume() }
    }
}

/**
 * While the song plays, a ♪ that beats in a white round at the top of the Accueil (audit design 21/12):
 * the child who touches a tile sees why it did not open, the touch stops the song. Still when the phone
 * turns animations off. Drawn over the screen, it takes no touch.
 */
@Composable
private fun songMark(playing: Boolean): Modifier {
    if (!playing) return Modifier
    val context = LocalContext.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleLarge.copy(color = Fam.Accent, fontWeight = FontWeight.ExtraBold)
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    val beat = if (animationsOff(context)) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "song")
        val scale by transition.animateFloat(1f, 1.18f, infiniteRepeatable(tween(SONG_BEAT_MS), RepeatMode.Reverse), label = "beat")
        scale
    }
    return Modifier.drawWithContent {
        drawContent()
        val radius = SONG_MARK_RADIUS.toPx()
        val center = Offset(size.width / 2f, top + SONG_MARK_TOP.toPx() + radius)
        scale(beat, center) {
            drawCircle(Fam.Filet, radius + 2.dp.toPx(), center)
            drawCircle(Fam.OnDark, radius, center)
            val note = measurer.measure("♪", style)
            drawText(note, topLeft = Offset(center.x - note.size.width / 2f, center.y - note.size.height / 2f))
        }
    }
}

private val SONG_MARK_RADIUS = 22.dp
private val SONG_MARK_TOP = 12.dp
private const val SONG_BEAT_MS = 500

private suspend fun AwaitPointerEventScope.consumeUntilUp() {
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}
