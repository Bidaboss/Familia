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
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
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

    /** Drops the copy of this phone. */
    suspend fun forget() = lock.withLock {
        withContext(Dispatchers.IO) { kept.delete() }
        prefs.edit { remove(HASH_KEY) }
    }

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
        .setOnAudioFocusChangeListener { change ->
            // The sound of a notification only passes over the song.
            if (change < 0 && change != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) stop()
        }
        .build()

    /** Plays [file] from its start; false when it cannot be read. */
    fun play(file: File): Boolean {
        stop()
        val refused = audio?.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_FAILED
        // Refused during a call: the song stays quiet. Refused otherwise, it plays all the same.
        if (refused && audio?.mode != AudioManager.MODE_NORMAL) return true
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(SONG_AUDIO)
                setDataSource(file.absolutePath)
                // This player, not the MediaPlayer: at its end the song is over, and the next hold starts it again.
                setOnCompletionListener { this@SecretSongPlayer.stop() }
                prepare()
                start()
            }
        }.getOrNull()
        playing = player != null
        if (player == null) audio?.abandonAudioFocusRequest(focus)
        return playing
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        if (player != null) audio?.abandonAudioFocusRequest(focus)
        player = null
        playing = false
    }
}

/**
 * The hidden song of the Accueil: a finger held 4 s on the 👋 of « Bonjour » ([hand]: where it is
 * touched, at least so many pixels wide, in the coordinates of the root) starts the song the admin
 * chose; the screen stays on while it plays, and the next touch anywhere on the Accueil stops it
 * (that touch does nothing else). Off in « Voir comme » ([enabled] false). Leaving the Accueil or the
 * app stops the song.
 */
@Composable
fun Modifier.secretSongHold(enabled: Boolean, hand: (minPx: Float) -> Rect?): Modifier {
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
        if (file == null || !player.play(file)) {
            scope.launch {
                // A copy that cannot be read is fetched again.
                if (file != null) store.forget()
                if (store.refresh()) store.keptFile()?.let(player::play)
            }
        }
    }
    if (!enabled && !playing) return this
    return this.then(mark).secretSongGesture(
        playing = { player.playing },
        hand = { minPx -> if (enabled) hand(minPx) else null },
        onHeld = { start() },
        onStop = player::stop,
    )
}

/**
 * The gesture of the song. A touch, 5 touches in a row or a scroll that starts on the 👋 work as
 * before: the finger is only watched at first. Once it has stayed still for [HOLD_SURE_MS], the gesture
 * is a hold: from then on only lifting the finger gives it up. A thumb that slides or a palm that
 * touches the screen changes nothing, and the page no longer scrolls under it. The song starts at 4 s,
 * the finger still down.
 */
@Composable
internal fun Modifier.secretSongGesture(playing: () -> Boolean, hand: (minPx: Float) -> Rect?, onHeld: () -> Unit, onStop: () -> Unit): Modifier {
    val windowInfo = LocalWindowInfo.current
    val isPlaying by rememberUpdatedState(playing)
    val zone by rememberUpdatedState(hand)
    val held by rememberUpdatedState(onHeld)
    val stop by rememberUpdatedState(onStop)
    val page = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return this.onGloballyPositioned { page[0] = it }.pointerInput(windowInfo) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (isPlaying()) {
                // « Un clic ailleurs et la musique s'arrête »: this touch only stops the song.
                stop()
                down.consume()
                consumeUntilUp()
                return@awaitEachGesture
            }
            val at = page[0]?.takeIf { it.isAttached }?.localToRoot(down.position)
            if (at == null || zone(HAND_ZONE.toPx())?.contains(at) != true) return@awaitEachGesture
            val released = withTimeoutOrNull(SecretSongRules.HOLD_MS) {
                val gone = withTimeoutOrNull(HOLD_SURE_MS) {
                    watchFinger(down, PointerEventPass.Final) { event, moved ->
                        SecretSongRules.stillHeld(event.changes.count { it.pressed }, moved, viewConfiguration.touchSlop, windowInfo.isWindowFocused)
                    }
                    true
                }
                if (gone == null) {
                    watchFinger(down, PointerEventPass.Initial) { event, moved ->
                        // The finger itself is left alone while it stays in place: a slow touch on what lies
                        // beside the 👋 (the avatar, the banner) is still a touch.
                        event.changes.forEach { if (it.id != down.id || moved > viewConfiguration.touchSlop) it.consume() }
                        true
                    }
                }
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

/** How wide and high the 👋 is touched: a thumb covers it and lands beside it. */
private val HAND_ZONE = 88.dp

/** A scroll has started long before this: past it, a finger on the 👋 is holding it. */
private const val HOLD_SURE_MS = 200L

/** Returns once the finger of [down] is lifted, or [holds] says no to how far it moved. */
private suspend fun AwaitPointerEventScope.watchFinger(down: PointerInputChange, pass: PointerEventPass, holds: (event: PointerEvent, moved: Float) -> Boolean) {
    while (true) {
        val event = awaitPointerEvent(pass)
        val finger = event.changes.firstOrNull { it.id == down.id }
        if (finger == null || !finger.pressed) return
        if (!holds(event, (finger.position - down.position).getDistance())) return
    }
}

/**
 * While the song plays, a ♪ that beats in a white round at the top of the Accueil (audit design 21/12):
 * the child who touches a tile sees why it did not open, the touch stops the song. Still when the phone
 * turns animations off. Drawn over the screen, it takes no touch.
 */
@Composable
internal fun songMark(playing: Boolean): Modifier {
    if (!playing) return Modifier
    val context = LocalContext.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleLarge.copy(color = Fam.Accent, fontWeight = FontWeight.ExtraBold)
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    // Read while drawing only: read here, each beat composed the whole Accueil again.
    val beat = if (animationsOff(context)) {
        null
    } else {
        rememberInfiniteTransition(label = "song")
            .animateFloat(1f, 1.18f, infiniteRepeatable(tween(SONG_BEAT_MS), RepeatMode.Reverse), label = "beat")
    }
    return Modifier.drawWithContent {
        drawContent()
        val radius = SONG_MARK_RADIUS.toPx()
        val center = Offset(size.width / 2f, top + SONG_MARK_TOP.toPx() + radius)
        scale(beat?.value ?: 1f, center) {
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
