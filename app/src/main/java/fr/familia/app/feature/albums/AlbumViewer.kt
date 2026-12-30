package fr.familia.app.feature.albums

import fr.familia.app.core.theme.Fam
import fr.familia.app.core.video.VideoPlayerSheet
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.video.VideoThumbnail
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.layout.onSizeChanged
import fr.familia.app.R
import fr.familia.app.feature.photothrow.ThrowButton
import fr.familia.app.feature.photothrow.countsThrowTouches
import fr.familia.app.feature.photothrow.rememberThrowSecret
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PhotoTurns
import fr.familia.app.core.photo.ZoomablePhoto
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.feed.FeedSocial
import fr.familia.app.feature.feed.FeedSocialBar
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.LocalFeedDetailDark
import fr.familia.app.feature.feed.LocalFeedMember
import fr.familia.app.feature.whoisit.FacePhoto
import fr.familia.app.feature.whoisit.FacePhotoSource
import fr.familia.app.feature.whoisit.WhoIsItMark
import fr.familia.app.feature.whoisit.WhoIsItNamedFace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * A photo of an album, the whole screen on black (spec Albums v2, « Photo en plein écran » and
 * « Parcourir l'album », maquette écran 5): ✕ on the left, « 3 / 14 » on the right, the photo the
 * whole width. A swipe goes to the next or the previous photo of the album, never round; the
 * chevrons ‹ › of 56 dp do the same for who does not swipe. Pinch or double touch to zoom; a zoomed
 * photo moves instead of changing. A swipe down closes. Under it, who added it and when, then
 * « ♡ J'aime » and who reacted, the very ones of the gazette on the same thread
 * (gazetteThreads): one J'aime per photo, wherever it is seen.
 *
 * [photos] are those loaded so far; [total] counts the whole album, and [onLoadMore] is asked for
 * the next page when the last photo loaded is near.
 */
@Composable
fun AlbumPhotoViewer(
    photos: List<IndexedPhoto>,
    start: Int,
    total: Int,
    onLoadMore: () -> Unit,
    onClose: () -> Unit,
    /** The J'aime of the gazette; null without Firebase (previews): no bar. */
    social: FeedSocialEnv? = null,
    /** A member of the family, for « Qui a réagi ». */
    memberOf: (String) -> Member? = { null },
    /** What I may do with each photo: the ⋯ shows only what is allowed (spec Albums v2, Droits). */
    rights: (IndexedPhoto) -> AlbumPhotoRights = { AlbumPhotoRights.None },
    /** ⋯ « Ranger cette photo »: the sheet « Déplacer ». */
    onMove: (IndexedPhoto) -> Unit = {},
    /** ⋯ « Supprimer »: the confirmation first. */
    onDelete: (IndexedPhoto) -> Unit = {},
    /** ⋯ « Mettre en couverture » (récit 136); null: not mine to change. */
    onSetCover: ((IndexedPhoto) -> Unit)? = null,
    /** The photo chosen as cover, which is not offered again. */
    coverKey: String? = null,
    /** « Ajouter des grimaces » (l'admin, 20/12): « Publier » on a copy; null: not offered. Never a video. */
    onGrimaces: ((IndexedPhoto) -> Unit)? = null,
    /** The named faces of a « Qui est-ce ? » (30/12): « Voir les noms ». Empty for any other photo. */
    facesOf: (IndexedPhoto) -> Flow<List<WhoIsItNamedFace>> = { flowOf(emptyList()) },
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, (photos.size - 1).coerceAtLeast(0))) { photos.size }
        val scope = rememberCoroutineScope()
        val page = pager.currentPage
        LaunchedEffect(page, photos.size) { if (page >= photos.size - 3) onLoadMore() }
        // Swipe down to close: the photo follows the finger, and goes back if it was not far enough.
        var pulled by remember { mutableFloatStateOf(0f) }
        val closeAt = with(LocalDensity.current) { 120.dp.toPx() }
        val photo = photos.getOrNull(page)
        var commenting by rememberSaveable { mutableStateOf<String?>(null) }
        var playing by rememberSaveable { mutableStateOf<String?>(null) }
        val turns = remember { PhotoTurns() }
        // Lancer une photo (PRODUIT-10): 5 quick touches show « ✨ Lancer », hidden otherwise.
        val secret = rememberThrowSecret()
        // « Voir les noms » stays on from one photo to the next, the face touched does not.
        var namesShown by rememberSaveable { mutableStateOf(false) }
        var face by rememberSaveable(photo?.key) { mutableStateOf<Int?>(null) }
        val faces by remember(photo?.key) { photo?.let(facesOf) ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
        val stillUnknown = stringResource(R.string.who_is_it_face_still_unknown)
        var footHeight by remember { mutableStateOf(0.dp) }
        val density = LocalDensity.current
        Box(
            Modifier
                .fillMaxSize()
                .background(Fam.PhotoShade)
                .countsThrowTouches(secret)
                .draggable(
                    state = rememberDraggableState { delta -> pulled = (pulled + delta).coerceAtLeast(0f) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { if (pulled > closeAt) onClose() else pulled = 0f },
                ),
        ) {
            HorizontalPager(
                pager,
                Modifier.fillMaxSize().graphicsLayer { translationY = pulled },
                key = { photos[it].key },
                // The photo before and the one after load too (spec, Performance n° 4).
                beyondViewportPageCount = 1,
            ) { index ->
                val shown = photos[index]
                if (shown.isVideo) {
                    // A video (récit 120): its thumbnail with ▶, touched it plays with its sound.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        VideoThumbnail(shown.thumbPath, { playing = shown.path }, Modifier.fillMaxWidth().aspectRatio(1f), shown.videoMs)
                    }
                } else if (namesShown && index == page && faces.isNotEmpty()) {
                    FacePhoto(
                        FacePhotoSource.Stored(shown.path),
                        faces.map { WhoIsItMark(it.face, it.name.name.ifBlank { stillUnknown }) },
                        onMark = { touched -> face = touched.takeIf { it != face } },
                        selected = face,
                        fullScreen = true,
                    )
                } else {
                    ZoomablePhoto(
                        shown.path,
                        elidedStringResource(R.string.album_photo_by, shown.authorName),
                        // A video looked at downloads nothing here: the photos beside it need not wait.
                        load = turns.mayLoad(shown.path, photos.getOrNull(pager.currentPage)?.takeUnless { it.isVideo }?.path),
                        onSettled = { turns.settle(shown.path) },
                    )
                }
            }
            playing?.let { path -> VideoPlayerSheet(path, onClose = { playing = null }) }
            ViewerButton(
                onClick = onClose,
                label = stringResource(R.string.photo_viewer_close),
                modifier = Modifier.align(Alignment.TopStart),
                icon = Icons.Outlined.Close,
            )
            val allowed = photo?.let(rights) ?: AlbumPhotoRights.None
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(top = 8.dp, end = 8.dp),
            ) {
                Text(
                    "${page + 1} / ${maxOf(total, photos.size)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Fam.OnDark,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(FamRadius.SmallShape)
                        .background(Fam.PhotoShade.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
                if (photo != null && !photo.isVideo && onGrimaces != null) {
                    // « Ajouter des grimaces » (l'admin, 20/12): the photo of the album is never changed, a copy goes to « Publier ».
                    ViewerButton(
                        onClick = { onGrimaces(photo) },
                        label = stringResource(R.string.album_grimaces_add),
                        modifier = Modifier,
                        painter = painterResource(R.drawable.ic_grimaces),
                        insets = false,
                    )
                }
                val cover = onSetCover?.takeIf { photo != null && photo.key != coverKey }
                if (photo != null && (allowed.any || cover != null)) {
                    PhotoMenu(allowed, onMove = { onMove(photo) }, onDelete = { onDelete(photo) }, onCover = cover?.let { { it(photo) } })
                }
            }
            // The chevrons: the visible twin of the swipe, never past the first nor the last.
            if (page > 0) {
                ViewerButton(
                    onClick = { scope.launch { pager.animateScrollToPage(page - 1) } },
                    label = stringResource(R.string.album_photo_previous),
                    modifier = Modifier.align(Alignment.CenterStart),
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                )
            }
            if (page < photos.size - 1) {
                ViewerButton(
                    onClick = { scope.launch { pager.animateScrollToPage(page + 1) } },
                    label = stringResource(R.string.album_photo_next),
                    modifier = Modifier.align(Alignment.CenterEnd),
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                )
            }
            if (photo != null) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // Dark enough for white text on any photo (contrast 4.5:1).
                        .background(Fam.PhotoShade.copy(alpha = 0.75f))
                        .onSizeChanged { footHeight = with(density) { it.height.toDp() } }
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row {
                        Text(photo.authorName, color = Fam.OnDark, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyLarge)
                        photo.shotAt?.let {
                            Spacer(Modifier.size(8.dp))
                            Text(frenchDate(it, "d MMMM yyyy"), color = Fam.OnDark, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (faces.isNotEmpty()) {
                        if (namesShown) {
                            Text(
                                face?.let { faces.getOrNull(it) }?.let { it.name.name.ifBlank { stillUnknown } } ?: stringResource(R.string.who_is_it_names_touch),
                                color = Fam.OnDark,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        FootButton(stringResource(if (namesShown) R.string.who_is_it_names_hide else R.string.who_is_it_names_show)) {
                            namesShown = !namesShown
                            face = null
                        }
                    }
                    if (social != null && photo.threadId.isNotEmpty()) {
                        CompositionLocalProvider(LocalFeedMember provides memberOf, LocalFeedDetailDark provides true) {
                            FeedSocialBar(FeedSocial(photo.threadId, commentable = false, dark = true), social, onOpen = null, inViewer = true)
                        }
                        // « 💬 3 commentaires »: those of its publication, or its own (spec, photo par photo).
                        PhotoCommentsButton(photo.threadId, social) { commenting = photo.threadId }
                    }
                }
            }
            // Above the author and the J'aime, which the safe area already holds.
            ThrowButton(secret, photo?.takeUnless { it.isVideo }?.path, above = if (photo != null) footHeight else 0.dp)
            val thread = commenting
            if (social != null && thread != null) {
                AlbumCommentsSheet(listOf(CommentThread(thread)), social, onClose = { commenting = null })
            }
        }
    }
}

/** « 💬 3 commentaires » under the J'aime, white on the dark veil: a touch opens them in a sheet. */
@Composable
private fun PhotoCommentsButton(threadId: String, social: FeedSocialEnv, onClick: () -> Unit) {
    val flow = remember(threadId, social.threads) { social.threads.observe(threadId).catch { emit(GazetteThread()) } }
    val thread by flow.collectAsStateWithLifecycle(initialValue = GazetteThread())
    val count = thread.commentCount
    FootButton("💬 " + if (count > 0) pluralStringResource(R.plurals.album_photo_comments, count, count) else stringResource(R.string.album_photo_comment), onClick)
}

/** A line of the foot to touch, 56 dp, white on the dark veil. */
@Composable
private fun FootButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Fam.OnDark,
        fontWeight = FontWeight.ExtraBold,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.Circle)
            .clickable(role = Role.Button, onClick = onClick)
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** ⋯ of a photo: « Mettre en couverture », « Ranger cette photo », « Supprimer », each only for who may. */
@Composable
private fun PhotoMenu(allowed: AlbumPhotoRights, onMove: () -> Unit, onDelete: () -> Unit, onCover: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            colors = IconButtonDefaults.iconButtonColors(containerColor = Fam.PhotoShade.copy(alpha = 0.55f), contentColor = Fam.OnDark),
            modifier = Modifier.size(56.dp).clip(CircleShape),
        ) { Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.album_photo_more)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            onCover?.let {
                DropdownMenuItem(
                    text = { Text("🖼 " + stringResource(R.string.album_cover_set)) },
                    onClick = {
                        open = false
                        it()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            if (allowed.move) {
                DropdownMenuItem(
                    text = { Text("📁 " + stringResource(R.string.album_photo_move)) },
                    onClick = {
                        open = false
                        onMove()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            if (allowed.remove) {
                DropdownMenuItem(
                    text = { Text("🗑 " + stringResource(R.string.album_photo_delete), color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        open = false
                        onDelete()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        }
    }
}

/**
 * A round button of 56 dp, white on a dark veil, so it reads on any photo: an [icon], or a drawing
 * ([painter], the grimaces); [insets] false inside a row that already keeps clear of the bars.
 */
@Composable
private fun ViewerButton(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier,
    icon: ImageVector? = null,
    painter: Painter? = null,
    insets: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(containerColor = Fam.PhotoShade.copy(alpha = 0.55f), contentColor = Fam.OnDark),
        modifier = modifier
            .then(if (insets) Modifier.safeDrawingPadding().padding(8.dp) else Modifier.padding(end = 8.dp))
            .size(56.dp)
            .clip(CircleShape),
    ) {
        if (painter != null) {
            Image(painter, contentDescription = label, modifier = Modifier.size(32.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = label)
        }
    }
}
