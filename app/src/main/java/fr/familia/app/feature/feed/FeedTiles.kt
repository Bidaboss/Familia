package fr.familia.app.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamGazette
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamTiles
import fr.familia.app.core.ui.MemberAvatar

/*
 * The wishes and the event of the gazette. The wishes are a « ticket » v2 (spec-tuiles-gazette-v2,
 * 04/12); the event keeps its compact ticket until the lot of the automatic tiles.
 */

/** The cream of the tiles: the edge of the photo tile, the body of the ticket. */
internal val TileCream = FamTiles.Cream
private val TileInk = Fam.Ink
private val TileSoftInk = FamTiles.SoftInk
private val TileShape = RoundedCornerShape(24.dp)
private val TileShadow = Color.Black.copy(alpha = 0.35f)

/** The text over the photos, a soft shadow so it reads on a light one. */
private val OnPhoto = Shadow(FamTiles.TextShadow, Offset(0f, 2f), 6f)

/** How many photos the last of the 4 of a mosaic adds: « +19 » for 23, nothing up to 4. */
internal fun photoTileMore(count: Int): Int = (count - 4).coerceAtLeast(0)

/** The avatar of 44 dp in its white ring, who did what in bold, and under it the small line. */
@Composable
private fun TileWho(member: Member?, title: String, subtitle: String, titleSize: Int, avatar: Dp = 44.dp, trailing: (@Composable () -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { },
    ) {
        if (member != null) {
            MemberAvatar(
                member,
                size = avatar,
                modifier = Modifier.border(2.5.dp, Color.White, CircleShape).clip(CircleShape),
            )
            Box(Modifier.size(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = TextStyle(fontSize = titleSize.sp, lineHeight = (titleSize + 3).sp, fontWeight = FontWeight.ExtraBold, shadow = OnPhoto),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, shadow = OnPhoto),
                color = Color.White.copy(alpha = 0.95f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}

/** Up to 2 wishes, all of them; past that, the first 2 and « + n autres envies ». */
internal const val WISHES_SHOWN = 2

/** The wishes a ticket shows, folded or not. */
internal fun wishesShown(titles: List<String>, open: Boolean): List<String> =
    if (open || titles.size <= WISHES_SHOWN) titles else titles.take(WISHES_SHOWN)

/**
 * The wishes as a « ticket » v2 (spec-tuiles-gazette-v2 §5): the terracotta band, one wish per line
 * with a gold dot, cut by « … », and over 2 a discreet link « + n autres envies » that unfolds them in
 * place. A touch elsewhere opens [onOpen].
 */
@Composable
internal fun FeedWishesTicket(
    key: String,
    titles: List<String>,
    member: Member?,
    name: String,
    subtitle: String,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(key) { mutableStateOf(false) }
    GazetteMemberTicket(member = member, name = name, subtitle = subtitle, emoji = "🎁", onOpen = onOpen, modifier = modifier) {
        wishesShown(titles, open).forEachIndexed { index, wish -> WishLine(wish, first = index == 0) }
        if (titles.size > WISHES_SHOWN) {
            WishesToggle(more = titles.size - WISHES_SHOWN, open = open) { open = !open }
        }
    }
}

/**
 * A tile as a ticket (maquettes tuiles-envies-v4 and tuiles-compact-v1, 04/12): a band of [band] with
 * the avatar, [title], « [emoji] [time] » and [emoji] large on the right; then the opaque cream body,
 * its [content], and J'aime and Commenter in the [bar] look. A touch elsewhere opens [onOpen].
 */
@Composable
private fun FeedTicket(
    band: Brush,
    emoji: String,
    member: Member?,
    title: String,
    time: String,
    rule: Color,
    bar: FeedBarLook,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    avatar: Dp = 44.dp,
    content: @Composable () -> Unit,
) {
    // The dark ink of the cream, in light and dark mode alike (the comment field too).
    val scheme = MaterialTheme.colorScheme.copy(onSurface = TileInk, onSurfaceVariant = TileSoftInk, onBackground = TileInk, outlineVariant = rule)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = TileShape, ambientColor = TileShadow, spotColor = TileShadow)
            .clip(TileShape)
            .background(TileCream)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(band)
                .padding(horizontal = 14.dp, vertical = if (avatar < 44.dp) 10.dp else 12.dp),
        ) {
            TileWho(member, title, "$emoji $time", titleSize = 15, avatar = avatar) {
                Text(emoji, fontSize = if (avatar < 44.dp) 26.sp else 30.sp, modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { })
            }
        }
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            CompositionLocalProvider(LocalContentColor provides TileInk, LocalFeedBarLook provides bar) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, top = if (avatar < 44.dp) 10.dp else 8.dp, bottom = 8.dp)) {
                    content()
                    FeedCardSocial(onOpen)
                }
            }
        }
    }
}

/** The blue of an event: its band, J'aime and Commenter on blue pills under a thin line. */
private val EventBar = FeedBarLook(pill = FamTiles.EventPill, ink = FamTiles.EventInk, textInk = FamTiles.EventWhen, divider = true)

/**
 * An event as a ticket (maquette tuiles-compact-v1, « Go A » of 04/12): the blue band, « Alix a
 * planifié un événement », the time and 📅; in the cream, the block of the date, the title in serif
 * and when. [extra] goes under them (« J'y vais »).
 */
@Composable
internal fun FeedEventTicket(
    member: Member?,
    title: String,
    time: String,
    weekday: String,
    dayOfMonth: Int,
    eventTitle: String,
    whenLabel: String,
    dayInk: Color,
    onOpen: (() -> Unit)?,
    extra: @Composable () -> Unit,
) {
    FeedTicket(
        band = Brush.horizontalGradient(listOf(FamTiles.EventStart, FamTiles.EventEnd)),
        emoji = "📅",
        member = member,
        title = title,
        time = time,
        rule = FamTiles.EventRule,
        bar = EventBar,
        onOpen = onOpen,
        avatar = 40.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .size(width = 52.dp, height = 56.dp)
                    .shadow(2.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(weekday, color = dayInk, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text("$dayOfMonth", color = TileInk, fontSize = 24.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black)
            }
            Box(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    eventTitle,
                    color = TileInk,
                    style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(whenLabel, color = FamTiles.EventWhen, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
            }
        }
        extra()
    }
}

/** One wish: a gold dot and its name on one line, a thin line over it except on the first. */
@Composable
private fun WishLine(wish: String, first: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .then(if (first) Modifier else Modifier.topLine(LocalGazettePalette.current.thinRule)),
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(FamGazette.Bullet))
        Box(Modifier.size(10.dp))
        Text(wish, color = LocalGazettePalette.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun Modifier.topLine(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), width.toPx())
}

/** « + 4 autres envies ˅ », then « Voir moins ˄ »: small, brown, underlined, no frame, 56 dp of touch. */
@Composable
private fun WishesToggle(more: Int, open: Boolean, onToggle: () -> Unit) {
    val label = if (open) stringResource(R.string.feed_wishes_less) else pluralStringResource(R.plurals.feed_wishes_more, more, more)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(start = 19.dp, end = 12.dp)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        Text(label, color = LocalGazettePalette.current.link, fontSize = 14.sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
        Text(if (open) " ˄" else " ˅", color = LocalGazettePalette.current.link, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
