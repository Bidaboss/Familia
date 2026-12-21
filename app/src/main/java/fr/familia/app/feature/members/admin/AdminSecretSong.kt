package fr.familia.app.feature.members.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.feature.secrets.SecretSongInfo
import fr.familia.app.feature.secrets.SecretSongRules
import fr.familia.app.feature.secrets.SecretSongStore
import kotlinx.coroutines.launch

/** Where the line « Musique » stands. */
internal sealed interface SongState {
    data object Loading : SongState
    data class Shown(val info: SecretSongInfo?) : SongState
    data object Sending : SongState
    data class Sent(val name: String) : SongState
    data object Refused : SongState
    data object Failed : SongState
}

/**
 * 🎵 Musique (Surprises cachées): the song of the 5 s press on the Accueil. A touch opens the system
 * picker for a sound of the phone, sent in place of the old one (secrets/song in Cloud Storage);
 * each phone takes it at its next launch of Familia.
 */
@Composable
internal fun SecretSongLine() {
    val context = LocalContext.current
    val store = remember(context) { SecretSongStore(context) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<SongState>(SongState.Loading) }
    LaunchedEffect(store) { state = SongState.Shown(store.current()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri)
        val (name, size) = SecretSongStore.describe(context, uri)
        if (!SecretSongRules.acceptable(mime, size)) {
            state = SongState.Refused
            return@rememberLauncherForActivityResult
        }
        state = SongState.Sending
        scope.launch {
            state = runCatching { store.send(uri, mime!!, name) }
                .fold({ SongState.Sent(name.orEmpty()) }, { SongState.Failed })
        }
    }
    SecretSongRow(state, onClick = { if (state != SongState.Sending) picker.launch("audio/*") })
}

/** The line « 🎵 Musique » as [state] has it, without Firebase (the captures draw it too). */
@Composable
internal fun SecretSongRow(state: SongState, onClick: () -> Unit) {
    val subtitle = when (val s = state) {
        SongState.Loading -> stringResource(R.string.secrets_song_loading)
        is SongState.Shown -> when {
            s.info == null -> stringResource(R.string.secrets_song_none)
            s.info.name.isNullOrBlank() -> stringResource(R.string.secrets_song_unnamed)
            else -> stringResource(R.string.secrets_song_current, s.info.name)
        }
        SongState.Sending -> stringResource(R.string.secrets_song_sending)
        is SongState.Sent -> stringResource(R.string.secrets_song_sent, s.name.ifBlank { stringResource(R.string.secrets_song_line) })
        SongState.Refused -> stringResource(R.string.secrets_song_refused)
        SongState.Failed -> stringResource(R.string.secrets_song_failed)
    }
    AdminBlock(null) {
        AdminLine(
            emoji = "🎵",
            title = stringResource(R.string.secrets_song_line),
            subtitle = subtitle,
            // A refused file or a failed send is said in the red of errors, not in the grey of a subtitle (audit design 21/12).
            subtitleColor = if (state == SongState.Refused || state == SongState.Failed) GlassColors.Danger else GlassColors.Soft,
            end = LineEnd.None,
            onClick = onClick,
        )
    }
}
