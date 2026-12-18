package fr.familia.app.feature.feed

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import fr.familia.app.core.photo.StorageImage
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import fr.familia.app.R
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.LocalMemberPhotos

/*
 * The tiles of the gazette, style « ticket » v2 (spec-tuiles-gazette-v2 and maquette
 * gazette-2jours-v10, validated by the admin on 04/12/2026): a band of color, a cream body, a foot
 * under a thin line. The band has NO maximum height: it grows with the font, never cuts its text.
 */

/** The three colors of band (spec §2), white text on each. Never gold nor violet. */
enum class GazetteBand(val color: Color) {
    /** What a member publishes. */
    Member(Fam.BandTerracotta),

    /** Image du jour, Défi du mois, the trip. */
    Auto(Fam.BandBlue),

    /** The memories. */
    Memory(Fam.BandGreen),
}

/** The colors of the body and of the foot (spec §7; the app stays light, AUDIT-1 of 03/12). */
@Immutable
data class GazettePalette(
    val body: Color,
    val text: Color,
    val softText: Color,
    val rule: Color,
    val thinRule: Color,
    val commentText: Color,
    val reactionsPill: Color,
    val reactionsInk: Color,
    val link: Color,
    val chip: Color,
    val chipEdge: Color,
) {
    companion object {
        val Light = GazettePalette(
            body = Fam.Cream,
            text = Fam.Ink,
            softText = Fam.InkSoft,
            rule = Fam.Line,
            thinRule = Fam.Line,
            commentText = Fam.Ink,
            reactionsPill = Fam.Sand,
            reactionsInk = Fam.InkSoft,
            link = Fam.Accent,
            chip = Fam.Surface,
            chipEdge = Fam.Filet,
        )
    }
}

/** The palette of the tile being drawn. */
val LocalGazettePalette = staticCompositionLocalOf { GazettePalette.Light }

/** The app is always light (AUDIT-1 of 03/12): the cream palette everywhere. */
@Composable
internal fun gazettePalette(): GazettePalette = GazettePalette.Light

/** Past 115 % of font, the band and the foot change their layout (spec §3, §4, §6). */
internal const val GAZETTE_BIG_FONT = 1.15f

/** Under 340 dp of screen the foot keeps only its icons (spec §6). */
internal const val GAZETTE_NARROW_DP = 340

@Composable
internal fun gazetteBigFont(): Boolean = LocalDensity.current.fontScale > GAZETTE_BIG_FONT

/** The words of the foot give way to the icons on a narrow screen or with a large font. */
@Composable
internal fun gazetteIconsOnly(): Boolean = gazetteBigFont() || LocalConfiguration.current.screenWidthDp < GAZETTE_NARROW_DP

private val TileShape = FamGazetteShapes.Tile

/** The room between two tiles (spec §1); the margin of the screen is the fil's. */
val GazetteTileGap = 18.dp

/**
 * A tile: radius 26, the cream body (brown in dark mode), the shadow 0 6 16 at 28 %. [band] on top,
 * then [content], then [foot] under a thin line. A touch elsewhere opens [onOpen]. The tile is as
 * high as what it holds, no more (spec §5 bis).
 */
@Composable
fun GazetteTile(
    band: @Composable () -> Unit,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    foot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = gazettePalette()
    val scheme = MaterialTheme.colorScheme.copy(
        onSurface = palette.text,
        onSurfaceVariant = palette.softText,
        onBackground = palette.text,
        outlineVariant = palette.rule,
    )
    Column(
        modifier
            .fillMaxWidth()
            .shadow(elevation = 8.dp, shape = TileShape, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.28f))
            .clip(TileShape)
            .background(palette.body)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
    ) {
        band()
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            CompositionLocalProvider(LocalContentColor provides palette.text, LocalGazettePalette provides palette) {
                content()
                if (foot != null) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                    foot()
                }
            }
        }
    }
}

/** The body of a tile: 14 on top, 16 on the sides, 12 at the bottom (spec §5). */
@Composable
fun GazetteBody(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp), content = content)
}

private val BandShadow = Shadow(Color.Black.copy(alpha = 0.30f), Offset(0f, 2f), 6f)

/**
 * The band of a member's publication (spec §3): at least 68 high and no maximum; the round avatar of
 * 58, the name in 22 sp and what they did in 14 sp, the emoji of the kind in 30 sp on the right.
 * The text keeps 44 from the right edge, so the name never touches the emoji.
 */
@Composable
fun GazetteMemberBand(
    member: Member?,
    name: String,
    subtitle: String,
    emoji: String,
    band: GazetteBand = GazetteBand.Member,
    /** « ⋯ » after the emoji: edit or remove the publication. */
    onMenu: (() -> Unit)? = null,
) {
    val big = gazetteBigFont()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .background(band.color)
            .padding(start = 10.dp, end = 14.dp, top = if (big) 10.dp else 5.dp, bottom = if (big) 10.dp else 5.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        GazetteAvatar(member, name)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                name,
                style = TextStyle(fontSize = FamSize.Heading, lineHeight = 24.sp, fontWeight = FontWeight.Black, shadow = BandShadow),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = TextStyle(fontSize = FamSize.Note, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.95f),
                // 2 lines at 100 %: the hour and « en attente de réseau » were lost (AUDIT-25, GAZ-02).
                maxLines = if (big) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BandEmoji(emoji, 30)
        if (onMenu != null) {
            val menuLabel = stringResource(R.string.gazette_tile_menu)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(56.dp)
                    .clip(FamGazetteShapes.Button)
                    .clickable(role = Role.Button, onClick = onMenu)
                    .clearAndSetSemantics {
                        contentDescription = menuLabel
                        role = Role.Button
                    },
            ) {
                Text("⋯", color = Color.White, fontSize = FamSize.Large, fontWeight = FontWeight.Black)
            }
        }
    }
}

/**
 * The light band of an automatic tile (spec §4): one line of at least 52, the title in 19 sp, the
 * yellow [label] (a date or a place, always whole) and the emoji in 26 sp. With a large font the
 * band grows and the label goes under the title.
 */
@Composable
fun GazetteLightBand(title: String, label: String?, emoji: String, band: GazetteBand) {
    val big = gazetteBigFont()
    val titleStyle = TextStyle(fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Black, shadow = BandShadow)
    if (big) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(band.color)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .semantics(mergeDescendants = true) { heading() },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = titleStyle, color = Color.White, modifier = Modifier.weight(1f))
                BandEmoji(emoji, 26)
            }
            if (label != null) GazetteLabel(label)
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(band.color)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        // The label and the emoji are measured first: the title takes what is left, on 2 lines before
        // « … » (« Notre année 20… » was cut at 100 %, AUDIT-25, GAZ-03).
        Text(title, style = titleStyle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (label != null) {
            Spacer(Modifier.width(8.dp))
            GazetteLabel(label)
        }
        BandEmoji(emoji, 26)
    }
}

/** « VEN. 4 DÉC. »: yellow, radius 11, 14 sp (the smallest text of the app), never cut nor turned (spec §4). */
@Composable
fun GazetteLabel(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        color = Fam.Ink,
        fontSize = FamSize.Note,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .clip(FamGazetteShapes.Label)
            .background(Fam.BandLabel)
            .padding(horizontal = 9.dp, vertical = 2.dp),
    )
}

@Composable
private fun RowScope.BandEmoji(emoji: String, size: Int) {
    Text(emoji, fontSize = size.sp, modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { })
}

/** The pastel of a member without a photo, always the same for them. */
internal fun gazettePastel(memberId: String): Pair<Color, Color> =
    FamPastels[Math.floorMod(memberId.hashCode(), FamPastels.size)] to Fam.Ink

/**
 * The round avatar of 58 in a band (spec §3): the member's photo, or their pastel and dark initial,
 * in a cream rim of 3 with a light shadow. Fixed in size: the band grows around it.
 */
@Composable
fun GazetteAvatar(member: Member?, name: String) {
    val photo = member?.let { LocalMemberPhotos.current[it.id] }
    val modifier = Modifier
        .size(58.dp)
        .shadow(3.dp, CircleShape)
        .clip(CircleShape)
        .border(3.dp, Fam.Cream, CircleShape)
        .clearAndSetSemantics { }
    if (photo != null) {
        Box(modifier) {
            Image(photo, null, Modifier.matchParentSize().padding(3.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        }
        return
    }
    val (background, ink) = gazettePastel(member?.id ?: name)
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(),
            color = ink,
            fontSize = FamSize.Hero,
            fontWeight = FontWeight.Black,
            // The initial stays inside its round, whatever the font.
            style = TextStyle(lineHeight = 26.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The foot of an automatic tile (spec §6): one action, « 📷 Revoir l'album », at least 56 high, and
 * « › » on the right.
 */
@Composable
fun GazetteActionFoot(
    text: String,
    onClick: (() -> Unit)?,
    chevron: Boolean = onClick != null,
    /** « Replié », « Déplié »: what a reader of the screen says of a foot that folds. */
    state: String? = null,
) {
    val palette = LocalGazettePalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (gazetteBigFont()) 64.dp else 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text, color = palette.text, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        if (chevron) Text("›", color = palette.text, fontSize = FamSize.Heading, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clearAndSetSemantics { })
    }
}

/**
 * « 💬 2 · ❤️😮 4 »: the pill of the foot of a member's tile (spec §6), the two first reactions and
 * their count, then the comments. Empty when nobody reacted nor commented.
 */
internal fun gazetteReactionsText(reactions: List<String>, reactionCount: Int, commentCount: Int): String = buildList {
    if (reactionCount > 0) add(reactions.take(2).joinToString("") + " " + reactionCount)
    if (commentCount > 0) add("💬 $commentCount")
}.joinToString(" · ")

/**
 * The foot of a member's tile (spec §6): « ♡ J'aime » and « 💬 Commenter » on the left, the cream
 * pill « ❤️😮 4 · 💬 2 » on the right, 40 high in a touch of 56 that opens « Qui a réagi ». On a
 * narrow screen or with a large font, the words go and the icons stay. A long press on J'aime chooses
 * among the six reactions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GazetteMemberFoot(
    mine: String?,
    likeLabel: String,
    spoken: String,
    readOnly: Boolean,
    /** Opens the field or the comments; null: the tile takes no comment. */
    comment: (() -> Unit)?,
    reactions: List<String>,
    reactionCount: Int,
    commentCount: Int,
    onLike: () -> Unit,
    onChoose: () -> Unit,
    onWho: (() -> Unit)?,
) {
    val palette = LocalGazettePalette.current
    val summary = gazetteReactionsText(reactions, reactionCount, commentCount)
    val narrow = gazetteIconsOnly()
    val chooseLabel = stringResource(R.string.feed_social_choose)
    val commentLabel = stringResource(R.string.feed_comment)
    val whoTitle = stringResource(R.string.feed_who_reacted_title)
    val style = TextStyle(fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = palette.text)
    val summaryPill: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 56.dp)
                .widthIn(min = 56.dp)
                .clip(FamGazetteShapes.Pill)
                .then(if (onWho != null) Modifier.clickable(onClickLabel = whoTitle, role = Role.Button, onClick = onWho) else Modifier)
                .clearAndSetSemantics {
                    contentDescription = "$summary. $whoTitle"
                    if (onWho != null) role = Role.Button
                },
        ) {
            Text(
                summary,
                color = palette.reactionsInk,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .background(palette.reactionsPill, FamGazetteShapes.Pill)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .padding(horizontal = 14.dp),
            )
        }
    }
    // The summary is never cut (AUDIT-25, GAZ-01): measured first, and when it has no room, the words
    // of J'aime and Commenter go, then it takes its own line above the buttons.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // The font of the screen (the theme's), as the texts are drawn.
    val measured = LocalTextStyle.current.merge(style)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The padding of the row, and a little air so that nothing touches the edge.
        val room = maxWidth - 20.dp
        fun widthOf(text: String, size: TextUnit) = with(density) { measurer.measure(text, measured.copy(fontSize = size), softWrap = false).size.width.toDp() }
        val summaryWidth = if (summary.isEmpty()) 0.dp else widthOf(summary, FamSize.Note) + 28.dp
        // A button: its emoji and 2 × 10 of padding, 56 at least (the emoji grows with the font).
        val iconsWidth = maxOf(56.dp, widthOf(mine ?: "♡", FamSize.Title) + 20.dp) +
            (if (comment != null) maxOf(56.dp, widthOf("💬", FamSize.Lead) + 20.dp) else 0.dp)
        val wordsWidth = widthOf(likeLabel, FamSize.Text) + 26.dp + widthOf(mine ?: "♡", FamSize.Title) +
            (if (comment != null) widthOf(commentLabel, FamSize.Text) + 26.dp + widthOf("💬", FamSize.Lead) else 0.dp)
        val iconsOnly = narrow || maxOf(wordsWidth, iconsWidth) + summaryWidth > room
        val summaryAbove = iconsWidth + summaryWidth > room
        Column(Modifier.fillMaxWidth()) {
            if (summaryAbove && summary.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = Alignment.CenterEnd) { summaryPill() }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .widthIn(min = 56.dp)
                        .clip(FamGazetteShapes.Button)
                        .then(if (readOnly) Modifier else Modifier.combinedClickable(onClick = onLike, onLongClick = onChoose))
                        .padding(horizontal = 10.dp)
                        .clearAndSetSemantics {
                            contentDescription = spoken
                            if (!readOnly) {
                                role = Role.Button
                                customActions = listOf(CustomAccessibilityAction(chooseLabel) { onChoose(); true })
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(mine ?: "♡", style = style.copy(fontSize = FamSize.Title))
                    if (!iconsOnly) {
                        Spacer(Modifier.width(6.dp))
                        Text(likeLabel, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (comment != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .widthIn(min = 56.dp)
                            .clip(FamGazetteShapes.Button)
                            .clickable(role = Role.Button, onClick = comment)
                            .padding(horizontal = 10.dp)
                            .clearAndSetSemantics {
                                contentDescription = commentLabel
                                role = Role.Button
                            },
                    ) {
                        Text("💬", style = style.copy(fontSize = FamSize.Lead))
                        if (!iconsOnly) {
                            Spacer(Modifier.width(6.dp))
                            Text(commentLabel, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (summary.isNotEmpty() && !summaryAbove) summaryPill()
            }
        }
    }
}

/** The foot of a member's tile: the pill of reactions on the right (spec §6). */
private val GazetteTicketBar = FeedBarLook(pill = Fam.Sand, ink = Fam.Ink, textInk = Fam.Ink, ticket = true)

/**
 * A member's publication as a « ticket » v2 (spec §3, §5, §6): the terracotta band with the avatar,
 * [name] and [subtitle], [emoji] on the right; [top] full width under it (the mosaic of an album);
 * then the cream body with [content], the last comment and the foot « ♡ J'aime · 💬 Commenter ».
 * A touch elsewhere opens [onOpen].
 */
@Composable
fun GazetteMemberTicket(
    member: Member?,
    name: String,
    subtitle: String,
    emoji: String,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    /** Terracotta; blue for the trip (spec §2). */
    band: GazetteBand = GazetteBand.Member,
    top: (@Composable () -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    GazetteTile(
        band = { GazetteMemberBand(member, name, subtitle, emoji, band = band, onMenu = onMenu) },
        onOpen = onOpen,
        modifier = modifier,
    ) {
        top?.invoke()
        if (content != null) GazetteBody(content = content)
        CompositionLocalProvider(LocalFeedBarLook provides GazetteTicketBar) { FeedCardSocial(onOpen) }
    }
}

/** The text of a publication (spec §5): serif 20 sp, no quotes. */
val GazettePostStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Figure, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold)

/**
 * The mosaic of an album under the band (spec §5): full width, 190 high, 3 apart, 1 photo alone, 2
 * side by side, 3 one large and two small, 4 a grid of 2 × 2 with « +n » on the last.
 */
@Composable
fun GazetteMosaic(paths: List<String>, modifier: Modifier = Modifier) {
    val more = photoTileMore(paths.size)
    val spoken = pluralStringResource(R.plurals.feed_mosaic_photos, paths.size, paths.size)
    val gap = 3.dp
    val tile: @Composable (Int, Modifier) -> Unit = { index, m ->
        Box(m) {
            StorageImage(paths[index], null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            if (index == 3 && more > 0) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    Text("+$more", color = Color.White, fontSize = FamSize.Hero, fontWeight = FontWeight.Black)
                }
            }
        }
    }
    Box(modifier.fillMaxWidth().height(190.dp).clearAndSetSemantics { contentDescription = spoken }) {
        when (paths.size.coerceAtMost(4)) {
            0 -> Unit
            1 -> tile(0, Modifier.fillMaxSize())
            2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tile(0, Modifier.weight(1f).fillMaxHeight())
                tile(1, Modifier.weight(1f).fillMaxHeight())
            }
            3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tile(0, Modifier.weight(1.4f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    tile(1, Modifier.weight(1f).fillMaxWidth())
                    tile(2, Modifier.weight(1f).fillMaxWidth())
                }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    tile(0, Modifier.weight(1f).fillMaxHeight())
                    tile(1, Modifier.weight(1f).fillMaxHeight())
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    tile(2, Modifier.weight(1f).fillMaxHeight())
                    tile(3, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

/** « VEN. 4 DÉC. »: the yellow label of a day (spec §4). */
fun gazetteDayLabel(day: java.time.LocalDate): String =
    java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.FRENCH).format(day).uppercase(java.util.Locale.FRENCH)

/** « DÉCEMBRE », « 3 DÉC. 2025 »: the yellow label of a month, of a day of another year. */
fun gazetteMonthLabel(month: java.time.YearMonth): String =
    month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRENCH).uppercase(java.util.Locale.FRENCH)

fun gazetteDateLabel(day: java.time.LocalDate): String =
    java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.FRENCH).format(day).uppercase(java.util.Locale.FRENCH)

/**
 * An automatic tile (spec §4, §5, §6): the light band of [band] with [title], the yellow [label]
 * and [emoji]; the cream body with [content]; the foot with its one [action], « › » on the right.
 */
@Composable
fun GazetteAutoTile(
    title: String,
    label: String?,
    emoji: String,
    band: GazetteBand,
    action: String?,
    onAction: (() -> Unit)?,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    GazetteTile(
        band = { GazetteLightBand(title, label, emoji, band) },
        onOpen = onOpen,
        modifier = modifier,
        foot = action?.let { { GazetteActionFoot(it, onAction) } },
    ) { GazetteBody(content = content) }
}

/**
 * An automatic tile that takes J'aime (« Notre année », récit 154): the light band of [band] with
 * [title], the yellow [label] and [emoji]; the cream body with [content]; then the foot of the
 * members' tiles, « ♡ J'aime » and the pill of reactions, without « Commenter » (FeedSocial not
 * commentable).
 */
@Composable
fun GazetteAutoSocialTile(
    title: String,
    label: String?,
    emoji: String,
    band: GazetteBand,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    GazetteTile(
        band = { GazetteLightBand(title, label, emoji, band) },
        onOpen = onOpen,
        modifier = modifier,
    ) {
        GazetteBody(content = content)
        CompositionLocalProvider(LocalFeedBarLook provides GazetteTicketBar) { FeedCardSocial(onOpen) }
    }
}

/** The bar of the défi (spec §9): 10 high, the blue of the band on the track, never pale. */
@Composable
fun GazetteProgress(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(FamGazetteShapes.Bar)
            .background(Fam.Line),
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(Fam.BandBlue))
    }
}

/**
 * A pill of answer (spec §5, §7, §9): 44 high in a touch of 56, white with a beige edge (brown in
 * dark mode), the text across, centred.
 */
@Composable
fun GazetteAnswer(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalGazettePalette.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamGazetteShapes.Answer)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(
            text,
            color = palette.text,
            fontSize = FamSize.Text,
            fontWeight = FontWeight.ExtraBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .border(2.dp, palette.chipEdge, FamGazetteShapes.Answer)
                .background(palette.chip, FamGazetteShapes.Answer)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = 14.dp),
        )
    }
}
