package fr.familia.app.feature.trips.story

import fr.familia.app.core.theme.Fam
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.SharedTrace
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.WithMessages
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.video.VideoCache
import fr.familia.app.core.video.rememberVideoResume
import fr.familia.app.feature.feed.DetailCommentField
import fr.familia.app.feature.feed.DetailCommentList
import fr.familia.app.feature.feed.DetailCream
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedSocial
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.member
import fr.familia.app.feature.feed.rememberDetailComments
import fr.familia.app.core.ui.talkBackOn
import fr.familia.app.feature.trips.trace.SharedTraces
import fr.familia.app.feature.trips.trace.TraceStoryStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/*
 * La visionneuse de la story du jour (récit 142, maquette figée story-journee-FIGE-v1, écran D):
 * plein écran noir. Une photo 5 s ; une vidéo se lit avec le son jusqu'au bout, sa barre avance avec
 * elle, 🔇 coupe le son. Toucher à droite = suivante, à gauche (le premier tiers) = précédente, garder
 * appuyé = pause, glisser vers le bas = fermer, ✕ toujours visible. Chaque élément porte le visage de
 * son auteur ; la légende du jour en bas ; ♥ et 💬 à droite ; le champ « Écrire un commentaire… »
 * fixé en bas ouvre les commentaires (le fil gazette story:{t}:{jour}). Avec TalkBack, rien ne défile
 * tout seul : les actions « Suivante » et « Précédente » de l'élément.
 *
 * Used by the card of the gazette and by the screen Stories of a trip (lot 2).
 */

/** How long a photo stays (règle 8). */
const val STORY_PHOTO_MILLIS = 5_000L

private val Shade = Fam.PhotoShade
private val Ghost = Fam.OnDark.copy(alpha = 0.15f)
private val Liked = Color(0xFFFF8FAB)
private val TripRound = Color(0xFF2E7FA6)

/**
 * The story [shown] the whole screen, from its element [startAt]. [env] null: no J'aime nor
 * comments (outside the gazette without Firebase). Opening it marks the story seen (StorySeen).
 */
@OptIn(UnstableApi::class)
@Composable
fun StoryViewer(
    shown: StoryShown,
    context: FeedContext,
    env: FeedSocialEnv?,
    onClose: () -> Unit,
    startAt: Int = 0,
    /** Récit 151, écran G: the traces shared that day, the last image of the story. */
    traces: List<SharedTrace> = emptyList(),
    /** The colour of each person (SharedTraces.colorsOf), the same as on the page of the trip. */
    traceColors: Map<String, Int> = emptyMap(),
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        WithMessages { StoryViewerContent(shown, context, env, onClose, startAt, traces = traces, traceColors = traceColors) }
    }
}

/** The inside of [StoryViewer], without its window (screenshots). */
@OptIn(UnstableApi::class)
@Composable
fun StoryViewerContent(
    shown: StoryShown,
    context: FeedContext,
    env: FeedSocialEnv?,
    onClose: () -> Unit,
    startAt: Int = 0,
    /** False in the screenshots: nothing moves on by itself. */
    autoPlay: Boolean = true,
    /** Récit 151, écran G: the traces shared that day, shown after the photos and videos. */
    traces: List<SharedTrace> = emptyList(),
    traceColors: Map<String, Int> = emptyMap(),
) {
    run {
        val android = LocalContext.current
        val close by rememberUpdatedState(onClose)
        val elements = shown.elements
        if (elements.isEmpty()) {
            // Everything taken out while it was open: nothing left to show.
            LaunchedEffect(Unit) { close() }
            return
        }
        LaunchedEffect(shown.key, shown.size) { StorySeen.mark(android, shown.key, shown.size) }
        // Also with the animations of the phone off (TRA-21): a touch goes on, nothing moves alone.
        val talkBack = remember(android) { talkBackOn(android) || animationsOff(android) } || !autoPlay
        // The traces shared of the day come last, one image for all (écran G).
        val dayTraces = remember(traces, shown.day) { SharedTraces.ofDay(traces, shown.day) }
        val pages = elements.size + if (dayTraces.isEmpty()) 0 else 1
        var index by rememberSaveable(shown.key) { mutableIntStateOf(startAt.coerceIn(elements.indices)) }
        val at = index.coerceIn(0, pages - 1)
        // Null: the image of the traces.
        val element = elements.getOrNull(at)
        var restart by remember { mutableIntStateOf(0) }
        var progress by remember(at, restart) { mutableFloatStateOf(0f) }
        var held by remember { mutableStateOf(false) }
        var commenting by rememberSaveable { mutableStateOf(false) }
        var muted by rememberSaveable { mutableStateOf(false) }
        var pulled by remember { mutableFloatStateOf(0f) }
        val count by rememberUpdatedState(pages)
        val paused = held || commenting
        val pausedNow by rememberUpdatedState(paused)
        fun next() {
            if (index < count - 1) index++ else close()
        }
        fun previous() {
            if (index > 0) index-- else restart++
        }
        // A photo: 5 s, the bar filling with the time; a held finger or the comments stop it.
        if (element !is StoryElement.Video && !talkBack && !LocalInspectionMode.current) {
            LaunchedEffect(at, restart) {
                var last = withFrameMillis { it }
                while (progress < 1f) {
                    val now = withFrameMillis { it }
                    if (!pausedNow) progress = (progress + (now - last) / STORY_PHOTO_MILLIS.toFloat()).coerceAtMost(1f)
                    last = now
                }
                next()
            }
        }
        val spokenElement = if (element == null) {
            stringResource(R.string.story_viewer_trace_of, at + 1, pages)
        } else {
            stringResource(
                if (element is StoryElement.Video) R.string.story_viewer_video_of else R.string.story_viewer_photo_of,
                at + 1,
                pages,
                context.member(element.authorId)?.firstName ?: element.authorName,
            )
        }
        val nextLabel = stringResource(R.string.story_viewer_next)
        val previousLabel = stringResource(R.string.story_viewer_previous)
        Box(
            Modifier
                .fillMaxSize()
                .background(Shade),
        ) {
            // The stage: the photo or the video, and the touches that move in the story.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { if (pulled > 120.dp.toPx()) close() else pulled = 0f },
                            onDragCancel = { pulled = 0f },
                        ) { change, amount ->
                            pulled = (pulled + amount).coerceAtLeast(0f)
                            change.consume()
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                tryAwaitRelease()
                                held = false
                            },
                            onLongPress = { held = true },
                            onTap = { o -> if (o.x < size.width / 3f) previous() else next() },
                        )
                    }
                    .semantics {
                        contentDescription = spokenElement
                        customActions = listOf(
                            CustomAccessibilityAction(nextLabel) { next(); true },
                            CustomAccessibilityAction(previousLabel) { previous(); true },
                        )
                    },
            ) {
                when (element) {
                    null -> TraceStoryStage(dayTraces, traceColors, { context.member(it) })
                    is StoryElement.Photo -> StorageImage(
                        element.imagePath,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        showLoading = true,
                    )
                    is StoryElement.Video -> StoryVideoStage(
                        element,
                        muted = muted,
                        paused = paused,
                        onProgress = { progress = it },
                        onEnd = { next() },
                        auto = !talkBack,
                    )
                }
            }
            // The shades of the maquette: dark at the top for the bars, darker at the bottom for the texts.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Fam.PhotoShade.copy(alpha = 0.55f),
                            0.22f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Fam.PhotoShade.copy(alpha = 0.8f),
                        ),
                    ),
            )
            // AUDIT-29 (VOB-08): a veil of its own under the bars and the header, dark down to the date line
            // (2,6:1 on a light photo before), then clear in its last 32 dp.
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(0f to Shade.copy(alpha = 0.6f), 0.8f to Shade.copy(alpha = 0.55f), 1f to Color.Transparent))
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 32.dp),
            ) {
                StoryBars(pages, at, progress, Modifier.padding(end = 4.dp))
                StoryViewerHeader(shown, showMute = element is StoryElement.Video, muted = muted, onMute = { muted = !muted }, onClose = close)
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 10.dp, bottom = 16.dp),
            ) {
                if (element != null) {
                    AuthorChip(element, context)
                    Spacer(Modifier.height(12.dp))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        shown.caption,
                        color = Fam.OnDark,
                        fontSize = FamSize.Text,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp, bottom = 8.dp),
                    )
                    if (env != null) StorySideButtons(shown, env, onComments = { commenting = true })
                }
                if (env != null && !env.readOnly && env.comments != null) {
                    Spacer(Modifier.height(12.dp))
                    CommentInvite(onClick = { commenting = true }, Modifier.padding(end = 2.dp))
                }
            }
        }
        if (commenting && env != null) StoryComments(shown, context, env, onClose = { commenting = false })
    }
}

/** One bar per element (3 dp, 4 dp apart): white once seen, filling for the current one. */
@Composable
internal fun StoryBars(count: Int, current: Int, progress: Float, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val filled = when {
                i < current -> 1f
                i == current -> progress
                else -> 0f
            }
            Box(Modifier.weight(1f).height(3.dp).clip(FamRadius.Circle).background(Fam.Surface.copy(alpha = 0.45f))) {
                if (filled > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(filled).background(Fam.Surface))
            }
        }
    }
}

/** « Océan · jour 3 », « mer. 13 avril · 10 éléments », then the sound and the cross. */
@Composable
private fun StoryViewerHeader(shown: StoryShown, showMute: Boolean, muted: Boolean, onMute: () -> Unit, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(TripRound).border(2.dp, Fam.OnDark, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Luggage, contentDescription = null, tint = Fam.OnDark, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.story_viewer_title, shown.tripTitle, shown.dayNumber),
                color = Fam.OnDark,
                fontSize = FamSize.Note,
                lineHeight = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                frenchDate(shown.day, "EEE d MMMM") + " · " + pluralStringResource(R.plurals.story_viewer_elements, shown.size, shown.size),
                color = Fam.OnDark,
                fontSize = FamSize.Note,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (showMute) {
            GhostRound(if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, stringResource(if (muted) R.string.story_viewer_sound_on else R.string.story_viewer_sound_off), onMute)
        }
        GhostRound(Icons.Filled.Close, stringResource(R.string.photo_viewer_close), onClose)
    }
}

/** A round of 44 dp drawn in 56 dp of touch (règle du projet), on the black. */
@Composable
private fun GhostRound(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Ghost), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Fam.OnDark, modifier = Modifier.size(24.dp))
        }
    }
}

/** The face of who added the element, and when it was taken: « Inès · 19 h 12 ». */
@Composable
private fun AuthorChip(element: StoryElement, context: FeedContext) {
    val member = context.member(element.authorId)
    val name = member?.firstName ?: element.authorName
    val time = element.takenAt?.let { formatTime(it.atZone(FAMILY_ZONE).toLocalTime()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(FamRadius.LargeShape)
            .background(Fam.PhotoShade.copy(alpha = 0.45f))
            .padding(start = 3.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
    ) {
        if (member != null) {
            Box(Modifier.border(1.5.dp, Fam.OnDark, CircleShape).padding(1.5.dp)) { MemberAvatar(member, size = 26.dp) }
            Spacer(Modifier.width(6.dp))
        }
        Text(listOfNotNull(name, time).joinToString(" · "), color = Fam.OnDark, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
    }
}

/** ♥ and 💬 of the story, rounds of 48 dp with their counts under them. */
@Composable
private fun StorySideButtons(shown: StoryShown, env: FeedSocialEnv, onComments: () -> Unit) {
    val flow = remember(shown.threadId, env.threads) { env.threads.observe(shown.threadId).catch { emit(GazetteThread()) } }
    val thread by flow.collectAsStateWithLifecycle(initialValue = GazetteThread())
    val mine = thread.reactionOf(env.me.id)
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.feed_social_failed)
    val likes = thread.reactions.size
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SideRound(
            symbol = mine ?: "♥",
            tint = if (mine != null) Liked else Fam.OnDark,
            label = pluralStringResource(R.plurals.feed_social_likes, likes, likes),
            enabled = !env.readOnly,
            on = mine != null,
        ) {
            scope.launch {
                try {
                    env.threads.react(shown.threadId, env.me.id, if (mine == null) GazetteReactions.first() else null)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    AppMessages.say(failed)
                }
            }
        }
        Text("$likes", color = Fam.OnDark, fontSize = FamSize.Note, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
        Spacer(Modifier.height(8.dp))
        val comments = thread.commentCount
        SideRound("💬", Fam.OnDark, pluralStringResource(R.plurals.story_viewer_comments, comments, comments), enabled = env.comments != null, onClick = onComments)
        Text("$comments", color = Fam.OnDark, fontSize = FamSize.Note, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
    }
}

@Composable
private fun SideRound(symbol: String, tint: Color, label: String, enabled: Boolean, on: Boolean? = null, onClick: () -> Unit) {
    // « 3 j'aime », and whether mine is one of them (VOB-23).
    val state = on?.let { stringResource(if (it) R.string.story_viewer_liked else R.string.story_viewer_not_liked) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics {
                contentDescription = label
                if (on != null) toggleableState = ToggleableState(on)
                if (state != null) stateDescription = state
            },
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Fam.Surface.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Text(symbol, color = tint, fontSize = FamSize.Figure, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** « Écrire un commentaire… » fixed at the bottom (52 dp, outlined in white): opens the comments. */
@Composable
private fun CommentInvite(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.feed_social_field)
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.Circle)
            .border(1.5.dp, Fam.OnDark.copy(alpha = 0.5f), FamRadius.Circle)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Text(label, color = Fam.OnDark.copy(alpha = 0.8f), fontSize = FamSize.Text, fontWeight = FontWeight.Bold)
    }
}

/** The comments of the story on black, in a sheet over the viewer, which waits under it. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StoryComments(shown: StoryShown, context: FeedContext, env: FeedSocialEnv, onClose: () -> Unit) {
    val social = remember(shown.threadId) { FeedSocial(shown.threadId, dark = true) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Fam.NightPage, contentColor = Fam.OnDark) {
        val scheme = MaterialTheme.colorScheme.copy(
            onSurface = Fam.OnDark,
            onSurfaceVariant = DetailCream,
            onBackground = Fam.OnDark,
            primary = DetailCream,
            surface = Fam.NightField,
            surfaceContainerHigh = Fam.NightField,
        )
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalContentColor provides Fam.OnDark) {
                if (env.comments == null) return@CompositionLocalProvider
                val comments = rememberDetailComments(env, social)
                val state by comments.uiState.collectAsStateWithLifecycle()
                Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        DetailCommentList(state, comments, context, env.readOnly)
                    }
                    if (!env.readOnly) DetailCommentField(state, comments, context)
                }
            }
        }
    }
}

/**
 * A video of the story: its first image while it comes, then it plays with the sound (règle 8),
 * the bar following it, the next element once it ends. A video still on its way says so and the
 * story goes on after a moment. With TalkBack ([auto] false) it waits for « Suivante ».
 */
@OptIn(UnstableApi::class)
@Composable
private fun StoryVideoStage(
    video: StoryElement.Video,
    muted: Boolean,
    paused: Boolean,
    onProgress: (Float) -> Unit,
    onEnd: () -> Unit,
    auto: Boolean,
) {
    val storage = LocalPhotoStorage.current
    val end by rememberUpdatedState(onEnd)
    val progress by rememberUpdatedState(onProgress)
    var url by remember(video.key) { mutableStateOf<String?>(null) }
    var missing by remember(video.key) { mutableStateOf(false) }
    var playing by remember(video.key) { mutableStateOf(false) }
    // The phone turned: the video goes on at the same place.
    val resume = rememberVideoResume(video.key)
    val inspection = LocalInspectionMode.current
    if (!inspection) {
        LaunchedEffect(video.key, storage) {
            val files = storage ?: run { missing = true; return@LaunchedEffect }
            try {
                url = files.downloadUrl(video.videoPath)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                missing = true
            }
        }
    }
    if (missing && auto) {
        LaunchedEffect(video.key) {
            delay(3_000)
            end()
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!playing) StorageImage(video.thumbnailPath, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        val shown = url
        if (shown != null && !inspection) {
            val context = LocalContext.current
            val player = remember(shown) {
                // From the phone when this video was already seen (VideoCache).
                VideoCache.player(context, shown).apply {
                    setMediaItem(MediaItem.fromUri(shown))
                    resume.attach(this)
                    prepare()
                }
            }
            DisposableEffect(player) {
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) {
                            progress(1f)
                            if (auto) end()
                        }
                    }

                    override fun onRenderedFirstFrame() {
                        playing = true
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        missing = true
                    }
                }
                player.addListener(listener)
                onDispose {
                    player.removeListener(listener)
                    resume.detach(player)
                    player.release()
                }
            }
            LaunchedEffect(player, paused) { player.playWhenReady = !paused }
            LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
            LaunchedEffect(player) {
                while (true) {
                    val length = player.duration
                    if (length > 0) progress((player.currentPosition.toFloat() / length).coerceIn(0f, 1f))
                    delay(100)
                }
            }
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        keepScreenOn = true
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
        when {
            missing -> Text(
                stringResource(R.string.video_not_yet),
                color = Fam.OnDark,
                fontSize = FamSize.Body,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp),
            )
            !playing && !inspection -> CircularProgressIndicator(Modifier.size(40.dp), color = Fam.OnDark, strokeWidth = 3.dp)
        }
    }
}
