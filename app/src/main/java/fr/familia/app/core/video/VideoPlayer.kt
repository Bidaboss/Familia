package fr.familia.app.core.video

import fr.familia.app.core.theme.Fam
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import fr.familia.app.R
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

/**
 * The thumbnail of a video with a round ▶ of 56 dp (récit 120 b): a video never plays by itself,
 * the member touches it and it opens in [VideoPlayerSheet]. [durationMs] adds « 1 min 30 » in a
 * corner when it is known.
 */
@Composable
fun VideoThumbnail(thumbnailPath: String, onPlay: () -> Unit, modifier: Modifier = Modifier, durationMs: Long? = null) {
    val label = stringResource(R.string.video_play)
    Box(
        modifier
            .clickable(onClickLabel = label, role = Role.Button, onClick = onPlay)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        StorageImage(thumbnailPath, contentDescription = null, modifier = Modifier.matchParentSize())
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(Fam.PhotoShade.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Fam.OnDark, modifier = Modifier.size(32.dp))
        }
        if (durationMs != null) {
            Surface(
                color = Fam.PhotoShade.copy(alpha = 0.55f),
                contentColor = Fam.OnDark,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
            ) {
                Text(
                    videoDurationLabel(durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * The video of Storage at [videoPath], alone on black, the whole screen (choix du dev, récit 120):
 * one player at a time, made when the sheet opens and released when it closes, the controls of
 * Media3 to pause and move in it. The cross of 56 dp, the back arrow or the back gesture close it.
 * A video still on its way says so instead of an error. Turning the phone goes on at the same place
 * ([VideoResume]).
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerSheet(
    videoPath: String,
    onClose: () -> Unit,
    /** Drawn over the video, in its box: « Supprimer » in a corner for an album (récit 121). */
    extra: @Composable BoxScope.() -> Unit = {},
) {
    val resume = rememberVideoResume(videoPath)
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val storage = LocalPhotoStorage.current
        var url by remember(videoPath) { mutableStateOf<String?>(null) }
        var missing by remember(videoPath) { mutableStateOf(false) }
        // Goes up when this phone has just sent it: the video is asked again.
        var arrivals by remember(videoPath) { mutableStateOf(0) }
        LaunchedEffect(videoPath, storage, arrivals) {
            val photos = storage ?: return@LaunchedEffect
            try {
                url = photos.downloadUrl(videoPath)
                missing = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                missing = true
            }
        }
        Box(Modifier.fillMaxSize().background(Fam.PhotoShade), contentAlignment = Alignment.Center) {
            val shown = url
            when {
                shown != null && !LocalInspectionMode.current -> VideoSurface(shown, resume)
                missing -> SentFromHere(videoPath, onSent = { arrivals++ })
                else -> CircularProgressIndicator(Modifier.size(40.dp), color = Fam.OnDark, strokeWidth = 3.dp)
            }
            IconButton(
                onClick = onClose,
                colors = IconButtonDefaults.iconButtonColors(containerColor = Fam.PhotoShade.copy(alpha = 0.55f), contentColor = Fam.OnDark),
                modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp).size(56.dp).clip(CircleShape),
            ) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.photo_viewer_close))
            }
            extra()
        }
    }
}

/** Where the missing video stands on this phone, followed live; asked again once it has arrived. */
@Composable
private fun SentFromHere(videoPath: String, onSent: () -> Unit) {
    val context = LocalContext.current
    val states = remember(videoPath) { runCatching { VideoUploads.state(context, videoPath) }.getOrNull() ?: flowOf(null) }
    val state by states.collectAsStateWithLifecycle(null)
    var kept by remember(videoPath) { mutableStateOf(false) }
    LaunchedEffect(videoPath, state) {
        kept = withContext(Dispatchers.IO) { runCatching { VideoUploads.isKept(context, videoPath) }.getOrDefault(false) }
    }
    val sent = state == VideoUploadState.Sent
    LaunchedEffect(sent) { if (sent) onSent() }
    VideoAbsent(videoAbsence(state, kept), onSendNow = if (kept) ({ VideoUploads.sendNow(context, videoPath) }) else null)
}

/** The words for a video that is not there, and « Envoyer maintenant » on the phone that has it. */
@Composable
internal fun VideoAbsent(absence: VideoAbsence, onSendNow: (() -> Unit)?) {
    Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            stringResource(
                when (absence) {
                    VideoAbsence.Elsewhere -> R.string.video_not_yet
                    VideoAbsence.Sending -> R.string.video_sending
                    VideoAbsence.Waiting -> R.string.video_waiting
                    VideoAbsence.Failed -> R.string.video_send_failed
                    VideoAbsence.Lost -> R.string.video_send_lost
                },
            ),
            color = Fam.OnDark,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (onSendNow != null && (absence == VideoAbsence.Waiting || absence == VideoAbsence.Failed)) {
            FamButton(stringResource(R.string.video_send_now), onClick = onSendNow, kind = FamButtonKind.Secondary)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(url: String, resume: VideoResume) {
    val context = LocalContext.current
    val player = remember(url) {
        // From the phone when this video was already seen (VideoCache).
        VideoCache.player(context, url).apply {
            setMediaItem(MediaItem.fromUri(url))
            // The member touched the video to see it: it starts, once; the phone turned, it goes on.
            resume.attach(this)
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose {
            resume.detach(player)
            player.release()
        }
    }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                keepScreenOn = true
            }
        },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
    )
}
