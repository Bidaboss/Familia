package fr.familia.app.feature.tales

import fr.familia.app.core.theme.FamRadius
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleLine
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.ageOn
import fr.familia.app.core.model.taleVoicesLeft
import fr.familia.app.core.model.taleWait
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inTitleFont
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.feature.feed.BandShadow
import fr.familia.app.feature.feed.GazetteAvatar
import fr.familia.app.feature.feed.GazetteBand
import fr.familia.app.feature.feed.GazetteLabel
import fr.familia.app.feature.feed.GazetteTile
import fr.familia.app.feature.feed.LocalGazettePalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/*
 * « L'histoire sans fin » dans la gazette (récits 158, 158 ter ; maquette histoire-sans-fin-FIGE-v6,
 * états H à M). Two tiles made by Familia, with the light blue band of the automatic tiles (spec
 * tuiles v2 §4) and the dragon: the story being written (no J'aime nor Commenter, a single action),
 * then the story revealed (its sentences, a touch tells who wrote one, the foot of 19/12). The same
 * tiles go in the menu of the story (PR 3).
 */

/** The orange edge of a card that waits for my answer (R2). */
private val WaitsEdge = Fam.Waits

/** Sentences shown in the gazette before « Lire toute l'histoire » (3 at 200 %). */
const val TALE_TILE_LINES = 8
const val TALE_TILE_LINES_HUGE = 3

/** What the tile of a story being written lets me do. */
class TaleTileActions(
    /** « Écrire la suite »: the volet D. */
    val onWrite: () -> Unit = {},
    /**
     * « Passer à la fin » from « ⋯ » of the band, then the common confirmation: the admin principal
     * alone, from 2 sentences (concours de fins, FIN-5); null: not offered. Who began it has no
     * button of their own anymore.
     */
    val onSkipToEnd: (() -> Unit)? = null,
)

/** « dim. 27 déc. »: the day it shows, never cut across two lines (U+00A0, audit design 21/12). */
fun taleDayLabel(at: Instant): String = frenchDate(at, "EEE d MMM").replace(' ', '\u00A0')

/** « 27 DÉC. »: the yellow label of a revealed story. */
fun taleDateLabel(at: Instant): String = frenchDate(at, "d MMM").uppercase(Locale.FRANCE)

/**
 * The band of the two tiles: blue, « L'histoire sans fin » in 19 sp, the yellow [label] (never cut; none: the title alone),
 * the dragon. The label goes under the title when the three do not hold on one line (measured, not
 * a threshold): in the menu, at 130 % and 200 %. [onMenu]: « ⋯ » of 56 for the admin principal.
 */
@Composable
fun TaleBand(label: String?, band: GazetteBand = GazetteBand.Auto, menu: (@Composable () -> Unit)? = null) {
    val title = stringResource(R.string.tale_title)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(band.color)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = if (menu != null) 0.dp else 10.dp, top = 8.dp, bottom = 8.dp)) {
            if (label != null) {
                TitleAndLabel(title, label, Modifier.weight(1f))
            } else {
                Text(title, style = TextStyle(fontSize = FamSize.Band, lineHeight = 23.sp, fontWeight = FontWeight.Black, shadow = BandShadow, color = Fam.OnDark).inTitleFont(), modifier = Modifier.weight(1f))
            }
            Image(
                painterResource(R.drawable.ic_histoire_sans_fin),
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp).size(34.dp).clearAndSetSemantics { },
            )
            menu?.invoke()
        }
    }
}

/** The title and its label side by side when both fit, else the label under the title. */
@Composable
private fun TitleAndLabel(title: String, label: String, modifier: Modifier) {
    val titleStyle = TextStyle(fontSize = FamSize.Band, lineHeight = 23.sp, fontWeight = FontWeight.Black, shadow = BandShadow, color = Fam.OnDark).inTitleFont()
    Layout(
        content = {
            Text(title, style = titleStyle)
            GazetteLabel(label)
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val (titleM, labelM) = measurables
        val oneLine = titleM.maxIntrinsicWidth(constraints.maxHeight) + gap + labelM.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val labelP = labelM.measure(loose)
        if (oneLine) {
            val titleP = titleM.measure(loose.copy(maxWidth = (constraints.maxWidth - labelP.width - gap).coerceAtLeast(0)))
            val height = maxOf(titleP.height, labelP.height)
            layout(constraints.maxWidth, height) {
                titleP.place(0, (height - titleP.height) / 2)
                labelP.place(titleP.width + gap, (height - labelP.height) / 2)
            }
        } else {
            val titleP = titleM.measure(loose)
            val spacing = 6.dp.roundToPx()
            layout(constraints.maxWidth, titleP.height + spacing + labelP.height) {
                titleP.place(0, 0)
                labelP.place(0, titleP.height + spacing)
            }
        }
    }
}

/**
 * Two buttons side by side only when both labels hold in half the width (measured), else one under
 * the other on the whole width (maquette J, P, Q).
 */
@Composable
fun TalePair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit, modifier: Modifier = Modifier, spacing: Dp = 10.dp) {
    Layout(
        content = {
            first(Modifier)
            second(Modifier)
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val half = (constraints.maxWidth - gap) / 2
        val fits = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        if (fits) {
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(half).copy(minHeight = 0, maxHeight = constraints.maxHeight)) }
            val height = placeables.maxOf { it.height }
            layout(constraints.maxWidth, height) {
                placeables[0].place(0, (height - placeables[0].height) / 2)
                placeables[1].place(half + gap, (height - placeables[1].height) / 2)
            }
        } else {
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(constraints.maxWidth).copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
            layout(constraints.maxWidth, placeables[0].height + gap + placeables[1].height) {
                placeables[0].place(0, 0)
                placeables[1].place(0, placeables[0].height + gap)
            }
        }
    }
}

/**
 * Whether the story waits for me: my sentence, my end (or that of a child of [kidIds] I write for),
 * my vote; in « À répondre », with the orange edge (R, R2; concours de fins D, H).
 */
fun taleWaitsForMe(tale: Tale, mine: TaleMine?, kidIds: List<String> = emptyList()): Boolean = when (tale.status) {
    TaleStatus.Open -> taleWait(tale.count, mine) == 0 && mine?.skipped != true
    TaleStatus.Ending -> mine?.skippedEnd != true && taleVoicesLeft(tale, mine, kidIds).isNotEmpty()
    TaleStatus.Voting -> mine?.skippedVote != true && taleVoicesLeft(tale, mine, kidIds).isNotEmpty()
    TaleStatus.Revealed -> false
}

/** « Jules », « Jules, Inès »: my own end or vote is given, those of these children are left; else null. */
fun taleKidsLeft(tale: Tale, mine: TaleMine?, kids: List<Member>): String? {
    val left = taleVoicesLeft(tale, mine, kids.map { it.id })
    return if (null in left) null else kids.filter { it.id in left }.joinToString(", ") { it.firstName }.ifEmpty { null }
}

private val Paris: ZoneId = ZoneId.of("Europe/Paris")

/** Today in Paris, the day the times of a story are told from. */
fun taleToday(): LocalDate = LocalDate.now(Paris)

/**
 * « demain 9 h », « 9 h », « lun. 28 déc. 9 h » (and « demain à 9 h » with [withA]): when a time of the
 * story ends, every time at 9 h in Paris.
 */
@Composable
fun taleWhen(at: Instant, today: LocalDate, withA: Boolean = false): String {
    val day = at.atZone(Paris).toLocalDate()
    return when (day) {
        today -> stringResource(if (withA) R.string.tale_when_today_at else R.string.tale_when_today)
        today.plusDays(1) -> stringResource(if (withA) R.string.tale_when_tomorrow_at else R.string.tale_when_tomorrow)
        else -> stringResource(if (withA) R.string.tale_when_day_at else R.string.tale_when_day, taleDayLabel(at))
    }
}

/** The yellow label of the band: « 27 PHRASES », « LA FIN », « LE VOTE »; none at 200 % (the bookmark says it). */
@Composable
fun taleBandLabel(tale: Tale): String? {
    if (isVeryLargeText()) return null
    val label = when (tale.status) {
        TaleStatus.Ending -> stringResource(R.string.tale_label_end)
        TaleStatus.Voting -> stringResource(R.string.tale_label_vote)
        else -> pluralStringResource(R.plurals.tale_sentences_label, tale.count, tale.count)
    }
    return label.uppercase(Locale.FRANCE)
}

/**
 * The tile of the story being written (H, I, J, R2; marque-page, maquette tuile-histoire-FIGE-v2):
 * the bookmark of the hidden sentences, the two last ones in serif italic, then a single action.
 * [readOnly] (« Voir comme »): the buttons greyed.
 */
@Composable
fun TaleOpenTile(
    tale: Tale,
    mine: TaleMine?,
    actions: TaleTileActions,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    /** The children without the app I write for: their ends and votes count as mine (concours de fins). */
    kids: List<Member> = emptyList(),
    today: LocalDate = taleToday(),
) {
    val kidIds = kids.map { it.id }
    val waits = taleWaitsForMe(tale, mine, kidIds) && !readOnly
    val edge = if (waits) Modifier.border(3.dp, WaitsEdge, RoundedCornerShape(26.dp)) else Modifier
    // At 200 % the bookmark already says it: the band keeps its title alone (maquette v2, état 4).
    val label = taleBandLabel(tale)
    GazetteTile(
        band = {
            TaleBand(label, menu = actions.onSkipToEnd?.takeIf { tale.writing }?.let { skip -> { AdminMenu(skip, readOnly) } })
        },
        onOpen = onOpen,
        modifier = modifier.then(edge),
    ) {
        TaleOpenBody(tale, mine, kidIds, today)
        TaleOpenFoot(tale, mine, actions, readOnly, kids)
    }
}

@Composable
private fun AdminMenu(onSkipToEnd: () -> Unit, readOnly: Boolean) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.tale_menu_a11y)
    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .semantics { contentDescription = label }
                .clickable(role = Role.Button, onClickLabel = label) { open = true },
        ) {
            Text("⋯", color = Fam.OnDark, fontSize = FamSize.Heading, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.tale_admin_skip), fontSize = FamSize.Body) },
                leadingIcon = { Icon(TaleQuillPicto, contentDescription = null, tint = Fam.Ink, modifier = Modifier.size(22.dp)) },
                enabled = !readOnly,
                onClick = {
                    open = false
                    onSkipToEnd()
                },
                modifier = Modifier.heightIn(min = 56.dp),
            )
        }
    }
}

/**
 * The body of the story being written: the bookmark while at least one sentence stays hidden, the
 * two last sentences, and « Se dévoile dim. 27 déc. » only without the bookmark (it says the day).
 * TalkBack hears it at once.
 */
@Composable
fun TaleOpenBody(tale: Tale, mine: TaleMine?, kidIds: List<String> = emptyList(), today: LocalDate = taleToday()) {
    val palette = LocalGazettePalette.current
    val hidden = taleHiddenCount(tale)
    val mark = taleMark(tale, mine, kidIds, hidden, today)
    val spoken = stringResource(R.string.tale_open_a11y, pluralStringResource(R.plurals.tale_sentences, tale.count, tale.count), tale.shown.joinToString(" "))
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (mark != null) TaleMarkBox(mark)
        TaleRecentText(tale, palette.text, Fam.TaleSoft)
        if (mark == null) Text(taleStatus(tale, mine), color = palette.softText, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
    }
}

/** What the bookmark says: its picto, its title, its line under. */
data class TaleMark(val picto: ImageVector, val title: String, val detail: String?)

/**
 * The bookmark of each time (concours de fins A to J): the hidden sentences, the countdown from the
 * 27th (the bell), « Demain, on écrit la fin » (the bell), the ends to write (the bookmark), the vote
 * (the urn). Null when nothing is hidden yet while sentences are written.
 */
@Composable
fun taleMark(tale: Tale, mine: TaleMine?, kidIds: List<String>, hidden: Int, today: LocalDate): TaleMark? {
    val secret = hidden.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tale_bookmark_until, it, it) }
    return when (tale.status) {
        TaleStatus.Open -> {
            val countdown = tale.countdown
            when {
                countdown != null -> TaleMark(TaleBellPicto, pluralStringResource(R.plurals.tale_countdown, countdown, countdown), secret)
                tale.endsTomorrow -> TaleMark(TaleBellPicto, stringResource(R.string.tale_ends_tomorrow), stringResource(R.string.tale_ends_tomorrow_detail))
                hidden > 0 -> TaleMark(
                    TaleBookmarkPicto,
                    pluralStringResource(R.plurals.tale_bookmark, hidden, hidden),
                    tale.revealAt?.let { stringResource(R.string.tale_bookmark_reveal, taleDayLabel(it)) },
                )
                else -> null
            }
        }
        TaleStatus.Ending -> {
            val until = tale.votingAt?.let { stringResource(R.string.tale_ending_until, taleWhen(it, today)) }
            val ends = tale.endsCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.tale_ends, it, it) }
            val detail = if (until != null && ends != null) stringResource(R.string.tale_with_count, until, ends) else until ?: ends
            TaleMark(TaleBookmarkPicto, stringResource(R.string.tale_ending_title), detail)
        }
        TaleStatus.Voting -> {
            val n = tale.ends.size.takeIf { it > 0 } ?: tale.endsCount
            val voted = taleVoicesLeft(tale, mine, kidIds).isEmpty()
            val detail = tale.revealAt?.let {
                if (voted) stringResource(R.string.tale_voted_until, taleWhen(it, today, withA = true)) else stringResource(R.string.tale_voting_until, taleWhen(it, today))
            }
            TaleMark(TaleUrnPicto, pluralStringResource(R.plurals.tale_voting_title, n, n), detail)
        }
        TaleStatus.Revealed -> null
    }
}

/** The bookmark box: sand, a thin edge, its drawn picto, its title and line; not touchable. */
@Composable
fun TaleMarkBox(mark: TaleMark) {
    val title = mark.title
    val day = mark.detail
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Fam.Bookmark)
            .border(1.dp, Fam.BookmarkEdge, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = listOfNotNull(title, day).joinToString(". ") },
    ) {
        val side = with(LocalDensity.current) { 20.sp.toDp() }
        Icon(mark.picto, contentDescription = null, tint = Fam.BookmarkInk, modifier = Modifier.padding(top = 1.dp).size(side))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = Fam.BookmarkInk, fontSize = FamSize.Note, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold)
            if (day != null) Text(day, color = Fam.BookmarkInk, fontSize = FamSize.Note, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The sentences still hidden: all but the last ones one reads (the bookmark shows from 1). */
fun taleHiddenCount(tale: Tale): Int = (tale.count - tale.shown.size.coerceAtLeast(1)).coerceAtLeast(0)

/**
 * The two last sentences of the story being written (l'admin, 20/12), in one quote and serif italic,
 * the oldest first: the one before in [soft] and 17 sp, the last one in [ink], bold and 20 sp, so it
 * stays the one to follow.
 */
@Composable
fun TaleRecentText(tale: Tale, ink: Color, soft: Color) {
    val shown = tale.shown
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEachIndexed { i, sentence ->
            val last = i == shown.lastIndex
            val text = (if (i == 0) "«\u00A0" else "") + sentence + (if (last) "\u00A0»" else "")
            Text(
                text,
                style = if (last) {
                    TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = FamSize.Figure, lineHeight = 27.sp, fontWeight = FontWeight.Bold)
                } else {
                    TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = FamSize.Lead, lineHeight = 23.sp)
                },
                color = if (last) ink else soft,
            )
        }
    }
}

/** « Se dévoile dim. 27 déc. », « Ta phrase · se dévoile … », « Tu l'as lancée · se dévoile … ». */
@Composable
fun taleStatus(tale: Tale, mine: TaleMine?): String {
    val day = tale.revealAt?.let { taleDayLabel(it) }.orEmpty()
    return when {
        mine?.lastAt != null && mine.lastAt == tale.count -> stringResource(R.string.tale_status_mine, day)
        mine?.started == true -> stringResource(R.string.tale_status_started, day)
        else -> stringResource(R.string.tale_status, day)
    }
}

/** The single action of the story being written, or the calm line of the two last authors (I). */
@Composable
fun TaleOpenFoot(tale: Tale, mine: TaleMine?, actions: TaleTileActions, readOnly: Boolean, kids: List<Member> = emptyList()) {
    when (tale.status) {
        TaleStatus.Ending -> return TaleEndingFoot(mine, actions, readOnly, kids, taleVoicesLeft(tale, mine, kids.map { it.id }).isNotEmpty(), taleKidsLeft(tale, mine, kids))
        TaleStatus.Voting -> return TaleVotingFoot(actions, readOnly, taleVoicesLeft(tale, mine, kids.map { it.id }).isEmpty(), kids.isNotEmpty(), taleKidsLeft(tale, mine, kids))
        TaleStatus.Revealed -> return
        TaleStatus.Open -> Unit
    }
    val wait = taleWait(tale.count, mine)
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val writeLabel = stringResource(if (tale.countdown == 1) R.string.tale_write_last else R.string.tale_write)
        val write = @Composable { m: Modifier -> FamButton(writeLabel, onClick = actions.onWrite, modifier = m.fillMaxWidth(), enabled = !readOnly, icon = TaleQuillPicto) }
        if (wait > 0) TaleWaitLine(wait) else write(Modifier)
    }
}

/**
 * The foot while the ends are written (D, F): « Écrire ma fin » while a voice of mine has none, then
 * « Ta fin · personne d'autre ne la voit » (and the end of each child I wrote for) and « Modifier ma
 * fin » in outline. The ends are read on my phone only.
 */
@Composable
private fun TaleEndingFoot(mine: TaleMine?, actions: TaleTileActions, readOnly: Boolean, kids: List<Member>, left: Boolean, kidsLeft: String?) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        mine?.end?.let { TaleOwnEnd(stringResource(R.string.tale_my_end), it) }
        kids.forEach { kid -> mine?.kids?.get(kid.id)?.end?.let { TaleOwnEnd(stringResource(R.string.tale_kid_end, kid.firstName), it) } }
        if (left) {
            FamButton(if (kidsLeft != null) stringResource(R.string.tale_write_end_kid, kidsLeft) else stringResource(R.string.tale_write_end), onClick = actions.onWrite, modifier = Modifier.fillMaxWidth(), enabled = !readOnly, icon = TaleQuillPicto)
        } else {
            FamButton(stringResource(R.string.tale_edit_end), onClick = actions.onWrite, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary, enabled = !readOnly, icon = TaleQuillPicto)
        }
    }
}

/** « Ta fin · personne d'autre ne la voit », then the end in serif: white, the sand edge (F). */
@Composable
fun TaleOwnEnd(title: String, end: String) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Fam.Surface)
            .border(1.5.dp, Fam.BookmarkEdge, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { },
    ) {
        Text(title, color = Fam.BookmarkInk, fontSize = FamSize.Note, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 4.dp))
        Text(end, style = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Text, lineHeight = 23.sp), color = Fam.Ink)
    }
}

/**
 * The foot of the vote (H, J): « Choisir la meilleure fin » while a voice of mine has not voted, then
 * the soft green « Ton vote est enregistré. Il reste secret. » and « Changer mon vote » in outline.
 * Never a partial result.
 */
@Composable
private fun TaleVotingFoot(actions: TaleTileActions, readOnly: Boolean, voted: Boolean, withKids: Boolean, kidsLeft: String?) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (voted) {
            TaleVotedLine(stringResource(if (withKids) R.string.tale_voted_kids else R.string.tale_voted))
            FamButton(stringResource(R.string.tale_change_vote), onClick = actions.onWrite, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary, enabled = !readOnly, icon = TaleUrnPicto)
        } else {
            // Mine is given, a child's is left: both said, or the same button looks like a vote lost.
            if (kidsLeft != null) TaleVotedLine(stringResource(R.string.tale_voted))
            FamButton(if (kidsLeft != null) stringResource(R.string.tale_choose_kid, kidsLeft) else stringResource(R.string.tale_choose_end), onClick = actions.onWrite, modifier = Modifier.fillMaxWidth(), enabled = !readOnly, icon = TaleUrnPicto)
        }
    }
}

/** « Ton vote est enregistré. Il reste secret. »: pale green, the drawn tick; not touchable. */
@Composable
fun TaleVotedLine(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Fam.VotedPale)
            .border(1.dp, Fam.VotedEdge, shape)
            .padding(12.dp)
            .semantics(mergeDescendants = true) { },
    ) {
        val side = with(LocalDensity.current) { 20.sp.toDp() }
        Icon(TaleTickPicto, contentDescription = null, tint = Fam.VotedInk, modifier = Modifier.size(side))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Fam.VotedInk, fontSize = FamSize.Note, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** « Tu pourras écrire après 2 autres phrases. »: the calm blue box, the drawn hourglass, in the place of the button; not touchable. */
@Composable
fun TaleWaitLine(wait: Int) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Fam.WaitPale)
            .border(1.dp, Fam.WaitEdge, shape)
            .padding(12.dp),
    ) {
        val side = with(LocalDensity.current) { 20.sp.toDp() }
        Icon(TaleHourglassPicto, contentDescription = null, tint = Fam.WaitInk, modifier = Modifier.size(side))
        Spacer(Modifier.width(10.dp))
        Text(pluralStringResource(R.plurals.tale_wait, wait, wait), color = Fam.WaitInk, fontSize = FamSize.Note, lineHeight = 19.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * The tile of a revealed story (K, L, and the detail M with [inDetail]): « Elle est prête ! 9 phrases,
 * 6 auteurs. Touche une phrase pour voir qui l'a écrite. », then the sentences in serif; a touch opens
 * the author under the sentence, another closes it. In the gazette, 8 sentences at most (3 at 200 %)
 * then « Lire toute l'histoire (n phrases) › » ([onReadAll]). [foot]: the foot of 19/12, as it is.
 */
@Composable
fun TaleRevealedTile(
    tale: Tale,
    members: List<Member>,
    today: LocalDate,
    inDetail: Boolean,
    onReadAll: (() -> Unit)?,
    modifier: Modifier = Modifier,
    band: GazetteBand = GazetteBand.Auto,
    /** The admin principal hides a sentence (« ⋯ » on the sentence, in the detail only). */
    onHide: ((Int) -> Unit)? = null,
    intro: String? = null,
    shownMax: Int? = null,
    readAllLabel: String? = null,
    /** The sentences already open (captures of the maquette L); a touch opens or closes the others. */
    openedAtFirst: Set<Int> = emptySet(),
    foot: @Composable () -> Unit = {},
) {
    val label = taleDateLabel(tale.revealedAt ?: tale.startedAt ?: Instant.EPOCH)
    GazetteTile(band = { TaleBand(label, band) }, onOpen = null, modifier = modifier) {
        TaleRevealedBody(tale, members, today, inDetail, onReadAll, onHide, intro, shownMax, readAllLabel, openedAtFirst)
        foot()
    }
}

@Composable
fun TaleRevealedBody(
    tale: Tale,
    members: List<Member>,
    today: LocalDate,
    inDetail: Boolean,
    onReadAll: (() -> Unit)?,
    onHide: ((Int) -> Unit)? = null,
    intro: String? = null,
    shownMax: Int? = null,
    readAllLabel: String? = null,
    openedAtFirst: Set<Int> = emptySet(),
) {
    val palette = LocalGazettePalette.current
    // Nothing is kept: the tile comes back closed at the next opening.
    var opened by remember(tale.id) { mutableStateOf(openedAtFirst) }
    var all by rememberSaveable(tale.id) { mutableStateOf(false) }
    // The « Fin » waits for the whole story (GAZ-114): in the gazette it would be read before the middle.
    val endWaits = !inDetail && tale.end != null && onReadAll != null
    val limit = shownMax ?: if (isVeryLargeText() || tale.end != null) TALE_TILE_LINES_HUGE else TALE_TILE_LINES
    val shown = if (inDetail) tale.lines else tale.lines.take(limit)
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
        val sentences = pluralStringResource(R.plurals.tale_sentences, tale.count, tale.count)
        val authors = pluralStringResource(R.plurals.tale_authors, tale.authorCount, tale.authorCount)
        val ready = if (tale.endsTotal > 1) {
            stringResource(R.string.tale_ready_help_ends, sentences, authors, pluralStringResource(R.plurals.tale_ends, tale.endsTotal, tale.endsTotal))
        } else {
            stringResource(R.string.tale_ready_help, sentences, authors)
        }
        Text(
            intro ?: ready,
            color = palette.softText,
            fontSize = FamSize.Text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        shown.forEachIndexed { index, line ->
            if (index > 0) DottedRule()
            TaleSentence(
                index = index,
                line = line,
                tale = tale,
                members = members,
                today = today,
                open = all || index in opened,
                onToggle = { opened = if (index in opened) opened - index else opened + index },
                onHide = onHide?.takeIf { inDetail && !line.hidden }?.let { hide -> { hide(index) } },
            )
        }
        if (!inDetail && (tale.lines.size > shown.size || endWaits) && onReadAll != null) {
            TaleLink(readAllLabel ?: if (endWaits) stringResource(R.string.tale_read_with_end) else if (isVeryLargeText()) stringResource(R.string.tale_read_all_short) else stringResource(R.string.tale_read_all, tale.lines.size), null, onReadAll)
        }
        // The end chosen by the family, last of the story, after every sentence.
        tale.end?.takeIf { !endWaits }?.let { end ->
            TaleChosenEnd(end, tale, members, today, open = all || TALE_END_OPEN in opened) {
                opened = if (TALE_END_OPEN in opened) opened - TALE_END_OPEN else opened + TALE_END_OPEN
            }
        }
        if (inDetail) {
            TaleLink(stringResource(if (all) R.string.tale_hide_authors else R.string.tale_show_authors), all) { all = !all; if (!all) opened = emptySet() }
        }
    }
    if (tale.otherEnds.isNotEmpty() && !endWaits) {
        TaleOtherEnds(tale, members, today, all, opened) { index -> opened = if (index in opened) opened - index else opened + index }
    }
}

/**
 * The ends among the places opened ([TaleRevealedTile]'s openedAtFirst, captures): the chosen end;
 * « Les autres fins » unfolded; the other end n is TALE_OTHER_ENDS_OPEN + n (from 1). Never a sentence.
 */
const val TALE_END_OPEN = -1
const val TALE_OTHER_ENDS_OPEN = 10_000

/**
 * The « Fin » block (maquette L, M): the sand of the bookmark with its thin edge, « Fin » in Fredoka
 * between two rules, the end in serif italic bold, « La fin choisie par la famille ». A touch tells
 * who wrote it, like a sentence; no trophy, no number of votes. TalkBack: « Fin de l'histoire,
 * choisie par la famille ».
 */
@Composable
private fun TaleChosenEnd(end: TaleLine, tale: Tale, members: List<Member>, today: LocalDate, open: Boolean, onToggle: () -> Unit) {
    val shape = FamRadius.CardShape
    val author = members.firstOrNull { it.id == end.authorId }
    val who = taleAuthorLabel(end, tale, author, today, markStarter = false)
    val spoken = if (open) stringResource(R.string.tale_chosen_open_a11y, who) else stringResource(R.string.tale_chosen_a11y)
    Column(
        Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Fam.Bookmark)
            .border(1.dp, Fam.BookmarkEdge, shape)
            .then(if (open) Modifier.border(1.5.dp, Fam.FaitTrait, shape) else Modifier)
            .clickable(onClick = onToggle)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "$spoken. ${end.text}"
            }
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(1.5.dp).background(Fam.BookmarkRule))
            Text(
                stringResource(R.string.tale_end_tag),
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = FamSize.Figure, letterSpacing = 1.sp).inTitleFont(),
                color = Fam.BookmarkInk,
            )
            Box(Modifier.weight(1f).height(1.5.dp).background(Fam.BookmarkRule))
        }
        Text(
            end.text,
            style = TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = FamSize.Title, lineHeight = 25.sp),
            color = Fam.Ink,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
        )
        if (open) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                GazetteAvatar(author, end.authorName, size = 32.dp, rim = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(who, color = Fam.FaitEncre, fontSize = FamSize.Text, fontWeight = FontWeight.Black)
            }
        }
        Text(
            stringResource(R.string.tale_end_chosen),
            color = Fam.BookmarkInk,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * « Les autres fins (4) », folded on a line of 56 under a rule (maquette L); a touch unfolds them in
 * place (M), mixed, without a rank. A touch on one tells who wrote it, like a sentence.
 */
@Composable
private fun TaleOtherEnds(tale: Tale, members: List<Member>, today: LocalDate, all: Boolean, opened: Set<Int>, onToggle: (Int) -> Unit) {
    var unfolded by rememberSaveable(tale.id) { mutableStateOf(TALE_OTHER_ENDS_OPEN in opened || all) }
    val palette = LocalGazettePalette.current
    val shown = stringResource(R.string.tale_menu_rules_shown)
    val hidden = stringResource(R.string.tale_menu_rules_hidden)
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { unfolded = !unfolded }
                .semantics { stateDescription = if (unfolded) shown else hidden }
                .padding(horizontal = 16.dp),
        ) {
            Text(stringResource(R.string.tale_other_ends, tale.otherEnds.size), color = Fam.BandBlue, fontSize = FamSize.Text, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text(if (unfolded) "⌃" else "⌄", color = Fam.BandBlue, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
        }
        if (unfolded) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)) {
                tale.otherEnds.forEachIndexed { index, end ->
                    if (index > 0) DottedRule()
                    val at = TALE_OTHER_ENDS_OPEN + 1 + index
                    TaleSentence(
                        index = index,
                        line = end,
                        tale = tale,
                        members = members,
                        today = today,
                        open = all || at in opened,
                        onToggle = { onToggle(at) },
                        onHide = null,
                        isEnd = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun DottedRule() {
    val color = LocalGazettePalette.current.rule
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            },
    )
}

/** « Lire toute l'histoire (9 phrases) › », « 👀 Montrer tous les auteurs »: 56 high. */
@Composable
private fun TaleLink(text: String, on: Boolean?, onClick: () -> Unit) {
    val state = when (on) {
        true -> stringResource(R.string.tale_authors_shown)
        false -> stringResource(R.string.tale_authors_hidden)
        null -> null
    }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier),
    ) {
        Text(text, color = Fam.BandBlue, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold)
    }
}

/**
 * One revealed sentence: a zone of 48 at least, a button for TalkBack (« Phrase 2, touche pour voir
 * qui l'a écrite »). Open: the « déjà fait » cream, the terracotta edge, the avatar 32 and the name.
 */
@Composable
private fun TaleSentence(
    index: Int,
    line: TaleLine,
    tale: Tale,
    members: List<Member>,
    today: LocalDate,
    open: Boolean,
    onToggle: () -> Unit,
    onHide: (() -> Unit)?,
    /** One of « Les autres fins »: « Fin 2 » for TalkBack, never « a lancé l'histoire ». */
    isEnd: Boolean = false,
) {
    val palette = LocalGazettePalette.current
    if (line.hidden) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
            Text(stringResource(R.string.tale_line_hidden), color = palette.softText, fontSize = FamSize.Text, fontStyle = FontStyle.Italic)
        }
        return
    }
    val author = members.firstOrNull { it.id == line.authorId }
    val who = taleAuthorLabel(line, tale, author, today, markStarter = !isEnd)
    val shape = FamRadius.SmallShape
    val spoken = when {
        isEnd && open -> stringResource(R.string.tale_other_end_open_a11y, index + 1, who)
        isEnd -> stringResource(R.string.tale_other_end_a11y, index + 1)
        open -> stringResource(R.string.tale_line_open_a11y, index + 1, who)
        else -> stringResource(R.string.tale_line_a11y, index + 1)
    }
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clip(shape)
                .then(if (open) Modifier.background(Fam.Fait).border(1.5.dp, Fam.FaitTrait, shape) else Modifier)
                .clickable(onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "$spoken. ${line.text}"
                }
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(line.text, style = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Title, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold), color = palette.text)
            if (open) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    GazetteAvatar(author, line.authorName, size = 32.dp, rim = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(who, color = Fam.FaitEncre, fontSize = FamSize.Text, fontWeight = FontWeight.Black)
                }
            }
        }
        if (onHide != null) {
            HideMenu(onHide)
        }
    }
}

@Composable
private fun HideMenu(onHide: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.tale_hide_line)
    Box {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(56.dp).semantics { contentDescription = label }.clickable(role = Role.Button, onClickLabel = label) { open = true },
        ) {
            Text("⋯", color = LocalGazettePalette.current.softText, fontSize = FamSize.Heading, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.tale_hide_line), fontSize = FamSize.Body) },
                onClick = {
                    open = false
                    onHide()
                },
                modifier = Modifier.heightIn(min = 56.dp),
            )
        }
    }
}

/** « Noé », « Jules, 7 ans », « Écrit pour Jules par Inès », « Camille · a lancé l'histoire ». */
@Composable
fun taleAuthorLabel(line: TaleLine, tale: Tale, author: Member?, today: LocalDate, markStarter: Boolean = true): String {
    val name = author?.firstName ?: line.authorName
    val base = when {
        line.byId != null -> stringResource(R.string.tale_written_for, name, line.byName)
        author != null && author.profile != MemberProfile.Adult -> ageOn(author, today)?.let { pluralStringResource(R.plurals.tale_child_age, it, name, it) } ?: name
        else -> name
    }
    return if (markStarter && line.authorId == tale.starterId && line.byId == null) stringResource(R.string.tale_started_by, base) else base
}
