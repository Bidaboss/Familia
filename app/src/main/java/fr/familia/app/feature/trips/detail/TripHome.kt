package fr.familia.app.feature.trips.detail

import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.isLargeText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.share.ShareButton
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.TripCountdown
import fr.familia.app.feature.trips.joinNames
import fr.familia.app.feature.trips.list.tripLength
import fr.familia.app.feature.trips.list.tripRangeEnds
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

/** The dark ink and the soft ink of the prototype (fiche F1 §6). */
private val Ink = Fam.Ink
private val InkSoft = Fam.InkSoft

/**
 * The top of the screen of a trip (fiche F1 §3): « Retour », the white pill with the name of the trip
 * and who goes, « Partager », « ? », then the bubble « Départ dans 252 nuits » (DESIGN-68 A: nights) and,
 * over the satellite map, the credit of the map. The round buttons keep 56 dp (the touch rule of the app).
 */
@Composable
internal fun TripHeader(
    trip: Trip,
    participants: List<String>,
    countdown: TripCountdown,
    onBack: () -> Unit,
    onEditTrip: (() -> Unit)?,
    onShare: (() -> Unit)?,
    showCredit: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WhiteRound { BackButton(onClick = onBack) }
            TitlePill(trip.title, participants, onEditTrip, Modifier.weight(1f))
            if (onShare != null) WhiteRound { ShareButton(onClick = onShare) }
            WhiteRound { HelpButton(ScreenHelp.TripDetail) }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            countdownBubbleText(countdown)?.let { text ->
                Box(
                    Modifier.heightIn(min = 36.dp).shadow(2.dp, FamRadius.CardShape).clip(FamRadius.CardShape).background(Color.White).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.weight(1f))
            if (showCredit) {
                // A dark shadow under the light text keeps it readable on any satellite tile (C4 of #588).
                Text(
                    stringResource(R.string.trip_map_credit),
                    fontSize = FamSize.Note,
                    color = Color(0xFFDBE7EF),
                    maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.weight(2f),
                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(0f, 1f), blurRadius = 4f)).inRunningFont(),
                )
            }
        }
    }
}

/**
 * AUDIT-10: the sheet at the whole screen covers the floating top; a thin bar under the status bar
 * keeps ← (leaves, 56 dp) and the name of the trip on one line, on the sky of the sheet, with the
 * pencil to change the trip and « ? ».
 */
@Composable
internal fun TripFullSheetBar(title: String, onBack: () -> Unit, onEditTrip: (() -> Unit)?) {
    val editLabel = stringResource(R.string.trip_edit_a11y)
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onClick = onBack)
        Text(
            title,
            fontFamily = titleFontFamily,
            fontSize = FamSize.Figure,
            fontWeight = FontWeight.Bold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() },
        )
        if (onEditTrip != null) {
            androidx.compose.material3.IconButton(onClick = onEditTrip, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = editLabel, tint = Ink)
            }
        }
        HelpButton(ScreenHelp.TripDetail)
    }
}

/** « Départ dans 252 nuits », « Demain, c'est le départ », « C'est le jour J », « Jour 2 sur 6 »; nothing once over. */
@Composable
private fun countdownBubbleText(countdown: TripCountdown): String? = when (countdown) {
    is TripCountdown.NightsBefore -> pluralStringResource(R.plurals.trip_bubble_nights, countdown.nights, countdown.nights)
    TripCountdown.Tomorrow -> stringResource(R.string.trip_countdown_tomorrow)
    TripCountdown.DepartureDay -> stringResource(R.string.trip_countdown_today)
    is TripCountdown.During -> stringResource(R.string.trip_countdown_during, countdown.day, countdown.of)
    TripCountdown.Over -> null
}

@Composable
private fun WhiteRound(content: @Composable () -> Unit) {
    Surface(shape = CircleShape, color = Color.White, contentColor = Ink, shadowElevation = 2.dp) { content() }
}

/** « Lisbonne ✎ » over « Camille, Inès et 1 autre » (E-4), in a white pill; it opens « Modifier le voyage ». */
@Composable
private fun TitlePill(title: String, participants: List<String>, onEditTrip: (() -> Unit)?, modifier: Modifier) {
    // VOA-08 (audit 18/12): the names are in the line of the people under the dates; the pill only counts
    // them, so no first name is cut twice.
    val names = pluralStringResource(R.plurals.trip_title_people, participants.size, participants.size)
    val everyone = joinNames(participants)
    val editLabel = stringResource(R.string.trip_edit_a11y)
    Surface(
        shape = FamRadius.Circle,
        color = Color.White.copy(alpha = 0.95f),
        contentColor = Ink,
        shadowElevation = 2.dp,
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Column(
            Modifier
                .then(if (onEditTrip != null) Modifier.clickable(role = Role.Button, onClickLabel = editLabel, onClick = onEditTrip) else Modifier)
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    title,
                    fontFamily = titleFontFamily,
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    // AUDIT-23: a long name goes on two lines, the pill taller; « … » only past them.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                )
                if (onEditTrip != null) Icon(Icons.Outlined.Edit, contentDescription = null, tint = InkSoft, modifier = Modifier.size(16.dp))
            }
            if (participants.isNotEmpty()) {
                Text(
                    names,
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    color = InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { contentDescription = everyone },
                )
            }
        }
    }
}

/**
 * « 30 août → 12 sept. 2027 ✎ » (page d'un voyage v1 A): the dates on one line (the days are in the
 * bar of the figures), the pencil in a white round at the right; it opens « Modifier le voyage » for who may.
 */
@Composable
internal fun TripDatesRow(trip: Trip, onEditTrip: (() -> Unit)?, modifier: Modifier = Modifier) {
    val (from, to) = tripRangeEnds(trip, weekday = false)
    val line = if (trip.startDate == trip.endDate) stringResource(R.string.trips_one_day_on, to) else stringResource(R.string.trip_dates_arrow, from, to)
    val editLabel = stringResource(R.string.trip_edit_a11y)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.CardShape)
            .then(if (onEditTrip != null) Modifier.clickable(role = Role.Button, onClickLabel = editLabel, onClick = onEditTrip) else Modifier)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 2 lines: at 200 % « 11 → 16 avril 2027 » lost its year (AUDIT-25, VOA-05).
        Text(line, fontSize = FamSize.Lead, fontWeight = FontWeight.Bold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (onEditTrip != null) {
            Icon(
                Icons.Outlined.Edit,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(48.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White).padding(13.dp),
            )
        }
    }
}

/** The rounds of those who go, side by side, then their names (F1 §5.4). */
@Composable
internal fun TripPeopleRow(people: List<Member>, names: List<String>, modifier: Modifier = Modifier) {
    if (names.isEmpty()) return
    val everyone = joinNames(names)
    Row(
        modifier.clearAndSetSemantics { contentDescription = everyone },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (people.isNotEmpty()) {
            Row {
                people.take(5).forEach { member ->
                    MemberAvatar(member, size = 36.dp, modifier = Modifier.border(2.dp, Color.White, CircleShape))
                }
            }
        }
        // VOA-08: never « … » in the middle of a first name: past 2 lines, the last names become « et 2 autres ».
        var shown by remember(names) { mutableIntStateOf(names.size) }
        val line = if (shown >= names.size) everyone else pluralStringResource(R.plurals.trip_people_more, names.size - shown, names.take(shown).joinToString(", "), names.size - shown)
        Text(
            line,
            fontSize = FamSize.Text,
            color = InkSoft,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow && shown > 1) shown-- },
        )
    }
}

/** « ✨ Avec l'IA » (règle 30, page d'un voyage v1 A): a small peach pill beside who goes, 56 dp to touch. */
@Composable
internal fun TripEnrichPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.trip_enrich_pill)
    Box(
        modifier.heightIn(min = 56.dp).clip(FamRadius.CardShape).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.heightIn(min = 36.dp).clip(FamRadius.CardShape).background(Fam.AccentPale)
                .border(1.5.dp, Ink, FamRadius.CardShape).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.trip_enrich_pill_short), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * « 🧳 Valise 8 », « 📄 Documents », « 🌍 À savoir », « 📷 Stories » and, without the globe, « 🗺️ Carte »
 * (page d'un voyage v1 A et C, accès à la story D): right under the top, two by two of equal width,
 * 12 dp apart, « Carte » alone on its line. All strictly the same (version B validée par l'admin le
 * 05/12): white, 56 dp, radius 28, an edge of 2 dp in the blue of Voyages, the label in 16 sp bold,
 * never cut (the button grows with the font). No blue fill: it would look chosen.
 */
@Composable
internal fun TripQuickButtons(tools: List<TripTool>, modifier: Modifier = Modifier) {
    if (tools.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tools.chunked(2).forEach { pills ->
            // One under the other in large text (AUDIT-25), the same height only on a line (AUDIT-34).
            SideBySide(Modifier.fillMaxWidth(), spacing = 12.dp, sameHeight = true) { item ->
                pills.forEach { tool -> QuickButton(tool, item) }
            }
        }
    }
}

private val QuickShape = RoundedCornerShape(28.dp)

@Composable
private fun QuickButton(tool: TripTool, modifier: Modifier) {
    // Fills the height of its line only side by side: stacked, each button keeps its own height (AUDIT-34).
    val stretch = if (isLargeText()) Modifier else Modifier.fillMaxHeight()
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(stretch)
                .heightIn(min = 56.dp)
                .clip(QuickShape)
                .background(Color.White)
                .border(2.dp, Fam.TripBlue, QuickShape)
                .clickable(role = Role.Button, onClick = tool.onClick)
                .semantics(mergeDescendants = true) { contentDescription = tool.description }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                tool.label,
                fontSize = FamSize.Body,
                fontWeight = FontWeight.Bold,
                color = Fam.Ink,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
            )
            tool.badge?.takeIf { it > 0 }?.let { count ->
                Box(
                    Modifier.padding(start = 8.dp).heightIn(min = 28.dp).widthIn(min = 28.dp).clip(CircleShape).background(Fam.TripNavy).padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(count.coerceAtMost(99).toString(), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
        }
        // The orange dot: a day to see or to complete (spec, DESIGN-4); the edge never changes.
        if (tool.dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 6.dp).size(12.dp).clip(CircleShape).background(Fam.Accent).border(2.dp, Color.White, CircleShape))
    }
}

/** A tool of the trip under « Le trajet » (F1 §5.6): a white bordered pill, 56 dp, with a [badge] count. */
internal data class TripTool(
    val label: String,
    val description: String,
    val onClick: () -> Unit,
    val badge: Int? = null,
    val dot: Boolean = false,
)

/** « 📷 Stories » on the page of a trip (récit 142): the screen, its dot, and the story of today for one who goes. */
class TripStoriesEntry(
    val onOpen: () -> Unit,
    val dot: Boolean,
    /** Null outside the trip or for who only follows. */
    val today: TodayStory?,
)

/** The card « Story du jour » of the page (maquette écran A). */
class TodayStory(
    /** The thumbnails of my photos of today, four at most shown. */
    val photoPaths: List<String>,
    val mine: Int,
    /** The first name of who began the story of today; null: none yet. */
    val startedBy: String?,
    /** True when I already added to it. */
    val added: Boolean,
    val onShare: () -> Unit,
)

/**
 * « Story du jour » (récit 142, maquette écran A): my photos of today, « 📷 Partager ma story » (or
 * « ＋ Ajouter mes photos » once it is begun), and how many I added today.
 */
@Composable
internal fun TodayStoryCard(story: TodayStory, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.story_today_title), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.semantics { heading() })
        if (story.photoPaths.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                story.photoPaths.take(4).forEachIndexed { i, path ->
                    Box(Modifier.weight(1f).aspectRatio(1f).clip(FamRadius.SmallShape)) {
                        fr.familia.app.core.photo.StorageImage(path = path, contentDescription = null, modifier = Modifier.fillMaxSize())
                        if (i == 3 && story.photoPaths.size > 4) {
                            Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                                Text("+${story.photoPaths.size - 3}", fontSize = FamSize.Lead, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }
                }
                repeat((4 - story.photoPaths.size).coerceAtLeast(0)) { Box(Modifier.weight(1f)) }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(FamRadius.Circle)
                .background(Fam.Ink)
                .clickable(role = Role.Button, onClick = story.onShare),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(if (story.startedBy == null) R.string.story_share_mine else R.string.story_add_mine),
                fontSize = FamSize.Body,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
        }
        val mine = pluralStringResource(R.plurals.story_today_mine, story.mine, story.mine)
        val state = story.startedBy?.let { stringResource(R.string.story_today_started, it) } ?: stringResource(R.string.story_today_none_yet)
        Text(
            "$mine · $state",
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            color = InkSoft,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The band that stays at the top of the sheet once the photo has gone up (page d'un voyage v1 A):
 * the name of the trip and « ✓ 13/13 » (its nights planned).
 */
@Composable
internal fun TripStickyBand(title: String?, planned: Int, total: Int, modifier: Modifier = Modifier) {
    // AUDIT-20: [title] null at the whole screen, where the bar at the top already says the name.
    if (title == null && total == 0) return
    Row(
        modifier
            .fillMaxWidth()
            .shadow(3.dp)
            .background(fr.familia.app.feature.trips.detail.TripPathColors.Sky)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (title != null) {
            Text(
                title,
                fontFamily = titleFontFamily,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (total > 0) PlannedPill(planned, total)
    }
}
