package fr.familia.app.feature.feed

import fr.familia.app.core.theme.Fam
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import fr.familia.app.R
import fr.familia.app.core.data.ThisDayRepository
import fr.familia.app.core.model.ThisDay
import fr.familia.app.core.photo.PhotoZoom
import fr.familia.app.core.photo.Zoomable
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.isLargeText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * « L'image du jour » et « Ce jour-là » (récit 139, maquette figée image-du-jour-FIGE-v1): one card
 * a day, read only, from thisDay/{today}. No day written by the server: no card (never the day
 * before). Dated the start of its day, so the cards of the family of that day come first.
 */
class ThisDayFeedSource(private val repository: ThisDayRepository, private val today: LocalDate) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        repository.observe(today).catch { emit(null) }.map { day -> listOfNotNull(day?.let(::ThisDayFeedCard)) }
}

class ThisDayFeedCard(val day: ThisDay) : FeedCard {
    override val key: String = "thisDay:${day.day}"
    override val at: Instant = day.day.atStartOfDay(ZoneId.of("Europe/Paris")).toInstant()
    override val authorId: String? = null

    @Composable
    override fun Content(context: FeedContext) {
        // Folded each time the app opens and each new day, never kept on the phone (trial of 4 December).
        var open by rememberSaveable(day.day) { mutableStateOf(false) }
        var big by rememberSaveable { mutableStateOf(false) }
        ThisDayTicket(
            day = day,
            eventsOpen = open,
            onEvents = { open = !open },
            onImage = { big = true },
        )
        if (big) ThisDayViewer(day, onClose = { big = false })
    }
}


/** « MERCREDI 2 DÉC. » */
internal fun stickerDate(day: LocalDate): String =
    DateTimeFormatter.ofPattern("EEEE d\u00A0MMM", Locale.FRENCH).format(day).uppercase(Locale.FRENCH)

/** « Photo : Jean Exemple · CC BY-SA 4.0 · Wikimedia Commons », what is known of it. */
@Composable
internal fun thisDayCredit(day: ThisDay): String =
    listOfNotNull(day.author?.let { stringResource(R.string.this_day_photo_by, it) }, day.license, stringResource(R.string.this_day_commons))
        .joinToString(" · ")

/**
 * The « ticket » v2 (spec-tuiles-gazette-v2 §4, §5, §6): the blue light band « L'image du jour » with
 * its yellow date, then the cream body: the image 16:10 rounded 16 (centred and cut, whole in the
 * viewer), its caption on 2 lines, its credit always shown; the foot « 📜 Ce jour-là · 3 › » folds
 * and unfolds the three years under it. Read only: no J'aime, no comment. Stateless.
 */
@Composable
fun ThisDayTicket(day: ThisDay, eventsOpen: Boolean, onEvents: () -> Unit, onImage: () -> Unit, modifier: Modifier = Modifier) {
    val hasImage = day.imageUrl != null
    GazetteTile(
        band = { GazetteLightBand(stringResource(R.string.this_day_title), gazetteDayLabel(day.day), "🖼️", GazetteBand.Auto) },
        onOpen = null,
        modifier = modifier,
        foot = if (day.events.isEmpty()) null else ({ ThisDayEvents(day, eventsOpen, onEvents) }),
    ) {
        // Retour d'essai du 10/12: the image of the day did not show and nothing said why. A refused or slow big size
        // is asked again at a smaller standard size of Wikimedia. Retour du 20/12 (HTTP 429): « too many requests » is
        // not about the size, so the same image is asked again later instead of three sizes at once, and only the
        // final failure goes to « Plantages ».
        var step by remember(day.imageUrl) { mutableStateOf(0) }
        var waits by remember(day.imageUrl) { mutableStateOf(0) }
        var attempt by remember(day.imageUrl) { mutableStateOf(0) }
        var waitMillis by remember(day.imageUrl) { mutableStateOf<Long?>(null) }
        var failed by remember(day.imageUrl) { mutableStateOf(false) }
        val context = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(day.imageUrl, waitMillis) {
            val wait = waitMillis ?: return@LaunchedEffect
            kotlinx.coroutines.delay(wait)
            waitMillis = null
            attempt++
        }
        if (hasImage) {
            val palette = LocalGazettePalette.current
            GazetteBody {
                if (!failed) {
                    val open = stringResource(R.string.feed_photo_open)
                    val url = thisDayImageAt(day.imageUrl, step)
                    // A new try is a new request (same address, same cache key): an error is never cached.
                    val request = remember(url, attempt) {
                        coil.request.ImageRequest.Builder(context).data(url).setParameter("essai", attempt, memoryCacheKey = null).build()
                    }
                    // A busy server can take minutes (ACC-112): the empty frame says that the image is coming.
                    var shown by remember(day.imageUrl) { mutableStateOf(false) }
                    var slow by remember(day.imageUrl) { mutableStateOf(false) }
                    LaunchedEffect(day.imageUrl) {
                        kotlinx.coroutines.delay(THIS_DAY_SLOW_MILLIS)
                        slow = true
                    }
                    Box(contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = request,
                        contentDescription = day.caption,
                        contentScale = ContentScale.Crop,
                        onState = {
                            if (it is AsyncImagePainter.State.Success) shown = true
                            if (it is AsyncImagePainter.State.Error && waitMillis == null) {
                                val reason = it.result.throwable
                                val http = reason as? coil.network.HttpException
                                val next = thisDayAfterError(
                                    code = http?.response?.code,
                                    retryAfterSeconds = http?.response?.header("Retry-After")?.trim()?.toLongOrNull(),
                                    waits = waits,
                                    step = step,
                                )
                                when (next) {
                                    is ThisDayRetry.Wait -> { waits++; waitMillis = next.millis }
                                    ThisDayRetry.Smaller -> step++
                                    ThisDayRetry.GiveUp -> {
                                        failed = true
                                        fr.familia.app.core.place.PhotoFailureLog.record(
                                            context, "image du jour ${THIS_DAY_WIDTHS[step.coerceAtMost(THIS_DAY_WIDTHS.lastIndex)]}px ${reason.javaClass.simpleName}: ${reason.message.orEmpty()}",
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                            .clip(FamGazetteShapes.Photo)
                            .background(palette.rule)
                            .clickable(onClickLabel = open, role = Role.Button, onClick = onImage),
                    )
                    if (slow && !shown) {
                        Text(
                            stringResource(R.string.this_day_slow),
                            color = palette.softText,
                            fontSize = FamSize.Text,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    }
                }
                day.caption?.let {
                    Text(
                        it,
                        color = palette.text,
                        fontSize = FamSize.Text,
                        lineHeight = 20.sp,
                        // 4 lines in large text: the story of the photo was cut at 200 % (AUDIT-25, GAZ-20).
                        maxLines = if (eventsOpen) Int.MAX_VALUE else if (isLargeText()) 4 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Text(thisDayCredit(day), color = palette.softText, fontSize = FamSize.Note, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** The widths asked in turn, all standard thumbnail steps of Wikimedia: the server's one (1 280), then smaller. */
internal val THIS_DAY_WIDTHS = listOf(1280, 960, 500)

/** What follows a failed try of the image of the day. */
internal sealed interface ThisDayRetry {
    /** Ask the same image again after [millis]. */
    data class Wait(val millis: Long) : ThisDayRetry
    /** Ask the next, smaller standard size now. */
    data object Smaller : ThisDayRetry
    /** No image today: the card keeps its caption and credit. */
    data object GiveUp : ThisDayRetry
}

/** After this long without the image, the frame says that it is coming. */
private const val THIS_DAY_SLOW_MILLIS = 4_000L

/** How many times a « too many requests » is waited out before giving up. */
internal const val THIS_DAY_MAX_WAITS = 2

/**
 * After an error of try [step]: a refusal for too many requests (429) or a busy server (503) is waited out, its
 * Retry-After respected (30 s then 60 s at least, 5 min at most), never answered by asking other sizes at once,
 * which only adds requests; any other error tries the next smaller size, then gives up.
 */
internal fun thisDayAfterError(code: Int?, retryAfterSeconds: Long?, waits: Int, step: Int): ThisDayRetry = when {
    code == 429 || code == 503 ->
        if (waits >= THIS_DAY_MAX_WAITS) ThisDayRetry.GiveUp
        else ThisDayRetry.Wait(maxOf(30_000L * (waits + 1), (retryAfterSeconds ?: 0L) * 1000L).coerceAtMost(300_000L))
    step + 1 < THIS_DAY_WIDTHS.size -> ThisDayRetry.Smaller
    else -> ThisDayRetry.GiveUp
}

/** The image at the width of try [step]: Commons makes any standard size from the address of another (« NNNpx- »). */
internal fun thisDayImageAt(url: String?, step: Int): String? {
    if (url == null) return null
    val width = THIS_DAY_WIDTHS[step.coerceIn(0, THIS_DAY_WIDTHS.lastIndex)]
    return if (url.contains("/thumb/")) url.replace(Regex("/\\d+px-([^/]+)$"), "/${width}px-$1") else url
}

/** The foot « 📜 Ce jour-là · 3 › », its three years under it once unfolded, and their source. */
@Composable
private fun ThisDayEvents(day: ThisDay, open: Boolean, onToggle: () -> Unit) {
    val palette = LocalGazettePalette.current
    val state = stringResource(if (open) R.string.this_day_unfolded else R.string.this_day_folded)
    GazetteActionFoot(
        if (open) stringResource(R.string.this_day_events) else pluralStringResource(R.plurals.this_day_events_count, day.events.size, day.events.size),
        onClick = onToggle,
        state = state,
        unfolded = open,
    )
    if (open) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp)) {
            day.events.forEach { e ->
                Row(Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(e.year.toString(), color = palette.link, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 40.dp))
                    Text(e.text, color = palette.text, fontSize = FamSize.Note, lineHeight = 19.sp)
                }
            }
        }
        Text(
            stringResource(R.string.this_day_events_source),
            color = palette.softText,
            fontSize = FamSize.Note,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
    }
}

/**
 * The image alone on black, the whole screen (spec §2): pinch or double touch to zoom up to 4 times,
 * « Taille normale » to come back, one touch shows or hides the buttons and the caption, a swipe
 * down or ✕ closes. Below: the caption, the author, the licence and « Voir sur Wikimedia Commons ↗ ».
 * No « Enregistrer » (arbitrage design du 03/12).
 */
@Composable
fun ThisDayViewer(day: ThisDay, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val zoom = remember { PhotoZoom() }
        var chrome by rememberSaveable { mutableStateOf(true) }
        var pulled by remember { mutableFloatStateOf(0f) }
        val uri = LocalUriHandler.current
        Box(
            Modifier
                .fillMaxSize()
                .background(Fam.PhotoShade)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (pulled > 120.dp.toPx()) onClose() else pulled = 0f },
                        onDragCancel = { pulled = 0f },
                    ) { change, amount ->
                        if (!zoom.zoomed) {
                            pulled = (pulled + amount).coerceAtLeast(0f)
                            change.consume()
                        }
                    }
                },
        ) {
            Zoomable(zoom, maxZoom = 4f, onTap = { chrome = !chrome }) { modifier ->
                AsyncImage(
                    model = day.imageUrl,
                    contentDescription = day.caption,
                    contentScale = ContentScale.Fit,
                    modifier = modifier,
                )
            }
            AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    RoundButton(Icons.Outlined.Close, stringResource(R.string.photo_viewer_close), onClose, Modifier.align(Alignment.TopStart))
                    if (zoom.zoomed) {
                        RoundButton(Icons.Outlined.ZoomOut, stringResource(R.string.this_day_normal_size), { zoom.reset() }, Modifier.align(Alignment.TopEnd))
                    }
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Fam.PhotoShade))
                            .safeDrawingPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 60.dp, bottom = 20.dp),
                    ) {
                        day.caption?.let { Text(it, color = Fam.OnDark, fontSize = FamSize.Text, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 6.dp)) }
                        day.author?.let { Text(stringResource(R.string.this_day_photo_by, it), color = Fam.NightSoft, fontSize = FamSize.Note, lineHeight = 18.sp) }
                        Text(
                            listOfNotNull(day.license?.let { stringResource(R.string.this_day_license, it) }, stringResource(R.string.this_day_commons)).joinToString(" · "),
                            color = Fam.NightSoft,
                            fontSize = FamSize.Note,
                            lineHeight = 18.sp,
                        )
                        day.pageUrl?.let { page ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .heightIn(min = 56.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, Fam.OnDark.copy(alpha = 0.53f), CircleShape)
                                    .clickable(role = Role.Button) { runCatching { uri.openUri(page) } }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                            ) {
                                Text(stringResource(R.string.this_day_open_commons), color = Fam.OnDark, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A round button of the viewer: drawn at 48 dp (maquette), touched on 56 dp (règle du projet). */
@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .safeDrawingPadding()
            .padding(10.dp)
            .size(56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Fam.Surface.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Fam.OnDark)
        }
    }
}
