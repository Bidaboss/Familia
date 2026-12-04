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
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamTiles
import fr.familia.app.core.ui.MemberAvatar

/*
 * The tiles of the members of the gazette (maquettes tuiles-membres-v2 and tuiles-envies-v4, validated
 * on 4 December): the photos of an album as a mosaic filling the whole tile, the wishes as a ticket
 * with a gold band. Next to the image du jour and the défi, the plain cards looked dull.
 */

/** The cream of the tiles: the edge of the photo tile, the body of the ticket. */
internal val TileCream = FamTiles.Cream
private val TileInk = Fam.Ink
private val TileSoftInk = FamTiles.SoftInk
private val TileShape = RoundedCornerShape(24.dp)
private val TileShadow = Color.Black.copy(alpha = 0.35f)

/** The photo tile: at least 300 dp, its cream outline of 2,5 dp at 90 %. */
private val PhotoTileHeight = 300.dp
private val PhotoTileEdge = FamTiles.PhotoEdge
private val PhotoTileGap = 3.dp

/** « 📷 Photos · +19 »: lilac, on the top left of the tile. */
private val PhotoPill = FamTiles.PhotoPill
private val PhotoPillInk = FamTiles.PhotoPillInk

/** The veil from the top of the tile (15 % black at 30 %) to a dark plum at the bottom (85 %). */
private val PhotoVeil = Brush.verticalGradient(
    0f to FamTiles.VeilTop,
    0.3f to FamTiles.VeilTop,
    1f to FamTiles.VeilBottom,
)

/** The look of J'aime and Commenter on the veil: cream pills, the last comments in white. */
private val PhotoBar = FeedBarLook(pill = TileCream, ink = TileInk, textInk = Color.White)

/** The text over the photos, a soft shadow so it reads on a light one. */
private val OnPhoto = Shadow(FamTiles.TextShadow, Offset(0f, 2f), 6f)

/** How many photos the pill adds to the 4 of the tile: « +19 » for 23, nothing up to 4. */
internal fun photoTileMore(count: Int): Int = (count - 4).coerceAtLeast(0)

/**
 * An album in the gazette: its photos fill the tile, « 📷 Photos · +n » on the top left, and on the
 * dark veil at the bottom the avatar, « Alix a ajouté 23 photos », « Album · Anniversaire · 19 h 54 »
 * and J'aime and Commenter in cream. A touch anywhere else opens [onOpen].
 */
@Composable
internal fun FeedPhotoTile(
    paths: List<String>,
    member: Member?,
    title: String,
    subtitle: String,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val more = photoTileMore(paths.size)
    val word = stringResource(R.string.feed_tag_photos)
    val spoken = pluralStringResource(R.plurals.feed_mosaic_photos, paths.size, paths.size)
    // White texts on the veil, in light and dark mode alike (the comment field too).
    val scheme = MaterialTheme.colorScheme.copy(onSurface = Color.White, onSurfaceVariant = DetailCream, onBackground = Color.White)
    Box(
        modifier
            .fillMaxWidth()
            .shadow(elevation = 8.dp, shape = TileShape, ambientColor = TileShadow, spotColor = TileShadow)
            .clip(TileShape)
            .heightIn(min = PhotoTileHeight)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
    ) {
        PhotoTileGrid(paths, Modifier.matchParentSize().clearAndSetSemantics { contentDescription = spoken })
        Box(Modifier.matchParentSize().background(PhotoVeil))
        Text(
            if (more > 0) "📷 $word · +$more" else "📷 $word",
            color = PhotoPillInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier
                .padding(14.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(PhotoPill)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clearAndSetSemantics { },
        )
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalFeedBarLook provides PhotoBar) {
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        // Under the pill, never over it.
                        .padding(start = 14.dp, end = 14.dp, top = 64.dp, bottom = 6.dp),
                ) {
                    TileWho(member, title, subtitle, titleSize = 16)
                    FeedCardSocial(onOpen)
                }
            }
        }
        // Over everything, the cream outline (box-shadow 0 0 0 2,5 of the maquette).
        Box(Modifier.matchParentSize().border(2.5.dp, PhotoTileEdge, TileShape))
    }
}

/** 1 photo fills the tile, 2 side by side, 3 a large one and two small, 4 and more a grid of 4. */
@Composable
private fun PhotoTileGrid(paths: List<String>, modifier: Modifier) {
    val tile: @Composable (Int, Modifier) -> Unit = { index, m ->
        StorageImage(paths[index], null, m, contentScale = ContentScale.Crop)
    }
    Box(modifier) {
        when (paths.size.coerceAtMost(4)) {
            0 -> Unit
            1 -> tile(0, Modifier.fillMaxSize())
            2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(PhotoTileGap)) {
                tile(0, Modifier.weight(1f).fillMaxSize())
                tile(1, Modifier.weight(1f).fillMaxSize())
            }
            3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(PhotoTileGap)) {
                tile(0, Modifier.weight(1.4f).fillMaxSize())
                Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(PhotoTileGap)) {
                    tile(1, Modifier.weight(1f).fillMaxWidth())
                    tile(2, Modifier.weight(1f).fillMaxWidth())
                }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(PhotoTileGap)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PhotoTileGap)) {
                    tile(0, Modifier.weight(1f).fillMaxSize())
                    tile(1, Modifier.weight(1f).fillMaxSize())
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PhotoTileGap)) {
                    tile(2, Modifier.weight(1f).fillMaxSize())
                    tile(3, Modifier.weight(1f).fillMaxSize())
                }
            }
        }
    }
}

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

/** The gold of the band of the wishes, from left to right. */
private val WishGoldStart = FamTiles.GoldStart
private val WishGoldEnd = FamTiles.GoldEnd
private val WishBullet = FamTiles.GoldEnd
private val WishRule = FamTiles.WishRule
private val WishLink = FamTiles.WishLink

/** J'aime and Commenter tinted gold on the cream body. */
private val WishBar = FeedBarLook(pill = FamTiles.WishPill, ink = WishLink, textInk = TileInk)

/** Up to 2 wishes, all of them; past that, the first 2 and « + n autres envies ». */
internal const val WISHES_SHOWN = 2

/** The wishes a ticket shows, folded or not. */
internal fun wishesShown(titles: List<String>, open: Boolean): List<String> =
    if (open || titles.size <= WISHES_SHOWN) titles else titles.take(WISHES_SHOWN)

/**
 * The wishes as a ticket: the gold band with the avatar, « Léon a ajouté 6 envies », the time and 🎁;
 * the cream body with one wish per line, cut by « … », and over 2 a discreet link that unfolds them
 * in place; J'aime and Commenter tinted gold. A touch elsewhere opens [onOpen].
 */
@Composable
internal fun FeedWishesTicket(
    key: String,
    titles: List<String>,
    member: Member?,
    title: String,
    time: String,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(key) { mutableStateOf(false) }
    FeedTicket(
        band = Brush.horizontalGradient(listOf(WishGoldStart, WishGoldEnd)),
        emoji = "🎁",
        member = member,
        title = title,
        time = time,
        rule = WishRule,
        bar = WishBar,
        onOpen = onOpen,
        modifier = modifier,
    ) {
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
            .then(if (first) Modifier else Modifier.topLine(WishRule)),
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(WishBullet))
        Box(Modifier.size(10.dp))
        Text(wish, color = TileInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Text(label, color = WishLink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
        Text(if (open) " ˄" else " ˅", color = WishLink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
