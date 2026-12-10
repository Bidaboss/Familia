package fr.familia.app.feature.feed

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.mention.MentionText
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.model.canRemoveGazettePost
import fr.familia.app.core.photo.FullScreenPhotos
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.video.VideoPlayerSheet
import fr.familia.app.core.video.VideoThumbnail
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.model.MonthDefi
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/*
 * « Publication » et « Photos » de la gazette (récits 117 et 121, fiches C5, C6, M2, R4): what a
 * member published with « ＋ Publier », a word, up to 6 photos in a carousel « 1 / 3 », or both.
 * « ⋯ » opens « Ma publication »: « Modifier le texte » for its author, « Supprimer » for its author,
 * a responsible adult of its author and the admin principal, after a confirmation.
 */

/** The publications since [since], newest first, [limit] at most. */
fun postsForFeed(posts: List<GazettePost>, since: Instant, limit: Int): List<GazettePost> = posts
    .filter { it.createdAt?.isBefore(since) == false }
    .sortedByDescending { it.createdAt }
    .take(limit)

class PostFeedSource(
    private val posts: GazettePostRepository,
    /** The défi of the month, for « 🏆 Compter pour le défi » on my publications (récit 150). */
    private val defis: DefiRepository? = null,
    private val month: YearMonth = YearMonth.now(PARIS),
) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val list = posts.observeSince(window.since, window.limit)
        val defi = defis?.observeDefi(month)?.catch { emit(null) }?.onStart { emit(null) } ?: flowOf(null)
        return combine(list, defi) { all, monthDefi ->
            postsForFeed(all, window.since, window.limit).map { PostFeedCard(it, posts, monthDefi) }
        }
    }
}

/**
 * « 🏆 Compter pour le défi » (récit 150): a publication of mine made during the défi in progress,
 * not linked to it, can be linked after the fact, by hand only (never by itself).
 */
fun canCountForDefi(post: GazettePost, defi: MonthDefi?): Boolean {
    if (defi == null || defi.ended || post.defi != null) return false
    val made = post.createdAt ?: return false
    return YearMonth.from(made.atZone(PARIS)) == defi.month
}

private val PARIS: ZoneId = ZoneId.of("Europe/Paris")

class PostFeedCard(
    val post: GazettePost,
    private val posts: GazettePostRepository?,
    /** The défi in progress, if any: « 🏆 Compter pour le défi » in « Ma publication ». */
    private val defi: MonthDefi? = null,
) : FeedCard {
    override val key: String = "post:${post.id}"
    override val at: Instant = post.createdAt ?: Instant.EPOCH
    override val authorId: String = post.authorId

    /** Photos lie on black in their detail (brief §3), a word on the background of the theme. */
    override val social: FeedSocial = FeedSocial(
        gazetteThreadId(key),
        title = if (post.photoIds.isEmpty() && post.videoIds.isEmpty()) R.string.feed_detail_post else R.string.feed_detail_photos,
        dark = post.photoIds.isNotEmpty() || post.videoIds.isNotEmpty(),
    )

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val canEdit = !context.readOnly && post.authorId == context.me.id
        val canRemove = !context.readOnly && posts != null && canRemoveGazettePost(post, context.me, context.family)
        var menu by remember(post.id) { mutableStateOf(false) }
        var removing by remember(post.id) { mutableStateOf(false) }
        // The scope of the card, not of a dialog: closing the dialog never stops the removal.
        val scope = rememberCoroutineScope()
        val toast = LocalContext.current
        val stopFailed = stringResource(R.string.gazette_post_place_stop_failed)
        // « Arrêter »: the point goes at once, the town stays (« était à Clairval »).
        val stopSharing: (String) -> Unit = { label ->
            scope.launch {
                try {
                    withTimeoutOrNull(4_000) { posts?.stopSharing(post.id, label) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Toast.makeText(toast, stopFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
        val dark = LocalFeedDetailDark.current
        val countFailed = stringResource(R.string.gazette_post_count_defi_failed)
        // « 🏆 Compter pour le défi » (récit 150): only its author, only during the défi, once.
        val countForDefi: (() -> Unit)? = if (canEdit && posts != null && canCountForDefi(post, defi)) {
            {
                val month = defi?.month?.toString()
                scope.launch {
                    try {
                        withTimeoutOrNull(4_000) { posts.edit(post.id, post.text, post.mentionIds, month) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        Toast.makeText(toast, countFailed, Toast.LENGTH_LONG).show()
                    }
                }
            }
        } else {
            null
        }
        val onMenu: (() -> Unit)? = if (canEdit || canRemove) ({ menu = true }) else null
        if (!dark) {
            // The « ticket » v2 (spec-tuiles-gazette-v2, 04/12): the terracotta band, the photos full width, the text in serif.
            val author = context.member(post.authorId)
            val hasBody = post.text.isNotBlank() || post.videoIds.isNotEmpty() || post.place != null
            GazetteMemberTicket(
                member = author,
                name = author?.firstName ?: post.authorName,
                subtitle = postSubtitle(post),
                emoji = postEmoji(post),
                onOpen = LocalFeedCardDetail.current,
                onMenu = onMenu,
                top = if (post.photoIds.isNotEmpty()) ({ GazetteMosaic(post.photoIds.map(post::photoPath)) }) else null,
                content = if (!hasBody) null else ({
                    if (post.videoIds.isNotEmpty()) PostVideos(post)
                    if (post.text.isNotBlank()) {
                        MentionText(post.text, post.mentionIds, style = GazettePostStyle, maxLines = if (LocalFeedCardDetail.current == null) Int.MAX_VALUE else 6)
                    }
                    post.place?.let { place -> PostPlaceLine(post, place, canStop = canRemove, onStop = { label -> stopSharing(label) }) }
                }),
            )
        } else {
        FeedCardShell(
            tag = postTag(post),
            tone = FeedTone.Green,
            onOpen = LocalFeedCardDetail.current,
            // On the black of the detail the photo comes first, then who (prototype, fiche D1).
            header = if (dark) null else ({ PostHeader(post, context, onMenu = if (canEdit || canRemove) ({ menu = true }) else null) }),
        ) {
            if (post.photoIds.isNotEmpty()) FeedPhotos(post.photoIds.map(post::photoPath))
            if (post.videoIds.isNotEmpty()) PostVideos(post)
            if (dark) PostHeader(post, context, onMenu = if (canEdit || canRemove) ({ menu = true }) else null)
            if (post.text.isNotBlank()) {
                MentionText(post.text, post.mentionIds, style = MaterialTheme.typography.bodyLarge, maxLines = if (LocalFeedCardDetail.current == null) Int.MAX_VALUE else 6)
            }
            post.place?.let { place -> PostPlaceLine(post, place, canStop = canRemove, onStop = { label -> stopSharing(label) }) }
        }
        }
        if (menu) {
            PostMenu(
                mine = post.authorId == context.me.id,
                onEdit = if (canEdit) ({ menu = false; navigation.onEditPost(post.id) }) else null,
                onCountForDefi = countForDefi?.let { count -> ({ menu = false; count() }) },
                onRemove = if (canRemove) ({ menu = false; removing = true }) else null,
                onDismiss = { menu = false },
            )
        }
        val failed = stringResource(R.string.gazette_post_remove_failed)
        if (removing && posts != null) {
            RemoveDialog(
                onConfirm = {
                    removing = false
                    scope.launch {
                        try {
                            // Offline, the removal is kept on the phone and goes later.
                            withTimeoutOrNull(4_000) { posts.remove(post.id) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            Toast.makeText(toast, failed, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onClose = { removing = false },
            )
        }
    }
}

/** The type of a publication: « Défi » when shared for the défi of the month, « Photos » with photos, « Où je suis » with a place, else « Publication ». */
fun postTag(post: GazettePost): FeedTag = when {
    post.defi != null -> FeedTag.Defi
    post.photoIds.isNotEmpty() || post.videoIds.isNotEmpty() -> FeedTag.Photos
    post.place != null -> FeedTag.Place
    else -> FeedTag.Post
}

/** « Supprimer cette publication ? »: the photos, the J'aime and the comments go with it (récit 121). */
@Composable
private fun RemoveDialog(onConfirm: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.gazette_post_remove_title)) },
        text = { Text(stringResource(R.string.gazette_post_remove_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.gazette_post_remove_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** « (A) **Alix** a publié 3 photos   ⋯ » then « 📷 8 h 12 · modifié ». */
@Composable
private fun PostHeader(post: GazettePost, context: FeedContext, onMenu: (() -> Unit)?) {
    val author = context.member(post.authorId)
    val name = author?.firstName ?: post.authorName
    val what = postWhat(post)
    val time = formatTime((post.createdAt ?: Instant.now()).atZone(FAMILY_ZONE).toLocalTime())
    val edited = stringResource(R.string.gazette_post_edited)
    val pending = stringResource(R.string.gazette_post_pending)
    val emoji = when {
        post.photoIds.isNotEmpty() -> "📷"
        post.videoIds.isNotEmpty() -> "🎬"
        post.text.isBlank() && post.place != null -> "📍"
        else -> "✏️"
    }
    FeedHeader(
        member = author,
        name = name,
        action = what,
        emoji = emoji,
        time = listOfNotNull(time, edited.takeIf { post.isEdited }, pending.takeIf { post.pending }).joinToString(" · "),
        trailing = onMenu?.let { menu ->
            {
                IconButton(onClick = menu, modifier = Modifier.size(56.dp)) {
                    Text("⋯", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                }
            }
        },
    )
}

/** « a publié 3 photos », « a publié un mot »… */
@Composable
private fun postWhat(post: GazettePost): String = when {
    post.photoIds.isEmpty() && post.videoIds.isNotEmpty() -> pluralStringResource(R.plurals.gazette_post_published_videos, post.videoIds.size, post.videoIds.size)
    post.photoIds.isEmpty() && post.text.isBlank() && post.place != null -> stringResource(R.string.gazette_post_published_place)
    post.photoIds.isEmpty() -> stringResource(R.string.gazette_post_published_word)
    else -> pluralStringResource(R.plurals.gazette_post_published_photos, post.photoIds.size, post.photoIds.size)
}

/** Under the name in the band: « a publié un mot · 8 h 12 · modifié ». */
@Composable
private fun postSubtitle(post: GazettePost): String {
    val time = formatTime((post.createdAt ?: Instant.now()).atZone(FAMILY_ZONE).toLocalTime())
    val edited = stringResource(R.string.gazette_post_edited)
    val pending = stringResource(R.string.gazette_post_pending)
    return listOfNotNull(postWhat(post), time, edited.takeIf { post.isEdited }, pending.takeIf { post.pending }).joinToString(" · ")
}

/** The emoji of the band (spec §3): ✍️ a word, 📷 photos, 🎬 videos, 📍 a place. */
private fun postEmoji(post: GazettePost): String = when {
    post.photoIds.isNotEmpty() -> "📷"
    post.videoIds.isNotEmpty() -> "🎬"
    post.text.isBlank() && post.place != null -> "📍"
    else -> "✍️"
}

/**
 * « 📍 Annecy · encore 1 h 10   Arrêter » while the position is shared (fiche R2), a touch opening it
 * on a map; then « Partage terminé · était à Annecy » (fiche R3). The time left moves every minute.
 */
@Composable
private fun PostPlaceLine(post: GazettePost, place: PostPlace, canStop: Boolean, onStop: (String) -> Unit) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(post.id, post.shareEndsAt) {
        while (true) {
            now = Instant.now()
            delay(30_000)
        }
    }
    val ends = post.shareEndsAt
    val sharing = ends != null && ends.isAfter(now)
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val lat = place.lat
        val lng = place.lng
        val openLabel = stringResource(R.string.gazette_post_place_open, place.label)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clip(FamRadius.CardShape)
                .then(
                    if (sharing && lat != null && lng != null) {
                        Modifier.clickable(onClickLabel = openLabel) { openOnMap(context, lat, lng, place.label) }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Text("📍", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Column {
                if (ends != null && sharing) {
                    Text(place.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.gazette_post_place_live, timeLeft(Duration.between(now, ends))),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        stringResource(R.string.gazette_post_place_ended, place.label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (sharing && canStop) {
            OutlinedButton(onClick = { onStop(place.label) }, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.gazette_post_place_stop))
            }
        }
    }
}

/** « 1 h 10 », « 45 min », « 1 min »: what is left of the 2 h. */
internal fun timeLeft(left: Duration): String {
    val minutes = ((left.toMillis() + 59_999) / 60_000).coerceAtLeast(1)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0L -> "$rest min"
        rest == 0L -> "$hours h"
        else -> "$hours h ${rest.toString().padStart(2, '0')}"
    }
}

/**
 * The videos of a publication (récit 120): each one its thumbnail with a round ▶, edge to edge; a
 * touch opens it on black, the whole screen, and only then it plays. One at a time.
 */
@Composable
private fun PostVideos(post: GazettePost) {
    var playing by rememberSaveable(post.id) { mutableStateOf<String?>(null) }
    Column(Modifier.feedEdgeToEdge().fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        post.videoIds.forEach { videoId ->
            VideoThumbnail(
                thumbnailPath = post.thumbnailPath(videoId),
                onPlay = { playing = videoId },
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
        }
    }
    playing?.let { videoId -> VideoPlayerSheet(post.videoPath(videoId), onClose = { playing = null }) }
}

/** The place in the map app of the phone, with its name. */
private fun openOnMap(context: Context, lat: Double, lng: Double, label: String) {
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No map app: the line still says where.
    }
}

/**
 * The photos one by one, edge to edge, « 1 / 3 » in a dark pill in the corner (fiche C5). On the
 * black of the detail (fiche D1, retour du 26/11): each photo whole, never cut (Fit), round white
 * arrows of 56 dp on the edges and dots under it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FeedPhotos(paths: List<String>) {
    val pager = rememberPagerState { paths.size }
    val dark = LocalFeedDetailDark.current
    // In the gazette, several photos are a mosaic of 2 to 4 tiles, no carousel to swipe (l'admin,
    // 30/11): a touch opens the publication, where they show large.
    if (!dark && mosaicLayout(paths.size) != null) {
        // The mosaic becomes the large photo of the detail: it morphs (récit de la carte qui grandit).
        FeedMosaic(paths, Modifier.feedSharedPhoto(morph = true))
        return
    }
    val scope = rememberCoroutineScope()
    val count = paths.size
    // A touch on a photo of the detail shows it alone, the whole screen, to zoom (retour du 29/11).
    var fullScreen by rememberSaveable { mutableStateOf<Int?>(null) }
    fullScreen?.let { FullScreenPhotos(paths, it, onClose = { fullScreen = null }) }
    val openLabel = stringResource(R.string.feed_photo_open)
    Column(Modifier.feedEdgeToEdge().fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Edge to edge in the card (prototype: 366 × 200 dp in a card of 368); square on the black.
        // The same photo in the gazette and in the detail slides to its place; a mosaic morphs.
        Box(Modifier.feedSharedPhoto(morph = mosaicLayout(count) != null).fillMaxWidth().aspectRatio(if (dark) 1f else 366f / 200f).then(if (dark) Modifier.background(Color.Black) else Modifier)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                StorageImage(
                    paths[page],
                    stringResource(R.string.gazette_post_photo, page + 1, count),
                    Modifier.fillMaxSize().then(if (dark) Modifier.clickable(onClickLabel = openLabel) { fullScreen = page } else Modifier),
                    contentScale = if (dark) ContentScale.Fit else ContentScale.Crop,
                    showLoading = if (dark) true else null,
                )
            }
            if (dark && count > 1) {
                if (pager.currentPage > 0) {
                    PhotoArrow("‹", stringResource(R.string.gazette_post_photo_previous), Modifier.align(Alignment.CenterStart)) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                    }
                }
                if (pager.currentPage < count - 1) {
                    PhotoArrow("›", stringResource(R.string.gazette_post_photo_next), Modifier.align(Alignment.CenterEnd)) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    }
                }
            }
            if (count > 1) {
                Text(
                    "${pager.currentPage + 1} / $count",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(FamRadius.SmallShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        if (dark && count > 1) {
            // The strip of thumbnails of the publication (spec-mosaique-v1): a touch shows that photo.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                items(count) { index ->
                    val on = index == pager.currentPage
                    StorageImage(
                        paths[index],
                        stringResource(R.string.gazette_post_photo, index + 1, count),
                        Modifier
                            .size(64.dp)
                            .clip(FamRadius.SmallShape)
                            .then(if (on) Modifier.border(2.dp, Color.White, FamRadius.SmallShape) else Modifier)
                            .clickable { scope.launch { pager.animateScrollToPage(index) } },
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}


/** A round white arrow of 56 dp on the edge of a photo of the detail. */
@Composable
private fun PhotoArrow(arrow: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(8.dp)
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f))
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label; role = Role.Button },
    ) {
        Text(arrow, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Fam.Ink)
    }
}

/** « Ma publication » (fiche C6): « ✏️ Modifier le texte », « 🗑 Supprimer ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostMenu(
    mine: Boolean,
    onEdit: (() -> Unit)?,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
    onCountForDefi: (() -> Unit)? = null,
) {
    // White and dark ink whatever the screen behind: on the black detail of a photo the colors of the
    // theme are light, and « Modifier le texte » was pale on white (l'admin, 06/12).
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, contentColor = Fam.Ink) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (mine) R.string.gazette_post_menu_mine else R.string.gazette_post_menu_other),
                style = MaterialTheme.typography.titleLarge,
                color = Fam.Ink,
                modifier = Modifier.semantics { heading() },
            )
            onEdit?.let {
                OutlinedButton(
                    onClick = it,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Fam.Ink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.gazette_post_menu_edit))
                }
            }
            onCountForDefi?.let {
                OutlinedButton(
                    onClick = it,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Fam.Ink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.gazette_post_menu_count_defi))
                }
            }
            onRemove?.let {
                OutlinedButton(
                    onClick = it,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Fam.Ink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.gazette_post_menu_remove), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
