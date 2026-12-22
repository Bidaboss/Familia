package fr.familia.app.feature.trips.voice

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.familia.app.R
import fr.familia.app.core.data.TripVoiceNote
import fr.familia.app.core.data.TripVoiceNotes
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamWindow
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.rememberLeaveGuard
import java.io.File
import kotlinx.coroutines.delay

/** « 0:42 », « 2:00 ». */
fun voiceDuration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** The seconds of a recording of [elapsedMillis], rounded up, within 1 and [TripVoiceNotes.MAX_SECONDS]. */
fun voiceSeconds(elapsedMillis: Long): Int =
    ((elapsedMillis + 999) / 1000).toInt().coerceIn(1, TripVoiceNotes.MAX_SECONDS)

/**
 * The microphone, in AAC mono at 48 kb/s (about 720 KB for 2 min): it stops by itself at
 * [TripVoiceNotes.MAX_SECONDS] or near [TripVoiceNotes.MAX_BYTES], whatever comes first.
 */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var startedAt = 0L

    val recording: Boolean get() = recorder != null

    fun start(file: File, onLimit: () -> Unit) {
        cancel()
        file.delete()
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(22_050)
            r.setAudioEncodingBitRate(48_000)
            r.setMaxDuration(TripVoiceNotes.MAX_SECONDS * 1000)
            // A margin for the header of the file.
            r.setMaxFileSize(TripVoiceNotes.MAX_BYTES - 64 * 1024)
            r.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED || what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED) onLimit()
            }
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
        } catch (e: Exception) {
            r.release()
            throw e
        }
        recorder = r
        startedAt = SystemClock.elapsedRealtime()
    }

    /** The seconds recorded, or 0 when nothing could be kept (stopped at once). */
    fun stop(): Int {
        val r = recorder ?: return 0
        recorder = null
        val seconds = voiceSeconds(SystemClock.elapsedRealtime() - startedAt)
        val kept = runCatching { r.stop() }.isSuccess
        r.release()
        return if (kept) seconds else 0
    }

    fun cancel() {
        recorder?.let { r ->
            runCatching { r.stop() }
            r.release()
        }
        recorder = null
    }
}

private sealed interface Recording {
    data object Idle : Recording
    data object On : Recording
    data class Done(val seconds: Int) : Recording
    data object Failed : Recording
}

/**
 * « Note vocale » (récit 104, règle 35): record up to 2 min, listen to it, send or start
 * again (VOB-15). The microphone is asked for the first time only. The note goes under [destination].
 */
@Composable
fun VoiceNoteDialog(destination: String, onSend: (file: File, seconds: Int) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val file = remember { File(context.cacheDir, "voice-note.m4a") }
    val recorder = remember { VoiceRecorder(context) }
    var state by remember { mutableStateOf<Recording>(Recording.Idle) }
    var elapsed by remember { mutableIntStateOf(0) }
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    // Refused for good: Android no longer asks, only its settings give the microphone back (VOB-15).
    var refused by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val player = rememberVoicePlayer()
    fun stop() {
        val seconds = recorder.stop()
        state = if (seconds > 0) Recording.Done(seconds) else Recording.Failed
    }
    fun begin() {
        player.stop()
        state = try {
            recorder.start(file) { stop() }
            elapsed = 0
            Recording.On
        } catch (e: Exception) {
            Recording.Failed
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        refused = !granted && context.activity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO) } == false
        if (granted) begin()
    }
    DisposableEffect(Unit) { onDispose { recorder.cancel() } }
    LaunchedEffect(state) {
        while (state == Recording.On) {
            delay(1_000)
            elapsed = (elapsed + 1).coerceAtMost(TripVoiceNotes.MAX_SECONDS)
        }
    }
    val current = state
    val recording = current == Recording.On
    // Once recorded (VOB-102, AUDIT-35), Retour asks « Jeter cette note ? » before losing it.
    val guard = rememberLeaveGuard(
        dirty = current is Recording.Done,
        onLeave = onDismiss,
        title = stringResource(R.string.voice_discard_title),
        body = null,
        discard = stringResource(R.string.voice_discard),
        keep = stringResource(R.string.voice_keep),
        handleBack = false,
    )
    FamWindow(
        title = stringResource(R.string.voice_title, destination),
        // While it records, a touch beside the window or Retour no longer loses the note (VOB-14):
        // « Arrêter » or « Annuler » say it. Recorded, a touch beside does nothing and Retour asks.
        onDismissRequest = { if (!recording) guard.leave() },
        properties = DialogProperties(dismissOnClickOutside = !recording && current !is Recording.Done, dismissOnBackPress = !recording),
        buttons = {
            when (current) {
                Recording.On -> FamButton(stringResource(R.string.voice_stop), { stop() }, Modifier.fillMaxWidth())
                is Recording.Done -> {
                    FamButton(stringResource(R.string.voice_send), { player.stop(); onSend(file, current.seconds) }, Modifier.fillMaxWidth())
                    val playing = player.playingId == DRAFT_ID
                    FamButton(
                        stringResource(if (playing) R.string.voice_stop_playing else R.string.voice_play),
                        { if (playing) player.stop() else player.play(DRAFT_ID, file.absolutePath) },
                        Modifier.fillMaxWidth(),
                        kind = FamButtonKind.Secondary,
                        icon = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    )
                    FamButton(stringResource(R.string.voice_again), { begin() }, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
                }
                else -> {
                    val blocked = refused && !allowed
                    if (blocked) FamButton(stringResource(R.string.voice_open_settings), { openAppDetails(context) }, Modifier.fillMaxWidth())
                    FamButton(
                        stringResource(R.string.voice_record),
                        { if (allowed) begin() else ask.launch(Manifest.permission.RECORD_AUDIO) },
                        Modifier.fillMaxWidth(),
                        kind = if (blocked) FamButtonKind.Secondary else FamButtonKind.Primary,
                    )
                }
            }
            // A note already recorded is asked about before it is lost.
            FamTextButton(stringResource(R.string.action_cancel), { if (current is Recording.Done) guard.leave() else onDismiss() }, Modifier.fillMaxWidth())
        },
        content = {
            Text(
                when (current) {
                    Recording.Idle -> if (refused && !allowed) {
                        stringResource(R.string.voice_mic_refused)
                    } else {
                        stringResource(if (allowed) R.string.voice_ready else R.string.voice_needs_mic, voiceDuration(TripVoiceNotes.MAX_SECONDS))
                    }
                    Recording.On -> stringResource(R.string.voice_recording, voiceDuration(elapsed), voiceDuration(TripVoiceNotes.MAX_SECONDS))
                    is Recording.Done -> elidedStringResource(R.string.voice_done, voiceDuration(current.seconds))
                    Recording.Failed -> stringResource(R.string.voice_failed)
                },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(stringResource(R.string.voice_quiet), color = Fam.InkSoft)
        },
    )
}

/** The note recorded and not sent yet, in [VoicePlayer.playingId]. */
private const val DRAFT_ID = "draft"

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** The page of Familia in the settings of the phone, where the microphone is given back. */
private fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData("package:${context.packageName}".toUri())
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** One voice note playing at a time, from its link; released when the screen goes. */
@Stable
class VoicePlayer {
    var playingId by mutableStateOf<String?>(null)
        private set
    private var player: MediaPlayer? = null

    fun play(note: TripVoiceNote, url: String) = play(note.id, url)

    /** [source]: a link, or a file of the phone. */
    fun play(id: String, source: String) {
        stop()
        val p = MediaPlayer()
        player = p
        playingId = id
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
            p.setDataSource(source)
            p.setOnPreparedListener { it.start() }
            p.setOnCompletionListener { stop() }
            p.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            p.prepareAsync()
        } catch (e: Exception) {
            stop()
        }
    }

    fun stop() {
        player?.let { p ->
            runCatching { p.stop() }
            p.release()
        }
        player = null
        playingId = null
    }
}

@Composable
fun rememberVoicePlayer(): VoicePlayer {
    val player = remember { VoicePlayer() }
    DisposableEffect(player) { onDispose { player.stop() } }
    return player
}
