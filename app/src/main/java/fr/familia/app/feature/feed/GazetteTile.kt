package fr.familia.app.feature.feed

import fr.familia.app.core.theme.FamEmoji
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.theme.inTitleFont
import fr.familia.app.core.theme.photoTile
import fr.familia.app.core.theme.tilesInGlass
import fr.familia.app.core.ui.FamiliaPicto
import fr.familia.app.core.ui.LocalMemberPhotos
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.isTightLine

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

@Composable
internal fun gazetteBigFont(): Boolean = LocalDensity.current.fontScale > GAZETTE_BIG_FONT

private val TileShape = FamGazetteShapes.Tile

/** The room between two tiles (spec §1); the margin of the screen is the fil's. */
val GazetteTileGap = 18.dp

/**
 * A tile: radius 26, the cream body, the shadow 0 6 16 at 28 %. [band] on top,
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
            // DEV-1 (20/12): in glass on a photo, without the shadow that would darken it.
            .then(
                if (tilesInGlass) {
                    Modifier
                } else {
                    Modifier.shadow(elevation = 8.dp, shape = TileShape, ambientColor = Fam.PhotoShade.copy(alpha = 0.28f), spotColor = Fam.PhotoShade.copy(alpha = 0.28f))
                },
            )
            .photoTile(TileShape, palette.body)
            .then(if (onOpen != null) Modifier.clickable(onClickLabel = stringResource(R.string.feed_card_open), onClick = onOpen) else Modifier),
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

internal val BandShadow = Shadow(Fam.PhotoShade.copy(alpha = 0.30f), Offset(0f, 2f), 6f)

/**
 * The thin band of a member's publication (AUDIT-2 of 19/12, maquette gazette-allegee-reponse-FIGE-v2,
 * replaces spec §3): terracotta, at least 52 high and no maximum; the round avatar of 36 in a cream rim
 * of 2, then two white lines: the name in 15 sp, under it what they did and the hour, WHOLE (it goes to
 * the line, never « … »). The picto of the kind in 18 on the right, without a pill; « ⋯ », a round of 48 on
 * my publications, in a touch of 56. TalkBack reads the band at once, « Camille a publié un mot, 18 h 12 ».
 */
@Composable
fun GazetteMemberBand(
    member: Member?,
    name: String,
    subtitle: String,
    emoji: String,
    band: GazetteBand = GazetteBand.Member,
    /** « ⋯ » after the picto: edit or remove the publication. */
    onMenu: (() -> Unit)? = null,
) {
    val spoken = gazetteBandSpoken(name, subtitle)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(band.color)
            // The touch of « ⋯ » eats the right margin of 12, as on the maquette.
            .padding(start = 8.dp, end = if (onMenu != null) 0.dp else 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                // One block for TalkBack; the avatar and the picto are cleared, the texts stay findable.
                .semantics(mergeDescendants = true) {
                    contentDescription = spoken
                    heading()
                },
        ) {
            GazetteAvatar(member, name, size = 36.dp, rim = 2.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    name,
                    style = TextStyle(fontSize = FamSize.Text, lineHeight = 19.sp, fontWeight = FontWeight.Black).inRunningFont(),
                    color = Fam.OnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // 14 sp and not the 13 of the maquette: no text of the app under 14 sp (AUDIT-9, DesignLocksTest).
                Text(
                    subtitle,
                    style = TextStyle(fontSize = FamSize.Note, lineHeight = 17.5.sp, fontWeight = FontWeight.Bold).inRunningFont(),
                    color = Fam.OnDark.copy(alpha = 0.95f),
                )
            }
            Spacer(Modifier.width(10.dp))
            BandPicto(emoji)
        }
        if (onMenu != null) {
            val menuLabel = stringResource(R.string.gazette_tile_menu)
            val press = remember { MutableInteractionSource() }
            // A touch of 56, the rule of the project (the maquette drew 48): on my publications the band is
            // then 56 high instead of 52. The ripple stays a round of 48 in the middle.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clickable(role = Role.Button, interactionSource = press, indication = null, onClick = onMenu)
                    .clearAndSetSemantics {
                        contentDescription = menuLabel
                        role = Role.Button
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp).clip(CircleShape).indication(press, ripple()),
                ) {
                    Text("⋯", color = Fam.OnDark, fontSize = FamSize.Title, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

/** « Camille a publié un mot, 18 h 12 »: what TalkBack reads of a thin band (AUDIT-2, rule 7). */
internal fun gazetteBandSpoken(name: String, subtitle: String): String = "$name ${subtitle.replace("\u00A0· ", ", ").replace(" · ", ", ")}"

/** The picto of the kind in 18, decorative: FamiliaPicto (récit 128), the emoji only when the set has none. */
@Composable
private fun BandPicto(emoji: String) {
    val picto = Picto.of(emoji)
    if (picto != null) {
        FamiliaPicto(picto, 18.dp)
    } else {
        Text(emoji, fontSize = FamEmoji.Small, modifier = Modifier.clearAndSetSemantics { })
    }
}

/**
 * The light band of an automatic tile (spec §4): one line of at least 52, the title in 19 sp, the
 * yellow [label] (a date or a place, always whole) and the emoji in 26 sp. With a large font or on a
 * small phone the band grows and the label goes under the title (« Notre année 20… »).
 */
@Composable
fun GazetteLightBand(title: String, label: String?, emoji: String, band: GazetteBand) {
    val big = gazetteBigFont() || isTightLine()
    val titleStyle = TextStyle(fontSize = FamSize.Band, lineHeight = 23.sp, fontWeight = FontWeight.Black, shadow = BandShadow).inTitleFont()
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
                Text(title, style = titleStyle, color = Fam.OnDark, modifier = Modifier.weight(1f))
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
        Text(title, style = titleStyle, color = Fam.OnDark, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
 * The round avatar in a band: the member's photo, or their pastel and dark initial, in a cream rim
 * with a light shadow. 58 in a rim of 3 (spec §3), 36 in a rim of 2 in the thin band (AUDIT-2).
 * Fixed in size: the band grows around it.
 */
@Composable
fun GazetteAvatar(member: Member?, name: String, size: Dp = 58.dp, rim: Dp = 3.dp) {
    val photo = member?.let { LocalMemberPhotos.current[it.id] }
    val modifier = Modifier
        .size(size)
        .shadow(if (size < 48.dp) 2.dp else 3.dp, CircleShape)
        .clip(CircleShape)
        .border(rim, Fam.Cream, CircleShape)
        .clearAndSetSemantics { }
    if (photo != null) {
        Box(modifier) {
            Image(photo, null, Modifier.matchParentSize().padding(rim).clip(CircleShape), contentScale = ContentScale.Crop)
        }
        return
    }
    val (background, ink) = gazettePastel(member?.id ?: name)
    // The initial keeps the proportion of the 58 (26 sp): 16 sp in the 36. Fixed, the round does not grow.
    val initial = with(LocalDensity.current) { (size * 0.45f).toSp() }
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(),
            color = ink,
            fontSize = initial,
            fontWeight = FontWeight.Black,
            // The initial stays inside its round, whatever the font.
            style = TextStyle(lineHeight = initial).inRunningFont(),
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
    /** A foot that folds: ⌄ folded, ⌃ unfolded (GAZ-25); null for one that opens a page, « › ». */
    unfolded: Boolean? = null,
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
        if (unfolded != null) {
            Icon(if (unfolded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = palette.text)
        } else if (chevron) Text("›", color = palette.text, fontSize = FamSize.Heading, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clearAndSetSemantics { })
    }
}

/**
 * A member's publication as a « ticket » v2 with the thin band (AUDIT-2, 19/12): the terracotta band
 * with the avatar, [name] and [subtitle], [emoji] on the right; the cream body with [content] right
 * under it (the title or the text, 4 on top); [photos] full width of the card after it (the mosaic);
 * then the last comment and the foot « ♡ J'aime · 💬 Commenter », unchanged (récit 157).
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
    photos: (@Composable () -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    GazetteTile(
        band = { GazetteMemberBand(member, name, subtitle, emoji, band = band, onMenu = onMenu) },
        onOpen = onOpen,
        modifier = modifier,
    ) {
        if (content != null) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), content = content)
        }
        photos?.invoke()
        FeedCardSocial(onOpen)
    }
}

/** The text of a publication (spec §5): serif 20 sp, no quotes. */
val GazettePostStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Figure, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold)

/** The lines of the title of a tile: 2, and 4 in large text, where « Repas de fête chez les grands-parents » needs them (GAZ-122). */
@Composable
internal fun tileTitleMaxLines(): Int = if (isLargeText()) 4 else 2

/**
 * The mosaic of an album (spec §5, AUDIT-2): full width of the card, 200 high, 3 apart, 1 photo alone, 2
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
                Box(Modifier.matchParentSize().background(Fam.PhotoShade.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    Text("+$more", color = Fam.OnDark, fontSize = FamSize.Hero, fontWeight = FontWeight.Black)
                }
            }
        }
    }
    Box(modifier.fillMaxWidth().height(200.dp).clearAndSetSemantics { contentDescription = spoken }) {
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
    java.time.format.DateTimeFormatter.ofPattern("EEE d\u00A0MMM", java.util.Locale.FRENCH).format(day).uppercase(java.util.Locale.FRENCH)

/** « DÉCEMBRE », « 3 DÉC. 2025 »: the yellow label of a month, of a day of another year. */
fun gazetteMonthLabel(month: java.time.YearMonth): String =
    month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRENCH).uppercase(java.util.Locale.FRENCH)

fun gazetteDateLabel(day: java.time.LocalDate): String =
    java.time.format.DateTimeFormatter.ofPattern("d\u00A0MMM\u00A0yyyy", java.util.Locale.FRENCH).format(day).uppercase(java.util.Locale.FRENCH)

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
        FeedCardSocial(onOpen)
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
