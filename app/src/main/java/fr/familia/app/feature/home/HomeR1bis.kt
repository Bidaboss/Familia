package fr.familia.app.feature.home

import fr.familia.app.core.ui.form.RsvpChoices
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.theme.PhotoSectionShadow
import fr.familia.app.core.theme.PhotoSectionText
import fr.familia.app.core.theme.LocalPhotoTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.SectionLabel
import fr.familia.app.core.ui.dayShortLabel
import fr.familia.app.core.ui.dayTitle
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.isLargeText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius

/** The colors of the three families of modules (R1 bis, §1): the pill, its pale background, its text. */
internal data class ToneColors(val pill: Color, val pale: Color, val text: Color)

internal fun toneColors(tone: DayTone): ToneColors = when (tone) {
    DayTone.Organise -> ToneColors(Color(0xFFC9B8F5), FamPastels[3], Fam.MentionDeep)
    DayTone.Party -> ToneColors(Color(0xFFF9B99A), Fam.AccentPale, Fam.Ink)
}

/** What the new Accueil opens, beside [HomeActions]. */
class HomeR1bisActions(
    val onAnswer: (eventId: String, status: RsvpStatus) -> Unit = { _, _ -> },
    val onOpenAll: () -> Unit = {},
)

/**
 * The Accueil of the R1 bis presentation (spec DESIGN du 17/11, §2), from top to bottom: the frise of
 * the 7 days, the chosen day, « À faire » with its buttons on the cards, the good news and the
 * challenge of the month side by side, « En ce moment » during a trip. « Tout Familia » stays fixed at
 * the bottom, just above the tabs, always in sight (l'admin, 17/11); « Où je suis » is in « + ». At
 * most 4 blocks between the frise and that bar. The greeting, « + », « ? » and the avatar are in the
 * bar above.
 */
@Composable
fun HomeR1bisScreen(
    state: HomeUiState,
    actions: HomeActions,
    r1: HomeR1bisActions,
    /** The good news card; [compact] beside the challenge (DESIGN-20), full width alone. */
    goodNews: (@Composable (Modifier, compact: Boolean) -> Unit)? = null,
    challenge: (@Composable (Modifier, wide: Boolean) -> Unit)? = null,
    nowTravelling: (@Composable () -> Unit)? = null,
    allBadge: Int = 0,
    /** « Notre année en famille », from 26/12 to 10/01, at the end of the list (it shows nothing otherwise). */
    yearInReview: (@Composable () -> Unit)? = null,
    /** « Mes premiers pas » (récit 61), right after the chosen day, only while it has something to show. */
    firstSteps: (@Composable () -> Unit)? = null,
    /**
     * « Rejoignez-moi » (récit 33): the places I was sent in the last 24 h and the one I share, at the
     * very top, above the frise, only while there is one (l'admin, 20/11).
     */
    joinMe: (@Composable () -> Unit)? = null,
    /**
     * La gazette (récit 115): it IS the Accueil, given the banner « Ma journée » for its top (piste B,
     * 29/11) and, while something waits, the pill that stays at the top as it scrolls down.
     */
    feed: (@Composable (banner: @Composable () -> Unit, pill: (@Composable (onTop: () -> Unit) -> Unit)?) -> Unit)? = null,
    /** The banner « Ma journée » unfolded; [onMyDay] unfolds or folds it. */
    myDayOpen: Boolean = false,
    onMyDay: (Boolean) -> Unit = {},
    /** « Défi du mois » in the banner, while there is one. */
    onOpenChallenge: (() -> Unit)? = null,
    /** What the line of the défi of the month says (récit 35 ter); null: « Défi du mois » alone. */
    defiLine: fr.familia.app.feature.defis.DefiDayLine? = null,
    /**
     * The top of the Accueil on the photo of the theme (récit 113, règles 2, 3 et 13): the greeting,
     * the free part of the photo and the switch, scrolling with the day; [switcher] is then in it.
     */
    top: (@Composable () -> Unit)? = null,
    /** « Le fil de la famille » in « En bref » on the photo: its news, and the way to open it. */
    feedUnseen: Int = 0,
    onOpenFeed: (() -> Unit)? = null,
    /** My surprises: the one of the day shows first in « À répondre » on the photo. */
    mySurprises: List<fr.familia.app.core.model.Surprise> = emptyList(),
    /** « Surprise de X : n idées à noter », after the surprise of the day. */
    surprisesToRate: List<PhotoSurpriseToRate> = emptyList(),
    /** « 📍 À Port-Joie · Changer » in « Ma journée » (récit 135). */
    custodyLine: MyDayLine? = null,
    /** AUDIT-28: the departure or the trip under way, a line of the banner. */
    travelLine: MyDayLine? = null,
    /** AUDIT-28: « Mes premiers pas », a line of the banner. */
    firstStepsLine: MyDayLine? = null,
) {
    val onPhoto = top != null
    val ready = state as? HomeUiState.Ready ?: return
    var chosen by rememberSaveable { mutableStateOf(ready.today.toEpochDay()) }
    val days = ready.days.ifEmpty { homeDays(ready.today) }
    val day = days.firstOrNull { it.date.toEpochDay() == chosen } ?: days.first()
    val frise: @Composable () -> Unit = { WeekFrise(days, ready.today, day.date, onChoose = { chosen = it.toEpochDay() }) }
    val detail: @Composable () -> Unit = { DayDetail(day, ready.today, actions) }
    val hasTodo = ready.todos.isNotEmpty()
    val calm = !hasTodo && nowTravelling == null && challenge != null
    val todo: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (hasTodo) SectionLabel(stringResource(R.string.home_r1_todo), color = if (onPhoto) PhotoSectionText else MaterialTheme.colorScheme.onSurfaceVariant)
            ready.todos.forEach { TodoR1Card(it, ready.today, actions, r1) }
            if (calm) {
                Text(
                    stringResource(R.string.home_r1_calm),
                    style = if (onPhoto) MaterialTheme.typography.bodyLarge.copy(shadow = PhotoSectionShadow) else MaterialTheme.typography.bodyLarge,
                    color = if (onPhoto) PhotoSectionText else Color.Unspecified,
                )
            }
        }
    }
    val newsAndChallenge: @Composable () -> Unit = {
        if (calm && challenge != null) {
            // A calm day (§2.5): « Profites-en pour le défi ! », then the challenge in a large card,
            // and the good news under it, full width (DESIGN, 17/11).
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                challenge(Modifier.fillMaxWidth(), true)
                goodNews?.invoke(Modifier.fillMaxWidth(), false)
            }
        } else if (goodNews != null && challenge != null && isLargeText()) {
            // Large text: one under the other, or half a screen cuts words (retour d'essai du 18/11).
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                goodNews(Modifier.fillMaxWidth(), false)
                challenge(Modifier.fillMaxWidth(), true)
            }
        } else if (goodNews != null && challenge != null) {
            // Both cards take the height of the taller one (DESIGN, 17/11).
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                goodNews(Modifier.weight(1f).fillMaxHeight(), true)
                challenge(Modifier.weight(1f).fillMaxHeight(), false)
            }
        } else if (goodNews != null) {
            goodNews(Modifier.fillMaxWidth(), false)
        } else {
            challenge?.invoke(Modifier.fillMaxWidth(), true)
        }
    }
    val buttons: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            yearInReview?.invoke()
        }
    }
    val padding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 4.dp, bottom = 24.dp)
    val photoTheme = LocalPhotoTheme.current
    if (feed != null) {
        // La gazette est l'Accueil (récit 115) and « Ma journée » is its banner (piste B, 29/11): no
        // zipper, no screen of its own.
        val lines = myDayLines(ready, days, mySurprises, surprisesToRate, actions, r1, onOpenChallenge, defiLine, custodyLine = custodyLine, travelLine = travelLine, firstStepsLine = firstStepsLine)
        val waiting = lines.answers.size
        // Folded when nothing waits (l'admin, 01/12), even if the member left it unfolded earlier: it
        // opens by itself only for an answer to give or a « rejoins-moi », else on a touch.
        var touched by remember { mutableStateOf(false) }
        val openNow = bannerShown(myDayOpen, waiting, joinMe != null, touched)
        val banner: @Composable () -> Unit = {
            MyDayBanner(
                lines.answers, lines.others, lines.calm, openNow,
                onToggle = {
                    touched = true
                    onMyDay(!openNow)
                },
                onOpenPlanning = actions.onOpenPlanning,
                modifier = Modifier.padding(top = 12.dp),
                extra = joinMe,
            )
        }
        // The pill at the top only while something waits (règle 1 du 29/11): a touch comes back up, unfolded.
        val pill: (@Composable (onTop: () -> Unit) -> Unit)? = if (waiting > 0) {
            { onTop ->
                MyDayPill(
                    waiting,
                    onClick = {
                        onMyDay(true)
                        onTop()
                    },
                )
            }
        } else {
            null
        }
        feed(banner, pill)
        return
    }
    if (top != null && photoTheme != null) {
        PhotoDayList(
            ready, days, LocalDate.ofEpochDay(chosen), { chosen = it.toEpochDay() }, PhotoColors.of(photoTheme), actions, r1,
            PhotoSlots(top, joinMe, firstSteps, nowTravelling, challenge, goodNews?.takeIf { onOpenFeed == null }, buttons, mySurprises, surprisesToRate),
            feedUnseen, onOpenFeed,
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        ClassicDay(Modifier.weight(1f), top, joinMe, frise, detail, firstSteps, buttons, todo, newsAndChallenge, nowTravelling, hasTodo, calm, goodNews != null || challenge != null, padding)
    }
}

/** The day without photo, by width (§5): two panes, one column with two halves, or one column. */
@Composable
private fun ClassicDay(
    modifier: Modifier,
    top: (@Composable () -> Unit)?,
    joinMe: (@Composable () -> Unit)?,
    frise: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    firstSteps: (@Composable () -> Unit)?,
    buttons: @Composable () -> Unit,
    todo: @Composable () -> Unit,
    newsAndChallenge: @Composable () -> Unit,
    nowTravelling: (@Composable () -> Unit)?,
    hasTodo: Boolean,
    calm: Boolean,
    hasNewsOrChallenge: Boolean,
    padding: PaddingValues,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        when {
            // Expanded (§5): two panes, each scrolling on its own.
            maxWidth >= 840.dp -> Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(horizontal = ClaySpacing.screen)) {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (top != null) item(key = "top") { top() }
                    if (joinMe != null) item(key = "joinMe") { joinMe() }
                    item(key = "frise") { frise() }
                    item(key = "day") { detail() }
                    if (firstSteps != null) item(key = "firstSteps") { firstSteps() }
                    item(key = "buttons") { buttons() }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item(key = "todo") { todo() }
                    item(key = "news-challenge") { newsAndChallenge() }
                    if (nowTravelling != null) item(key = "now") { nowTravelling() }
                }
            }
            // Medium (§5): one column, with « À faire » beside the good news, the challenge and the trip.
            maxWidth >= 600.dp -> LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (top != null) item(key = "top") { top() }
                if (joinMe != null) item(key = "joinMe") { joinMe() }
                item(key = "frise") { frise() }
                item(key = "day") { detail() }
                if (firstSteps != null) item(key = "firstSteps") { firstSteps() }
                item(key = "columns") {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.weight(1f)) { todo() }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            newsAndChallenge()
                            nowTravelling?.invoke()
                        }
                    }
                }
                item(key = "buttons") { buttons() }
            }
            else -> LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (top != null) item(key = "top") { top() }
                if (joinMe != null) item(key = "joinMe") { joinMe() }
                item(key = "frise") { frise() }
                item(key = "day") { detail() }
                if (firstSteps != null) item(key = "firstSteps") { firstSteps() }
                if (hasTodo || calm) item(key = "todo") { todo() }
                if (hasNewsOrChallenge) item(key = "news-challenge") { newsAndChallenge() }
                if (nowTravelling != null) item(key = "now") { nowTravelling() }
                item(key = "buttons") { buttons() }
            }
        }
    }
}

/** The frise, also given empty days while the state has none (previews, Firebase not configured). */
private fun homeDays(today: LocalDate): List<HomeDay> = (0 until HomeWindow.WEEK_DAYS).map { HomeDay(today.plusDays(it), emptyList()) }

/**
 * 7 white boxes from today (§2.2): the day, its number, and the word of its first event on a pill of
 * its color, with a round count from 2 events. The chosen day is dark, today keeps a 2 dp outline.
 * At a large font size the boxes keep a readable width and the frise scrolls sideways.
 */
@Composable
internal fun WeekFrise(days: List<HomeDay>, today: LocalDate, chosen: LocalDate, onChoose: (LocalDate) -> Unit) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 6.dp
        val fitted = (maxWidth - gap * (days.size - 1)) / days.size
        val width: Dp = if (fitted < 48.dp * fontScale) 48.dp * fontScale else fitted
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            days.forEach { day -> DayBox(day, today, day.date == chosen, width, onChoose) }
        }
    }
}

/**
 * One box of the frise. The month grid of the new Planning (PRODUIT-126) uses the same box, without
 * the name of the day ([weekday] false), the names being above the columns.
 */
@Composable
internal fun DayBox(day: HomeDay, today: LocalDate, chosen: Boolean, width: Dp, onChoose: (LocalDate) -> Unit, weekday: Boolean = true, minHeight: Dp = 72.dp) {
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val shape = FamRadius.CardShape
    // The boxes are cards (spec §2: « 7 cases blanches »): in the dark themes the background is the card of the theme.
    val background = if (chosen) ink else FamiliaClay.colors.card
    val text = if (chosen) surface else ink
    val first = day.first
    val count = day.items.size
    val badgeAbove = weekday && count >= 2 && first != null && isLargeText()
    val name = day.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRANCE).replaceFirstChar { it.titlecase(Locale.FRANCE) }
    val spoken = if (count == 0) {
        stringResource(R.string.home_r1_day_none, "$name ${day.date.dayOfMonth}")
    } else {
        pluralStringResource(R.plurals.home_r1_day_events, count, "$name ${day.date.dayOfMonth}", count)
    }
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = minHeight)
            .clip(shape)
            .background(background)
            .then(if (day.date == today && !chosen) Modifier.border(BorderStroke(2.dp, ink), shape) else Modifier)
            .clickable(role = Role.Tab) { onChoose(day.date) }
            .semantics {
                contentDescription = spoken
                selected = chosen
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            // AUDIT-1 (17/12): at a large font size the round count (22 dp, top right) sat on the name of
            // the day; the column then starts under the round instead.
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (badgeAbove) 25.dp else 8.dp, bottom = 8.dp, start = 2.dp, end = 2.dp)
                .clearAndSetSemantics { },
        ) {
            if (weekday) {
                Text(
                    day.date.format(DOW).replace(".", "").replaceFirstChar { it.titlecase(Locale.FRANCE) },
                    fontSize = FamSize.Note,
                    color = text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(day.date.dayOfMonth.toString(), fontSize = FamSize.Title, fontWeight = FontWeight.Bold, color = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (first != null) {
                val tone = toneColors(first.tone)
                Spacer(Modifier.height(2.dp))
                Text(
                    first.word,
                    fontSize = FamSize.Note,
                    color = tone.text,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(FamRadius.SmallShape)
                        .background(tone.pill)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        if (count >= 2 && first != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(toneColors(first.tone).pill)
                    .clearAndSetSemantics { },
            ) {
                Text(count.toString(), fontSize = FamSize.Note, lineHeight = 14.sp, color = toneColors(first.tone).text, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val DOW = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)

/** The chosen day (§2.3): its title, « Tout le planning », then hour, a line of color, what and who. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayDetail(day: HomeDay, today: LocalDate, actions: HomeActions) {
    ClayCard(modifier = Modifier.fillMaxWidth()) {
        // AUDIT-1 (17/12): at 130 % the title and the button no longer share a line, the button goes
        // under the title instead of cutting its words.
        FlowRow(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                dayTitle(day.date, today),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp).semantics { heading() },
            )
            FilledTonalButton(
                onClick = actions.onOpenPlanning,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = toneColors(DayTone.Organise).pale,
                    contentColor = toneColors(DayTone.Organise).text,
                ),
                modifier = Modifier.align(Alignment.CenterVertically).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.home_week_all)) }
        }
        if (day.items.isEmpty()) {
            Text(
                stringResource(R.string.home_r1_day_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        day.items.forEach { item -> DayLine(item, actions) }
    }
}

@Composable
internal fun DayLine(item: DayItem, actions: HomeActions) {
    val open: (() -> Unit)? = when (val target = item.open) {
        is DayOpen.Event -> ({ actions.onOpenEvent(target.id) })
        is DayOpen.Birthday -> actions.onOpenWishes?.let { wishes -> { wishes(target.memberId) } }
    }
    val tone = toneColors(item.tone)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (open != null) Modifier.clickable(onClick = open) else Modifier)
            .padding(vertical = 6.dp),
    ) {
        Text(
            item.time?.let { formatTime(it) } ?: stringResource(R.string.home_r1_all_day),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        Box(Modifier.padding(horizontal = 10.dp).width(4.dp).height(32.dp).clip(FamRadius.Circle).background(tone.pill))
        Column(Modifier.weight(1f)) {
            val what = if (item.open is DayOpen.Birthday) elidedStringResource(R.string.home_r1_birthday, item.what) else item.what
            Text(what, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            item.who?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A card of « À faire » with its buttons right on it (§2.4), 56 dp each. */
@Composable
private fun TodoR1Card(todo: HomeTodo, today: LocalDate, actions: HomeActions, r1: HomeR1bisActions) {
    when (todo) {
        is HomeTodo.Answer -> TodoShell(
            title = todo.event.title,
            detail = todo.event.time?.let { "${dayShortLabel(todo.event.date, today)} · ${formatTime(it)}" } ?: dayShortLabel(todo.event.date, today),
            onOpen = { actions.onOpenEvent(todo.event.id) },
        ) {
            // AUDIT-3 (17/12): « Je viens » · « Peut-être » · « Non », the buttons of the page of the event.
            RsvpChoices(null, onChoose = { r1.onAnswer(todo.event.id, it) })
        }
        is HomeTodo.Vote -> TodoShell(
            title = todo.poll.question,
            detail = elidedStringResource(R.string.home_r1_poll_by, todo.poll.authorName),
            onOpen = { actions.onOpenPoll(todo.poll.id) },
        ) {
            FilledTonalButton(onClick = { actions.onOpenPoll(todo.poll.id) }, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.home_r1_vote))
            }
        }
    }
}

@Composable
private fun TodoShell(title: String, detail: String, onOpen: () -> Unit, buttons: @Composable () -> Unit) {
    ClayCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) { buttons() }
    }
}

