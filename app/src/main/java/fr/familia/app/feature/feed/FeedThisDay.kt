package fr.familia.app.feature.feed

import android.content.Context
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.R
import fr.familia.app.core.data.ThisDayRepository
import fr.familia.app.core.model.ThisDay
import fr.familia.app.core.photo.PhotoZoom
import fr.familia.app.core.photo.Zoomable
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
        val app = LocalContext.current.applicationContext
        val prefs = remember(app) { ThisDayPreferences(app) }
        var open by rememberSaveable { mutableStateOf(prefs.eventsOpen) }
        var big by rememberSaveable { mutableStateOf(false) }
        ThisDayTicket(
            day = day,
            eventsOpen = open,
            onEvents = { open = !open; prefs.eventsOpen = open },
            onImage = { big = true },
        )
        if (big) ThisDayViewer(day, onClose = { big = false })
    }
}

/** « Ce jour-là » unfolded or not, kept on this phone (spec §1: folded by default). */
class ThisDayPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("familia", Context.MODE_PRIVATE)
    var eventsOpen: Boolean
        get() = prefs.getBoolean(KEY, false)
        set(value) = prefs.edit { putBoolean(KEY, value) }

    private companion object {
        const val KEY = "thisDayEventsOpen"
    }
}

private val CardCream = Color(0xE6FFFAF2)
private val Ink = Color(0xFF1E1B18)
private val Soft = Color(0xFF5B524A)
private val Line = Color(0xFFEFE7DB)
private val Year = Color(0xFF7A4B1E)
private val BandTop = Color(0xFF2E4A57)
private val BandBottom = Color(0xFF4F7385)
private val Sticker = Color(0xFFF1BF00)
private val StickerInk = Color(0xFF3B2412)

/** « MERCREDI 2 DÉC. » */
internal fun stickerDate(day: LocalDate): String =
    DateTimeFormatter.ofPattern("EEEE d MMM", Locale.FRENCH).format(day).uppercase(Locale.FRENCH)

/** « Photo : Jean Exemple · CC BY-SA 4.0 · Wikimedia Commons », what is known of it. */
@Composable
internal fun thisDayCredit(day: ThisDay): String =
    listOfNotNull(day.author?.let { stringResource(R.string.this_day_photo_by, it) }, day.license, stringResource(R.string.this_day_commons))
        .joinToString(" · ")

/**
 * The ticket, like the défi of the month (spec §5 et §7): the night blue band with its dated yellow
 * sticker, then the cream part: the image 16:10 (centred and cut, whole in the viewer), its
 * caption on 2 lines, its credit always shown, and « 📜 Ce jour-là » that folds. Stateless.
 */
@Composable
fun ThisDayTicket(day: ThisDay, eventsOpen: Boolean, onEvents: () -> Unit, onImage: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardCream),
    ) {
        ThisDayBand(day.day)
        var failed by remember(day.imageUrl) { mutableStateOf(false) }
        if (day.imageUrl != null && !failed) {
            val open = stringResource(R.string.feed_photo_open)
            AsyncImage(
                model = day.imageUrl,
                contentDescription = day.caption,
                contentScale = ContentScale.Crop,
                onState = { if (it is AsyncImagePainter.State.Error) failed = true },
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Line)
                    .clickable(onClickLabel = open, onClick = onImage),
            )
            day.caption?.let {
                Text(
                    it,
                    color = Ink,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
                )
            }
            Text(
                thisDayCredit(day),
                color = Soft,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            )
        }
        if (day.events.isNotEmpty()) ThisDayEvents(day, eventsOpen, onEvents)
    }
}

@Composable
private fun ThisDayBand(day: LocalDate) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 78.dp)
            .background(Brush.linearGradient(listOf(BandTop, BandBottom))),
    ) {
        Text(
            stickerDate(day),
            color = StickerInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.4.sp,
            modifier = Modifier
                .padding(start = 14.dp, top = 12.dp)
                .rotate(-2f)
                .clip(RoundedCornerShape(5.dp))
                .background(Sticker)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
        Text(
            "🖼️",
            fontSize = 38.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 6.dp).clearAndSetSemantics { },
        )
        Text(
            stringResource(R.string.this_day_title),
            color = Color.White,
            style = TextStyle(
                fontFamily = titleFontFamily,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(Color.Black.copy(alpha = 0.33f), Offset(0f, 1f), 3f),
            ),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 72.dp, top = 34.dp, bottom = 14.dp)
                .semantics { heading() },
        )
    }
    Spacer(Modifier.size(12.dp))
}

/** « 📜 Ce jour-là · 3 » folded, its three years once unfolded, and their source. */
@Composable
private fun ThisDayEvents(day: ThisDay, open: Boolean, onToggle: () -> Unit) {
    HorizontalDivider(color = Line)
    val state = stringResource(if (open) R.string.this_day_unfolded else R.string.this_day_folded)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onToggle)
            .semantics { role = Role.Button; stateDescription = state }
            .padding(horizontal = 14.dp),
    ) {
        Text(
            if (open) stringResource(R.string.this_day_events) else stringResource(R.string.this_day_events_count, day.events.size),
            color = Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
        )
        Icon(if (open) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Ink)
    }
    if (open) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 4.dp)) {
            day.events.forEach { e ->
                Row(Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(e.year.toString(), color = Year, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 40.dp))
                    Text(e.text, color = Ink, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(
            stringResource(R.string.this_day_events_source),
            color = Soft,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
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
                .background(Color.Black)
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
                            .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black))
                            .safeDrawingPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 60.dp, bottom = 20.dp),
                    ) {
                        day.caption?.let { Text(it, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 6.dp)) }
                        day.author?.let { Text(stringResource(R.string.this_day_photo_by, it), color = Color(0xFFCFC8BD), fontSize = 14.sp, lineHeight = 18.sp) }
                        Text(
                            listOfNotNull(day.license?.let { stringResource(R.string.this_day_license, it) }, stringResource(R.string.this_day_commons)).joinToString(" · "),
                            color = Color(0xFFCFC8BD),
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                        )
                        day.pageUrl?.let { page ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .heightIn(min = 56.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, Color.White.copy(alpha = 0.53f), CircleShape)
                                    .clickable(role = Role.Button) { runCatching { uri.openUri(page) } }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                            ) {
                                Text(stringResource(R.string.this_day_open_commons), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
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
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White)
        }
    }
}
