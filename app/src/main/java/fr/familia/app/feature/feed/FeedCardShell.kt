package fr.familia.app.feature.feed

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.LocalPhotoInk
import fr.familia.app.core.theme.LocalSpecialLook
import fr.familia.app.core.theme.specialAccent
import fr.familia.app.core.theme.specialDark
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalClayColors
import fr.familia.app.core.theme.photoCard
import fr.familia.app.core.ui.MemberAvatar

/**
 * The three colors of the cards of the maquette F2 bis: the bar on the left of the card and its
 * label. Kept the same in light and dark: they sit on their own background.
 */
enum class FeedTone(val bar: Color, val labelBackground: Color, val label: Color) {
    /** Bonnes nouvelles, albums. */
    Green(Color(0xFFA8E0C2), Fam.SuccessPale, Fam.Success),

    /** Anniversaires, recettes, question de la semaine. */
    Peach(Color(0xFFF9B99A), Fam.AccentPale, Fam.Ink),

    /** Planning, coups de main. */
    Lilac(Color(0xFFC9B8F5), FamPastels[3], Fam.Mention),
}

/**
 * The frame of every card of the fil: one tile per actualité (PRODUIT-127, then PRODUIT-130
 * variante A). The card color of the theme, like ClayCard (the surface of Material is the screen
 * background in some themes, and the tile vanished there), corners of 22 dp, a 1.5 dp outline of
 * the theme and a soft shadow; the label of the type says the rest. [header] on one line, then
 * [content]. The whole card opens [onOpen].
 */
@Composable
fun FeedCardShell(
    tone: FeedTone,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    /** A card of its own color with a strip on the left (« Question de la semaine », version B). */
    cream: FeedCream? = null,
    /** The type of the card, as a label laid on its top edge, on the right (spec des tags, 30/11). */
    tag: FeedTag? = null,
    content: @Composable () -> Unit,
) {
    if (LocalFeedDetailDark.current) {
        DarkDetailCard(modifier, header, content)
        return
    }
    if (cream != null) {
        CreamCard(cream, onOpen, modifier, header, content)
        return
    }
    if (tag == null) {
        PlainOrGlassCard(onOpen, modifier, header, 10.dp, content)
        return
    }
    // The label takes no room in the top of the card: it lies on its edge, the card 18 dp lower.
    Box(
        modifier
            .fillMaxWidth()
            .padding(top = TAG_ROOM)
            .semantics { isTraversalGroup = true },
    ) {
        PlainOrGlassCard(onOpen, Modifier, header, 16.dp, content)
        FeedTagLabel(
            tag,
            Modifier
                .align(Alignment.TopEnd)
                .padding(end = 18.dp)
                .offset(y = -TAG_LIFT)
                // Read first: « Événement, Alix sera au… ».
                .semantics { traversalIndex = -1f },
        )
    }
}

/** The room over a tagged card, and how far its label goes over the top edge. */
private val TAG_ROOM = 18.dp
private val TAG_LIFT = 12.dp

@Composable
private fun PlainOrGlassCard(
    onOpen: (() -> Unit)?,
    modifier: Modifier,
    header: (@Composable () -> Unit)?,
    top: Dp,
    content: @Composable () -> Unit,
) {
    if (LocalFeedGlass.current) {
        GlassCard(onOpen, modifier, header, top, content)
        return
    }
    val shape = RoundedCornerShape(TILE_CORNER)
    val card = LocalClayColors.current.card
    // Brown-black shadow: 10 % on a light card, 35 % on a dark one, so it still lifts the tile.
    val shadow = Color.Black.copy(alpha = if (card.luminance() < 0.5f) 0.35f else 0.10f)
    Surface(
        shape = shape,
        color = card,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            // About 2 dp down and 8 dp of blur.
            .shadow(elevation = 4.dp, shape = shape, ambientColor = shadow, spotColor = shadow),
    ) {
        Column(
            Modifier
                .clip(shape)
                .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
                .padding(start = CARD_SIDE, end = CARD_SIDE, top = top, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            header?.invoke()
            content()
            FeedCardSocial(onOpen)
        }
    }
}

/**
 * The type of a card (spec des tags, 30/11): an emoji and a word, the same color everywhere. Only
 * information, never touched.
 */
enum class FeedTag(val emoji: String, @StringRes val word: Int, val background: Color, val ink: Color) {
    Event(fr.familia.app.core.ui.Picto.Calendar.emoji, R.string.feed_tag_event, FamPastels[3], Fam.Mention),
    /** A publication shared for the défi of the month (récit 35 ter). */
    Defi("🏆", R.string.feed_tag_defi, FamPastels[4], Color(0xFF7A5A00)),
    Poll("📊", R.string.feed_tag_poll, FamPastels[0], Color(0xFF1F5E96)),
    WhoIsIt("🕵️", R.string.feed_tag_whoisit, Fam.AccentPale, Fam.Ink),
    Photos("📷", R.string.feed_tag_photos, Color(0xFFE7DDF3), Color(0xFF6B4FA0)),
    Trip("🧳", R.string.feed_tag_trip, Color(0xFFD5ECF0), Color(0xFF17606F)),
    Recipe("🍳", R.string.feed_tag_recipe, Color(0xFFF6E3C8), Color(0xFF8A4A12)),
    Help("🤝", R.string.feed_tag_help, FamPastels[0], Color(0xFF2E5E86)),
    Question("💭", R.string.feed_tag_question, Fam.AccentPale, Fam.Ink),
    Wishes("🎁", R.string.feed_tag_wishes, FamPastels[4], Color(0xFF7A5A00)),
    Deal("🏷️", R.string.feed_tag_deal, Fam.SuccessPale, Fam.Success),
    Post("✍️", R.string.feed_tag_post, Fam.Sand, Fam.Ink),
    Place("📍", R.string.feed_tag_place, Fam.SuccessPale, Fam.Success),
}

/** The cream edge of a label, so that it reads on the card as on the photo. */
private val TagEdge = Fam.Cream

/** « 🗓️ Événement »: 11,5 sp bold, radius 12, about 26 dp high, a cream edge of 2 dp and a soft shadow. */
@Composable
fun FeedTagLabel(tag: FeedTag, modifier: Modifier = Modifier) {
    val shape = FamRadius.SmallShape
    val word = stringResource(tag.word)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .shadow(elevation = 2.dp, shape = shape)
            .clip(shape)
            .background(tag.background)
            .border(2.dp, TagEdge, shape)
            .heightIn(min = 26.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = word },
    ) {
        fr.familia.app.core.ui.PictoText("${tag.emoji} $word", color = tag.ink, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val TILE_CORNER = FamRadius.Card

/** The bar of J'aime and comments, when the gazette gave one to the card being drawn (récit 115). */
@Composable
internal fun FeedCardSocial(onOpen: (() -> Unit)?, writeRequest: FeedWriteRequest? = null) {
    val social = LocalFeedCardSocial.current ?: return
    val env = LocalFeedSocialEnv.current ?: return
    FeedSocialBar(social, env, onOpen, onDetail = LocalFeedCardDetail.current, writeRequest = writeRequest)
}

/**
 * Whether the fil lies on the photo of the Accueil (récit 113, fiche A2): its cards are then of glass,
 * its day titles white on the photo. Provided by the Accueil only.
 */
val LocalFeedGlass = staticCompositionLocalOf { false }

/** The dark ink of the glass cards, the same in light and dark mode (DESIGN-160). */
private val GlassInk = Fam.Ink
private val GlassSoftInk = Fam.InkSoft

/**
 * A card of the fil on the photo (fiche A2): the glass of the Accueil (radius 24), no shadow nor
 * outline. Its texts keep the dark ink of the cream glass, in dark mode too.
 */
@Composable
private fun GlassCard(
    onOpen: (() -> Unit)?,
    modifier: Modifier,
    header: (@Composable () -> Unit)?,
    top: Dp,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme.copy(
        onSurface = GlassInk,
        onSurfaceVariant = GlassSoftInk,
        onBackground = GlassInk,
        outlineVariant = Color(0x33000000),
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides GlassInk) {
            Column(
                modifier
                    .fillMaxWidth()
                    .photoCard(GLASS_CORNER)
                    .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
                    // The prototype (.fcard): 10 dp at the top (16 under a label), 14 on the sides, 4 at the bottom.
                    .padding(start = CARD_SIDE, end = CARD_SIDE, top = top, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                header?.invoke()
                content()
                FeedCardSocial(onOpen)
            }
        }
    }
}

private val GLASS_CORNER = FamRadius.Large

/**
 * The colors of a card of its own (spec « Question de la semaine », version B, 30/11): the cream
 * glass of the card, the strip of 8 dp on its left, and the pills of J'aime and Commenter.
 */
data class FeedCream(val background: Color, val strip: Color, val pill: Color)

private val CREAM_STRIP = 8.dp

/**
 * A [FeedCream] card: radius 24, its cream glass on the photo as on the plain background, the strip
 * on the left, the dark ink of the glass in light and dark mode alike (it sits on its own cream).
 */
@Composable
private fun CreamCard(
    cream: FeedCream,
    onOpen: (() -> Unit)?,
    modifier: Modifier,
    header: (@Composable () -> Unit)?,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme.copy(
        onSurface = GlassInk,
        onSurfaceVariant = GlassSoftInk,
        onBackground = GlassInk,
        outlineVariant = Color(0x33000000),
    )
    val shape = RoundedCornerShape(GLASS_CORNER)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides GlassInk,
        ) {
            Column(
                modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(cream.background)
                    .border(1.dp, Color.White.copy(alpha = 0.5f), shape)
                    .drawBehind { drawRect(cream.strip, size = Size(CREAM_STRIP.toPx(), size.height)) }
                    .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
                    .padding(start = CREAM_STRIP + CARD_SIDE, end = CARD_SIDE, top = 12.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                header?.invoke()
                content()
                FeedCardSocial(onOpen)
            }
        }
    }
}

/**
 * The detail of a photo or a film is on black (fiche D1, retour du 26/11): no white tile there, the
 * card lies on the black, its texts white and cream.
 */
val LocalFeedDetailDark = staticCompositionLocalOf { false }

/** The cream of the soft texts on the black of a detail (prototype: #E9DFD0). */
val DetailCream = Color(0xFFE9DFD0)

@Composable
private fun DarkDetailCard(modifier: Modifier, header: (@Composable () -> Unit)?, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme.copy(onSurface = Color.White, onSurfaceVariant = DetailCream, onBackground = Color.White)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) {
            Column(
                modifier.fillMaxWidth().padding(horizontal = CARD_SIDE),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                header?.invoke()
                content()
            }
        }
    }
}

/** The side margin inside a card; a photo goes over it, edge to edge ([feedEdgeToEdge]). */
private val CARD_SIDE = 14.dp

/**
 * A photo of a card from edge to edge (prototype: 366 dp in a card of 368): it takes the side
 * margins of the card back.
 */
fun Modifier.feedEdgeToEdge(): Modifier = layout { measurable, constraints ->
    val side = CARD_SIDE.roundToPx()
    val wide = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * side else constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    val shown = (placeable.width - 2 * side).coerceAtLeast(0)
    layout(shown, placeable.height) { placeable.place(-side, 0) }
}

/**
 * The top of a card (prototype, .fh): who in bold and what, « **Alix** a publié 3 photos », then the
 * emoji of the kind of card and the time, « 📷 8 h 12 ». No pill of the module: the emoji says it.
 * [trailing] is the « ⋯ » of my own publication.
 */
@Composable
fun FeedHeader(
    member: Member?,
    name: String,
    action: String,
    emoji: String,
    time: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (member != null) MemberAvatar(member, size = 34.dp)
        Column(Modifier.weight(1f)) {
            val style = MaterialTheme.typography.bodyMedium.copy(fontSize = FamSize.Note, lineHeight = 19.sp)
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                    append(name)
                    pop()
                    if (action.isNotBlank()) append(" $action")
                },
                style = style,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text("$emoji $time", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

/** The module of a card, in a small pill of its color. */
@Composable
fun FeedLabel(label: String, tone: FeedTone) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = tone.label,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(FamRadius.SmallShape)
            .background(tone.labelBackground)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** « **Hugo** Champion ! », the last comment of a card, on one line (prototype: no colon). */
@Composable
fun FeedLastComment(name: String, text: String) {
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
            append(name)
            pop()
            append(" ")
            append(text.replace(Regex("\\s+"), " "))
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The orange of the day marks (prototype, .fd). */
private val DayOrange = Color(0xFFE8902F)

/** The brown of the inside of a day mark, on the photo as on the cream. */
private val DayBrown = Color(0xE63A2A1A)

/**
 * « ── (☀️) Aujourd'hui · mar. 24 nov. › ── » (prototype, .fnew.fd): a pill outlined in orange,
 * centered, the emoji of the day in an orange round, a short white line on each side. With [onOpen],
 * a touch opens the Planning on the day, said [spoken] (l'admin, 29/11), and « › » shows it.
 * The date always holds on one line (retour du 30/11, grande police) : when [label] does not fit, the
 * pill shows [fallback], then a smaller letter, never a word cut in two.
 */
@Composable
fun FeedDayHeader(
    label: String,
    emoji: String,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    spoken: String? = null,
    fallback: String? = null,
) {
    val glass = LocalFeedGlass.current
    // Manga: the lines of the day in ink on its paper (LocalPhotoInk).
    val line = if (glass) LocalPhotoInk.current ?: Color.White else MaterialTheme.colorScheme.outlineVariant
    val ring = specialAccent(DayOrange)
    val special = LocalSpecialLook.current
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.width(32.dp).height(2.dp).clip(FamRadius.Circle).background(line))
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(FamRadius.LargeShape)
                // Thèmes spéciaux: the dark of the theme inside, its accent around (the same pill).
                .background(specialDark(DayBrown))
                .border(BorderStroke(2.5.dp, ring), FamRadius.LargeShape)
                .then(
                    if (onOpen != null) {
                        Modifier
                            .clickable(role = Role.Button, onClick = onOpen)
                            .heightIn(min = 56.dp)
                            .clearAndSetSemantics {
                                contentDescription = spoken ?: label
                                role = Role.Button
                                heading()
                            }
                    } else {
                        Modifier.semantics(mergeDescendants = true) { heading() }
                    },
                )
                .padding(start = 5.dp, end = 16.dp, top = 5.dp, bottom = 5.dp),
        ) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(ring), contentAlignment = Alignment.Center) {
                fr.familia.app.core.ui.ModuleEmoji(emoji, FamSize.Body, Modifier.clearAndSetSemantics { })
            }
            Spacer(Modifier.width(10.dp))
            var step by remember(label, fallback) { mutableIntStateOf(0) }
            val fit = dayLabelFit(step, label, fallback)
            Text(
                fit.text,
                color = Color.White,
                fontSize = fit.size.sp,
                // DBZ and Manga write the day in their title font; Krokmou and Piraterie keep Nunito (too small).
                fontFamily = special?.takeIf { it.dayFont }?.titleFont,
                fontWeight = if (special?.dayFont == true) special.titleWeight else FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow && step < DAY_LABEL_LAST_STEP) step++ },
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onOpen != null) {
                Spacer(Modifier.width(10.dp))
                Text("›", color = Color.White, fontSize = FamSize.Title, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(32.dp).height(2.dp).clip(FamRadius.Circle).background(line))
    }
}

/** What a day pill writes at a step of [FeedDayHeader]: its text and its size in sp. */
data class DayLabelFit(val text: String, val size: Int)

/** The last step of [dayLabelFit]: past it, the pill ends with « … » rather than going to the line. */
const val DAY_LABEL_LAST_STEP = 2

/**
 * Step 0 is the whole label, then the [fallback] (or the label) at 16, then 14 sp: never under
 * 14 sp, the smallest text of the app (AUDIT-25, TRA-02).
 */
fun dayLabelFit(step: Int, label: String, fallback: String?): DayLabelFit {
    val short = fallback ?: label
    return when (step) {
        0 -> DayLabelFit(label, 16)
        1 -> DayLabelFit(short, 16)
        else -> DayLabelFit(short, 14)
    }
}
