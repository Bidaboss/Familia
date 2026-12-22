package fr.familia.app.feature.planning

import fr.familia.app.core.theme.FamEmoji
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyPlace
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.custodyShortName
import fr.familia.app.core.photo.CoverThumbnail
import fr.familia.app.core.share.ShareButton
import fr.familia.app.core.text.frenchAt
import fr.familia.app.core.text.startingUpper
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.photoCard
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.PictoText
import fr.familia.app.core.ui.SHORT_WEEK_DAYS
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.feature.custody.CustodyBand
import fr.familia.app.feature.custody.CustodyGold
import fr.familia.app.feature.custody.custodyBandText
import fr.familia.app.feature.home.DayTone
import fr.familia.app.feature.home.isFestive
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The Planning (Planning v2 du 29/11, maquette design/planning/v2/planning-v2.png), in the language
 * of Tout Familia and the gazette: on the photo of the theme, ONE card of cream glass holds the whole
 * top (the arrows and « Du 23 au 29 novembre », « Semaine | Mois », the 7 days or the month, each day
 * with a dot of color per kind of thing), then the title of each day in a brown pill, and each event
 * in a glass card with its big hour tile. An empty day says so kindly and shows the next event, so the
 * screen is never a big void. Nothing about the gifts or the surprises shows here: the planning has
 * only the events, the birthdays and the trips. The data and its rules are those of before.
 */
@Composable
fun PlanningV2(
    state: PlanningUiState.Success,
    me: Member?,
    onOpenEvent: (String) -> Unit,
    onOpenTrip: (String) -> Unit,
    onShareBirthday: ((Birthday) -> Unit)?,
    modifier: Modifier = Modifier,
    initialMode: PlanningMode = PlanningMode.Week,
    /** Above the header: the card « Sondages » (récit 75). */
    top: (@Composable () -> Unit)? = null,
    /** A day asked from elsewhere (a date of the gazette): its week, that day touched, once. */
    startDay: LocalDate? = null,
    onStartShown: () -> Unit = {},
    /** Récit 135: the days of custody in gold and their band, in the Planning of the household concerned only. */
    custody: PlanningCustody? = null,
    /** Plusieurs familles (récit 145): « Les deux » or one family, and an event of another family. */
    onFamilyFilter: (String?) -> Unit = {},
    onOpenOtherEvent: (familyId: String, eventId: String) -> Unit = { _, _ -> },
    /** A trip of another family of the member opens there; a trip shared with their account opens as a guest (DEV-9). */
    onOpenOtherTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
    onOpenGuestTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
    /** The day touched, each time it changes (today at first): « + Ajouter » starts a new event on it. */
    onChosen: (LocalDate) -> Unit = {},
) {
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var chosen by rememberSaveable { mutableLongStateOf(state.today.toEpochDay()) }
    val chosenNow by rememberUpdatedState(onChosen)
    LaunchedEffect(chosen) { chosenNow(LocalDate.ofEpochDay(chosen)) }
    LaunchedEffect(startDay) {
        if (startDay != null) {
            mode = PlanningMode.Week
            chosen = planningStartDay(startDay, state.today).toEpochDay()
            onStartShown()
        }
    }
    val chosenDate = LocalDate.ofEpochDay(chosen)
    val byDate = state.days.associateBy { it.date }
    val child = me != null && me.profile != MemberProfile.Adult
    val cards = PlanningCards(
        me?.id, child, state.today, state.days, onOpenEvent, onOpenTrip, onShareBirthday,
        openFamilyId = state.families.firstOrNull()?.id,
        onOpenOtherEvent = onOpenOtherEvent,
        onOpenOtherTrip = onOpenOtherTrip,
        onOpenGuestTrip = onOpenGuestTrip,
    )
    val dots: (LocalDate) -> List<PlanningKind> = { date -> dayKinds(byDate[date], date in state.tripDays) }
    val custodyMarks: CustodyMarks? = custody?.let { c -> CustodyMarks(c.custody) }
    // Room at the bottom so that « ＋ Ajouter » never hides the last card (88 dp, spec du bouton).
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = FamiliaFabDefaults.ListBottomSpace)) {
        top?.let { card ->
            item(key = "v2-polls") {
                Box(Modifier.padding(horizontal = ClaySpacing.screen, vertical = 8.dp)) { card() }
            }
        }
        // Plusieurs familles (récit 145): for a member of several only, « Les deux » or one family.
        if (state.families.size > 1) {
            item(key = "v2-families") {
                FamilyFilterRow(state.families, state.familyFilter, onFamilyFilter, Modifier.padding(horizontal = ClaySpacing.screen, vertical = 4.dp))
            }
        }
        item(key = "v2-header") {
            PlanningHeaderCard(
                mode = mode,
                chosen = chosenDate,
                today = state.today,
                onMode = { mode = it },
                onMove = { forward -> chosen = planningMove(mode, chosenDate, state.today, forward).toEpochDay() },
            ) {
                if (mode == PlanningMode.Month) {
                    MonthDays(YearMonth.from(chosenDate), state.today, chosenDate, byDate, dots, custodyMarks, onChoose = { chosen = it.toEpochDay() })
                } else {
                    WeekDays(weekStart(chosenDate), state.today, chosenDate, byDate, dots, custodyMarks, onChoose = { chosen = it.toEpochDay() })
                }
                val month = YearMonth.from(chosenDate)
                val first = if (mode == PlanningMode.Month) month.atDay(1) else weekStart(chosenDate)
                val days = if (mode == PlanningMode.Month) month.lengthOfMonth() else 7
                val shownDays = (0L until days).map(first::plusDays)
                PlanningLegend(legendKinds(shownDays.flatMap(dots)), custodyDays = custodyMarks != null && shownDays.any(custodyMarks::gold))
            }
        }
        if (custody != null) {
            // A mere indication (l'admin, 30/11): nothing to touch, no card, no page.
            // The band follows what is on screen: the week shown, or the whole month shown (l'admin, 05/12: the
            // change of month did not refresh it).
            val shownDates = if (mode == PlanningMode.Month) {
                val month = YearMonth.from(chosenDate)
                (1..month.lengthOfMonth()).map { month.atDay(it) }
            } else {
                weekStart(chosenDate).let { monday -> (0L until 7L).map { monday.plusDays(it) } }
            }
            custody.custody.runsTouching(shownDates).forEach { run ->
                item(key = "v2-custody-${run.start}") {
                    CustodyBand(
                        custodyBandText(custody.custody, custody.family, run),
                        Modifier.padding(horizontal = ClaySpacing.screen, vertical = 4.dp),
                    )
                }
            }
        }
        val shown = if (mode == PlanningMode.Month) listOf(chosenDate) else weekDaysShown(chosenDate, byDate.keys)
        dayBlocks(shown, byDate, cards)
    }
}

/** What the cards need beside their day: who I am, the days to come, and where they lead. */
private class PlanningCards(
    val meId: String?,
    val child: Boolean,
    val today: LocalDate,
    val days: List<PlanningDay>,
    val onOpenEvent: (String) -> Unit,
    val onOpenTrip: (String) -> Unit,
    val onShareBirthday: ((Birthday) -> Unit)?,
    /** Plusieurs familles (récit 145): an event of another family than the open one opens there. */
    val openFamilyId: String? = null,
    val onOpenOtherEvent: (familyId: String, eventId: String) -> Unit = { _, _ -> },
    val onOpenOtherTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
    val onOpenGuestTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
) {
    fun open(item: PlanningItem) {
        val family = item.family
        if (family != null && openFamilyId != null && family.id != openFamilyId) onOpenOtherEvent(family.id, item.event.id) else onOpenEvent(item.event.id)
    }

    /** A trip of the open family opens here; one of another family opens there; one shared with the account, as a guest. */
    fun open(item: PlanningTrip) {
        val family = item.family
        when {
            item.guestFamilyId != null -> onOpenGuestTrip(item.guestFamilyId, item.trip.id)
            family != null && openFamilyId != null && family.id != openFamilyId -> onOpenOtherTrip(family.id, item.trip.id)
            else -> onOpenTrip(item.trip.id)
        }
    }
}

/**
 * The days in [dates]: their pill, and their cards. The first day (the one touched) is shown even
 * empty, with « Rien de prévu » and the next event under it.
 */
private fun LazyListScope.dayBlocks(dates: List<LocalDate>, byDate: Map<LocalDate, PlanningDay>, cards: PlanningCards) {
    dates.forEachIndexed { index, date ->
        val day = byDate[date]
        val count = day?.let { it.birthdays.size + it.trips.size + it.items.size } ?: 0
        if (count == 0 && index != 0) return@forEachIndexed
        item(key = "v2-day-$date") { DayPill(date, cards.today) }
        if (day == null || count == 0) {
            item(key = "v2-empty-$date") {
                CardSlot { EmptyDayCard(date, cards) }
            }
            return@forEachIndexed
        }
        items(day.birthdays, key = { "v2-birthday-$date-${it.member.id}-${it.member.firstName}" }) { birthday ->
            CardSlot { BirthdayCard(birthday, cards.onShareBirthday?.let { share -> { share(birthday) } }) }
        }
        items(day.trips, key = { "v2-trip-$date-${it.trip.id}" }) { trip ->
            CardSlot { TripCard(trip, date, onClick = { cards.open(trip) }) }
        }
        items(day.items, key = { "v2-event-${it.family?.id.orEmpty()}-${it.event.id}" }) { item ->
            CardSlot { EventCard(item, cards, onClick = { cards.open(item) }) }
        }
    }
}

@Composable
private fun CardSlot(content: @Composable () -> Unit) {
    Box(Modifier.padding(horizontal = ClaySpacing.screen, vertical = 5.dp)) { content() }
}

/**
 * The cream glass of the maquette: the frosted card of the photo themes ([photoCard]), and without a
 * photo a cream card with a soft shadow (a shadow under a see-through glass would darken it). The ink on it is always the brown of the gazette.
 */
@Composable
private fun Modifier.planningGlass(radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return if (LocalPhotoTheme.current != null) {
        photoCard(radius)
    } else {
        shadow(4.dp, shape, clip = false).clip(shape).background(GlassCream)
    }
}

/** « Aujourd'hui · dim. 29 nov. » or « Jeudi 26 novembre »: always one line in a brown pill with a coral edge. */
@Composable
private fun DayPill(date: LocalDate, today: LocalDate) {
    val label = dayPillLabel(date, today)
    Box(Modifier.fillMaxWidth().padding(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 14.dp, bottom = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .shadow(4.dp, PillShape, clip = false)
                .clip(PillShape)
                .background(Brown)
                .border(2.dp, Coral, PillShape)
                .heightIn(min = 44.dp)
                .padding(start = 7.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                // The round grows with the text, up to 48 dp, so ☀️ and 🗓️ are never cut (AUDIT-25, PLA-20).
                modifier = Modifier.size(minOf(30.dp * LocalDensity.current.fontScale, 48.dp)).clip(CircleShape).background(Coral).clearAndSetSemantics { },
            ) {
                fr.familia.app.core.ui.ModuleEmoji(if (date == today) "☀️" else fr.familia.app.core.ui.Picto.Calendar.emoji, MaterialTheme.typography.bodyMedium.fontSize)
            }
            // Always one line (retour du 30/11, grande police) : the date alone, then a smaller letter.
            var step by remember(label) { mutableIntStateOf(0) }
            // When it does not fit, « Aujourd'hui » and « Demain » stay and the date goes, not the other way (PLA-20).
            val fit = fr.familia.app.feature.feed.dayLabelFit(step, label, dayPillShort(date, today))
            Text(
                fit.text,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fit.size.sp,
                lineHeight = 19.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow && step < fr.familia.app.feature.feed.DAY_LABEL_LAST_STEP) step++ },
            )
        }
    }
}

/** The French words of the pill, without the resources: tested in [PlanningV2Test]. */
internal fun dayPillLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Aujourd’hui\u00A0· " + date.format(SHORT_DAY)
    today.plusDays(1) -> "Demain\u00A0· " + date.format(SHORT_DAY)
    else -> date.format(if (date.year == today.year) LONG_DAY else LONG_DAY_YEAR).replaceFirstChar { it.titlecase(Locale.FRANCE) }
}

/** What is left of the pill when the whole label does not fit: « Aujourd'hui », « Demain » or « dim. 29 nov. ». */
internal fun dayPillShort(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Aujourd’hui"
    today.plusDays(1) -> "Demain"
    else -> date.format(SHORT_DAY)
}

/** « Demain, lundi 30 » or « Jeudi 3 décembre »: when the next event is, under an empty day. */
internal fun nextDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Aujourd’hui, " + date.format(WEEKDAY_DAY)
    today.plusDays(1) -> "Demain, " + date.format(WEEKDAY_DAY)
    else -> date.format(if (date.year == today.year) LONG_DAY else LONG_DAY_YEAR).replaceFirstChar { it.titlecase(Locale.FRANCE) }
}

/**
 * An empty day (maquette 1): a leaf, « Rien de prévu aujourd'hui », « Une journée tranquille. », and
 * under a thin line the next thing planned, which opens it.
 */
@Composable
private fun EmptyDayCard(date: LocalDate, cards: PlanningCards) {
    val next = cards.days.firstOrNull { it.date > date && (it.birthdays.size + it.trips.size + it.items.size) > 0 }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().planningGlass().padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Text("🌿", fontSize = FamEmoji.Tile, modifier = Modifier.clearAndSetSemantics { })
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (date == cards.today) R.string.planning_v3_empty_today else R.string.planning_v3_empty_day),
            color = Brown,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.planning_v3_empty_calm),
            color = SoftInk,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
        if (next != null) {
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(LineCream))
            Spacer(Modifier.height(8.dp))
            NextRow(next, cards)
        }
    }
}

/** The first thing of [day]: its small tile, « Demain, lundi 30 », its title. */
@Composable
private fun NextRow(day: PlanningDay, cards: PlanningCards) {
    val birthday = day.birthdays.firstOrNull()
    val trip = day.trips.firstOrNull()
    val event = day.items.firstOrNull()
    val title: String
    val kind: PlanningKind
    val onClick: (() -> Unit)?
    when {
        birthday != null -> {
            title = elidedStringResource(R.string.planning_birthday_of, birthday.member.firstName)
            kind = PlanningKind.Birthday
            onClick = null
        }
        trip != null -> {
            title = stringResource(R.string.planning_trip, trip.trip.title)
            kind = PlanningKind.Trip
            onClick = { cards.open(trip) }
        }
        else -> {
            title = event?.event?.title.orEmpty()
            kind = event?.let { kindOf(it.event) } ?: PlanningKind.Family
            onClick = event?.let { found -> { cards.onOpenEvent(found.event.id) } }
        }
    }
    val tint = kind.tint
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(FamRadius.CardShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = stringResource(R.string.planning_open_action), role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) { },
    ) {
        val time = event?.event?.time.takeIf { birthday == null && trip == null }
        Tile(tint, size = 58.dp) {
            when {
                birthday != null -> Text("🎂", fontSize = FamSize.Heading)
                trip != null -> Text("🧳", fontSize = FamSize.Heading)
                time != null -> {
                    val (hours, minutes) = hourParts(time)
                    Text(hours, fontFamily = titleFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Heading, lineHeight = 24.sp, color = tint.ink)
                    if (minutes.isNotEmpty()) Text(minutes, fontWeight = FontWeight.Bold, fontSize = FamSize.Note, color = tint.ink)
                }
                // « Jour / née » in large text: ☀️ instead (AUDIT-25, PLA-02).
                LocalDensity.current.fontScale >= LARGE_TEXT -> Text("☀️", fontSize = FamSize.Large, maxLines = 1)
                else -> Text(stringResource(R.string.planning_all_day), fontWeight = FontWeight.Bold, fontSize = FamSize.Note, color = tint.ink, maxLines = 1, softWrap = false)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(nextDayLabel(day.date, cards.today), color = SoftInk, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Text(title, color = Brown, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium, lineHeight = 20.sp)
        }
    }
}

/**
 * The whole top in one card of glass (maquette): the round arrows of 40 dp around « Du 23 au 29
 * novembre » (no « Toute la famille » line any more: only what concerns me shows, l'admin 30/11), « Semaine | Mois » in two segments, then [days].
 */
@Composable
private fun PlanningHeaderCard(
    mode: PlanningMode,
    chosen: LocalDate,
    today: LocalDate,
    onMode: (PlanningMode) -> Unit,
    onMove: (forward: Boolean) -> Unit,
    days: @Composable ColumnScope.() -> Unit,
) {
    val title = if (mode == PlanningMode.Month) {
        YearMonth.from(chosen).format(MONTH).replaceFirstChar { it.titlecase(Locale.FRANCE) }
    } else {
        val (from, to) = weekRange(weekStart(chosen))
        stringResource(R.string.planning_v2_week_range, from, to)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ClaySpacing.screen, vertical = 6.dp)
            .planningGlass()
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundArrow(
                back = true,
                enabled = canMoveBack(mode, chosen, today),
                label = stringResource(if (mode == PlanningMode.Month) R.string.planning_month_previous else R.string.planning_week_previous),
                onClick = { onMove(false) },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    title,
                    color = Brown,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
            }
            RoundArrow(
                back = false,
                enabled = canMoveForward(mode, chosen, today),
                label = stringResource(if (mode == PlanningMode.Month) R.string.planning_month_next else R.string.planning_week_next),
                onClick = { onMove(true) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Segment(stringResource(R.string.planning_mode_week), mode == PlanningMode.Week, Modifier.weight(1f)) { onMode(PlanningMode.Week) }
            Segment(stringResource(R.string.planning_mode_month), mode == PlanningMode.Month, Modifier.weight(1f)) { onMode(PlanningMode.Month) }
        }
        days()
    }
}

/** One half of « Semaine | Mois »: brown when on, white otherwise; 56 dp high (règle du projet). */
@Composable
private fun Segment(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(FamRadius.CardShape)
            .background(if (on) Brown else Color.White)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(label, color = if (on) Color.White else Brown, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RoundArrow(back: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    // 56 dp to touch (règle du projet), the white round of the maquette drawn at 40 dp inside.
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = Brown, disabledContentColor = Brown.copy(alpha = 0.3f)),
        modifier = Modifier.size(56.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White).alpha(if (enabled) 1f else 0.6f),
        ) {
            Icon(
                if (back) Icons.AutoMirrored.Outlined.KeyboardArrowLeft else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = label,
            )
        }
    }
}

/**
 * The 7 days of the week: « Lun / 23 » and the dots of what is planned. The day touched is full brown,
 * today has a coral ring. From a text at 130 % the boxes keep 56 dp and the row scrolls sideways.
 */
@Composable
private fun WeekDays(
    monday: LocalDate,
    today: LocalDate,
    chosen: LocalDate,
    byDate: Map<LocalDate, PlanningDay>,
    dots: (LocalDate) -> List<PlanningKind>,
    custody: CustodyMarks?,
    onChoose: (LocalDate) -> Unit,
) {
    val big = LocalDensity.current.fontScale >= LARGE_TEXT
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 4.dp
        val fitted = (maxWidth - gap * 6) / 7
        val width = if (big) maxOf(fitted, 56.dp * LocalDensity.current.fontScale / LARGE_TEXT) else fitted
        // In large text the row scrolls: it opens on the chosen day, in the middle, not on Monday (AUDIT-25, PLA-03).
        val scroll = rememberScrollState()
        val density = LocalDensity.current
        val viewport = maxWidth
        LaunchedEffect(chosen, monday, big, width) {
            if (!big) return@LaunchedEffect
            val index = java.time.temporal.ChronoUnit.DAYS.between(monday, chosen).coerceIn(0, 6).toInt()
            val target = with(density) { ((width + gap) * index - (viewport - width) / 2).toPx() }
            scroll.animateScrollTo(target.toInt().coerceIn(0, scroll.maxValue))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            (0L until 7L).forEach { offset ->
                val date = monday.plusDays(offset)
                val tall = if (custody != null) 14.dp else 0.dp
                DayCell(
                    date, today, chosen = date == chosen, width = width, minHeight = (if (big) 72.dp else 62.dp) + tall, showWeekday = true,
                    kinds = dots(date), count = countOf(byDate[date]), onChoose = onChoose,
                    gold = custody?.gold(date) == true, place = custody?.shortPlace(date), placeName = custody?.placeName(date),
                )
            }
        }
    }
}

/** The month (maquette 3): the names of the days over 7 columns, then a box per day with its dots. */
@Composable
private fun MonthDays(
    month: YearMonth,
    today: LocalDate,
    chosen: LocalDate,
    byDate: Map<LocalDate, PlanningDay>,
    dots: (LocalDate) -> List<PlanningKind>,
    custody: CustodyMarks?,
    onChoose: (LocalDate) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 1 dp apart, so that each day is as wide to touch as a phone allows (PLA-08).
        val gap = 1.dp
        val width: Dp = (maxWidth - gap * 6) / 7
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.clearAndSetSemantics { }) {
                // « L M M J V S D » in large text: « mamejeu » ran together (PLA-106, AUDIT-36).
                val initials = isLargeText()
                SHORT_WEEK_DAYS.forEach { name ->
                    Text(
                        if (initials) name.take(1).uppercase(Locale.FRANCE) else name,
                        color = SoftInk,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = FamSize.Note,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.width(width),
                    )
                }
            }
            monthCells(month).chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(Modifier.width(width))
                        } else {
                            DayCell(
                                date, today, chosen = date == chosen, width = width, minHeight = 56.dp, showWeekday = false,
                                kinds = dots(date), count = countOf(byDate[date]), onChoose = onChoose, gold = custody?.gold(date) == true,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One day box, of the week or the month. TalkBack reads « Jeudi 26, 2 événements ». */
@Composable
private fun DayCell(
    date: LocalDate,
    today: LocalDate,
    chosen: Boolean,
    width: Dp,
    minHeight: Dp,
    showWeekday: Boolean,
    kinds: List<PlanningKind>,
    count: Int,
    onChoose: (LocalDate) -> Unit,
    /** A day of custody (récit 135): gold, unless touched. */
    gold: Boolean = false,
    /** The short name of the place of the day, under it (week only). */
    place: String? = null,
    /** Its full name, for TalkBack. */
    placeName: String? = null,
) {
    val shape = RoundedCornerShape(if (showWeekday) 16.dp else 12.dp)
    val name = date.format(WEEKDAY).replaceFirstChar { it.titlecase(Locale.FRANCE) }
    val number = if (count == 0) {
        stringResource(R.string.home_r1_day_none, "$name ${date.dayOfMonth}")
    } else {
        pluralStringResource(R.plurals.home_r1_day_events, count, "$name ${date.dayOfMonth}", count)
    }
    // What the dots say, in words too (PLA-118).
    val events = if (kinds.isEmpty()) number else number + "\u00A0: " + kinds.map { stringResource(it.legend).lowercase(Locale.FRANCE) }.joinToString(", ")
    val spoken = placeName?.let { "$events, " + frenchAt(it).startingUpper() } ?: events
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(width)
            .heightIn(min = minHeight)
            .clickable(role = Role.Tab) { onChoose(date) }
            .semantics {
                contentDescription = spoken
                selected = chosen
            }
            // The month touches edge to edge, its boxes stay apart (PLA-08).
            .padding(horizontal = if (showWeekday) 0.dp else 1.dp)
            .heightIn(min = minHeight)
            .clip(shape)
            .background(if (chosen) Brown else if (gold) CustodyGold else Color.White)
            // AUDIT-29 (PLA-32): the ring of today in the accent, 5,1:1 on white (2,0:1 in coral).
            .then(if (date == today && !chosen) Modifier.border(2.dp, Fam.Accent, shape) else Modifier)
            .padding(top = if (showWeekday) 6.dp else 4.dp, bottom = 5.dp),
    ) {
        if (showWeekday) {
            Text(
                date.format(SHORT_WEEKDAY).replace(".", "").replaceFirstChar { it.titlecase(Locale.FRANCE) },
                color = if (chosen) ChosenSoft else SoftInk,
                fontWeight = FontWeight.Bold,
                fontSize = FamSize.Note,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        Text(
            date.dayOfMonth.toString(),
            color = if (chosen) Color.White else Brown,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (showWeekday) FamSize.Band else FamSize.Note,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Row(
            // The 4 kinds of a full day fit in a cell of a small phone (PLA-118).
            horizontalArrangement = Arrangement.spacedBy(if (kinds.size > 3) 0.dp else 2.dp),
            modifier = Modifier.padding(top = 2.dp).height(9.dp).clearAndSetSemantics { },
        ) {
            // A white ring, so that each dot stands out on the brown day touched and the gold of custody.
            kinds.forEach { kind -> Box(Modifier.size(9.dp).clip(CircleShape).background(Color.White).padding(1.dp).clip(CircleShape).background(kind.tint.dot)) }
        }
        // A cell of 45 dp cut the name of the place (« 🏠 », « Port »): 🏠 alone on a day of custody, the whole
        // name is in the gold band of the chosen day (AUDIT-25, PLA-07).
        if (place != null && gold) {
            Text("🏠", fontSize = FamSize.Figure, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/** The custody shown in the Planning (récit 135): the documents, and the family for the names of the band. */
class PlanningCustody(val custody: Custody, val family: Family?)

/** What a day box asks of the custody: gold or not, and the short name of its place. */
private class CustodyMarks(private val custody: Custody) {
    private val withShort = custodyShortName(custody.nameOf(CustodyPlace.With))
    private val withoutShort = custodyShortName(custody.nameOf(CustodyPlace.Without))

    fun gold(date: LocalDate): Boolean = custody.placeOn(date)?.place == CustodyPlace.With

    fun shortPlace(date: LocalDate): String? = when (custody.placeOn(date)?.place) {
        CustodyPlace.With -> withShort
        CustodyPlace.Without -> withoutShort
        null -> null
    }

    fun placeName(date: LocalDate): String? = custody.placeOn(date)?.let { custody.nameOf(it.place) }
}

private fun countOf(day: PlanningDay?): Int = day?.let { it.birthdays.size + it.trips.size + it.items.size } ?: 0

/**
 * The kinds of things the planning shows, each with its color (maquette; the inks a bit darker for a
 * contrast of 4.5 on their tile): a birthday framboise, a
 * party or an outing orange, a trip green, every other event blue. The events have no type (the admin
 * wants none), so the party is found by its title, as in the frise of the Accueil.
 */
internal enum class PlanningKind(val tint: Tint) {
    Birthday(Tint(Color(0xFFF8E1EE), Color(0xFF9E3069), Fam.PlanningDotBirthday)),
    Party(Tint(Fam.AccentPale, Fam.Ink, Fam.PlanningDotParty)), // Accent on AccentPale is 4.46:1: the text stays in ink.
    Trip(Tint(Fam.SuccessPale, Fam.Success, Fam.PlanningDotTrip)),
    // Blue since 20/12: the lilac was too close to the framboise of a birthday.
    Family(Tint(Fam.BandBluePale, Fam.BandBlue, Fam.PlanningDotFamily)),
}

/**
 * « ● Anniversaire ● Fête, sortie ● Voyage ● Autre »: what the dots under the days mean (audit design
 * 21/12), in one line that wraps. Only the [kinds] shown above. At 200 % its four lines hid the first
 * event: there it is folded under « Que veulent dire les points ? » (PLA-107).
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PlanningLegend(kinds: List<PlanningKind>, custodyDays: Boolean) {
    if (kinds.isEmpty() && !custodyDays) return
    if (isVeryLargeText()) {
        var unfolded by rememberSaveable { mutableStateOf(false) }
        FamTextButton(
            stringResource(if (unfolded) R.string.planning_legend_hide else R.string.planning_legend_ask),
            onClick = { unfolded = !unfolded },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!unfolded) return
    }
    // The dot follows its word, up to 1.6 times.
    val dot = 10.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
    ) {
        kinds.forEach { kind ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(dot).clip(CircleShape).background(kind.tint.dot).clearAndSetSemantics { })
                Text(stringResource(kind.legend), color = GlassColors.Brown, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
            }
        }
        // The gold days and their 🏠 (PLA-108).
        if (custodyDays) {
            Text("🏠 " + stringResource(R.string.planning_legend_custody), color = GlassColors.Brown, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        }
    }
}

/** The kinds of the legend: those among the dots [shown], once each, in the order of the dots. */
internal fun legendKinds(shown: List<PlanningKind>): List<PlanningKind> = PlanningKind.entries.filter { it in shown }

/** The word of a kind in the legend of the dots. */
private val PlanningKind.legend: Int
    get() = when (this) {
        PlanningKind.Birthday -> R.string.planning_legend_birthday
        PlanningKind.Party -> R.string.planning_legend_party
        PlanningKind.Trip -> R.string.planning_legend_trip
        PlanningKind.Family -> R.string.planning_legend_other
    }

/** The pale tile, its ink, and the dot under the day. */
internal data class Tint(val pale: Color, val ink: Color, val dot: Color)

internal fun kindOf(event: Event): PlanningKind = if (eventTone(event) == DayTone.Party) PlanningKind.Party else PlanningKind.Family

/** The dots under a day: one per kind present, in a fixed order. */
internal fun dayKinds(day: PlanningDay?, tripDay: Boolean): List<PlanningKind> {
    val kinds = buildSet {
        if (day != null) {
            if (day.birthdays.isNotEmpty()) add(PlanningKind.Birthday)
            day.items.forEach { add(kindOf(it.event)) }
            if (day.trips.isNotEmpty()) add(PlanningKind.Trip)
        }
        if (tripDay) add(PlanningKind.Trip)
    }
    return PlanningKind.entries.filter { it in kinds }
}

/** The tile on the left of a card: its pale color, and inside the hour, a cake, or the day of a trip. */
@Composable
private fun Tile(tint: Tint, size: Dp = 62.dp, spoken: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        // The tile widens with its text, up to 1.6 times, so « 14 h » is never cut at 200 % (AUDIT-25, PLA-02).
        modifier = Modifier
            .widthIn(min = size, max = size * 1.6f)
            .width(IntrinsicSize.Max)
            .heightIn(min = size)
            .clip(FamRadius.CardShape)
            .background(tint.pale)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .then(if (spoken != null) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier.clearAndSetSemantics { }),
        content = content,
    )
}

@Composable
private fun HourTile(time: LocalTime?, tint: Tint) {
    if (time == null) {
        val allDay = stringResource(R.string.planning_all_day)
        // « Journée » fills the tile at 100 %: in large text, ☀️ rather than « Jour / née » (AUDIT-25, PLA-02).
        val sun = LocalDensity.current.fontScale >= LARGE_TEXT
        Tile(tint, spoken = allDay) {
            Text(if (sun) "☀️" else allDay, color = tint.ink, fontWeight = FontWeight.ExtraBold, fontSize = if (sun) FamSize.Large else FamSize.Note, maxLines = 1, softWrap = false)
        }
        return
    }
    val (hours, minutes) = hourParts(time)
    Tile(tint, spoken = fr.familia.app.core.ui.formatTime(time)) {
        Text(hours, fontFamily = titleFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Heading, lineHeight = 26.sp, maxLines = 1, color = tint.ink)
        if (minutes.isNotEmpty()) Text(minutes, fontWeight = FontWeight.Bold, fontSize = FamSize.Note, color = tint.ink)
    }
}

/** The middle of a card: the title, 📍 the place (or 🗓️ the dates of a trip), a note, then what goes under it. */
@Composable
private fun CardBody(
    title: String,
    place: String?,
    note: String?,
    modifier: Modifier = Modifier,
    sign: String = "📍",
    footer: @Composable () -> Unit = {},
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = Brown)
        if (!place.isNullOrBlank()) {
            PictoText("$sign $place", style = LocalTextStyle.current.copy(lineHeight = 17.sp), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = SoftInk)
        }
        if (!note.isNullOrBlank()) {
            Text(note, style = MaterialTheme.typography.bodySmall, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = SoftInk)
        }
        footer()
    }
}

@Composable
private fun CardRow(onClick: (() -> Unit)?, onClickLabel: String?, content: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .planningGlass()
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { }
            .padding(10.dp),
    ) {
        // The glass is always cream: its icons (« Partager ») take the brown, even in a dark theme.
        CompositionLocalProvider(LocalContentColor provides Brown) { content() }
    }
}

@Composable
private fun EventCard(item: PlanningItem, cards: PlanningCards, onClick: () -> Unit) {
    val event = item.event
    val tint = kindOf(event).tint
    CardRow(onClick, stringResource(R.string.planning_open_action)) {
        HourTile(event.time, tint)
        val forWhom = if (event.target is EventTarget.ForFamily) null else forWhomLabel(fr.familia.app.feature.events.edit.targetLabel(item.target))
        CardBody(
            title = event.title,
            place = listOfNotNull(event.place?.takeIf { it.isNotBlank() }, forWhom).joinToString(" · ").ifEmpty { null },
            note = event.note,
            modifier = Modifier.weight(1f),
        ) {
            Going(item.comers, cards.meId)
            item.family?.let { fr.familia.app.feature.families.FamilyMark(it) }
            if (cards.child && cards.meId != null && event.authorId == cards.meId) {
                Text(stringResource(R.string.planning_v2_added_by_you), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = SoftInk)
            }
        }
        val cover = event.coverPhoto
        if (cover != null) CoverThumbnail(cover, size = 56.dp)
    }
}

/** « Pour moi », « Pour le foyer Martin », « Pour Jules »: the word as it reads inside a sentence (PLA-24). */
@Composable
private fun forWhomLabel(target: String): String = when {
    target == stringResource(R.string.event_for_me) -> stringResource(R.string.planning_for_me)
    target.startsWith("Foyer ") -> stringResource(R.string.planning_for_household, target.removePrefix("Foyer "))
    else -> stringResource(R.string.planning_for, target)
}

/** The green pill « Tu viens » or « 6 viennent », the words of the answer (PLA-115). */
@Composable
private fun Going(comers: List<Member>, meId: String?) {
    if (comers.isEmpty()) return
    val label = if (comers.size == 1 && comers.first().id == meId) {
        stringResource(R.string.planning_v2_you_go)
    } else {
        pluralStringResource(R.plurals.planning_v2_going, comers.size, comers.size)
    }
    val green = PlanningKind.Trip.tint
    Text(
        label,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.ExtraBold,
        color = green.ink,
        modifier = Modifier
            .padding(top = 2.dp)
            .clip(FamRadius.SmallShape)
            .background(green.pale)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun BirthdayCard(birthday: Birthday, onShare: (() -> Unit)?) {
    CardRow(onClick = null, onClickLabel = null) {
        val allDay = stringResource(R.string.planning_all_day)
        val tint = PlanningKind.Birthday.tint
        Tile(tint, spoken = allDay) {
            Text("🎂", fontSize = FamSize.Large, lineHeight = 28.sp)
            // The cake says it already: no « Jour / née » in large text (AUDIT-25, PLA-02).
            if (LocalDensity.current.fontScale < LARGE_TEXT) {
                Text(allDay, color = tint.ink, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note, maxLines = 1, softWrap = false)
            }
        }
        CardBody(
            title = elidedStringResource(R.string.planning_birthday_of, birthday.member.firstName),
            place = null,
            note = pluralStringResource(R.plurals.birthday_age, birthday.age, birthday.age),
            modifier = Modifier.weight(1f),
        )
        if (onShare != null) ShareButton(onClick = onShare)
    }
}

@Composable
private fun TripCard(item: PlanningTrip, date: LocalDate, onClick: () -> Unit) {
    val trip = item.trip
    val tint = PlanningKind.Trip.tint
    CardRow(onClick, stringResource(R.string.trips_open_action)) {
        val (day, of) = tripDay(trip, date)
        Tile(tint, spoken = stringResource(R.string.planning_v2_trip_day_spoken, day, of)) {
            Text(stringResource(R.string.planning_v2_trip_day), color = tint.ink, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
            Text(day.toString(), fontFamily = titleFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Large, lineHeight = 26.sp, color = tint.ink)
            Text(stringResource(R.string.planning_v2_trip_of, of), color = tint.ink, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
        }
        val (from, to) = tripRange(trip)
        CardBody(
            title = stringResource(R.string.planning_trip, trip.title),
            place = stringResource(R.string.planning_v2_trip_dates, from, to),
            note = item.participants.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.trip_with, fr.familia.app.feature.trips.joinNames(it)) },
            modifier = Modifier.weight(1f),
            sign = Picto.Calendar.emoji,
        ) {
            item.shownFamily?.let { fr.familia.app.feature.families.FamilyMark(it) }
        }
    }
}

/** From this text size the boxes grow to 56 dp and the week scrolls sideways (spec). */
private const val LARGE_TEXT = 1.3f

/** The colors of the maquette: the brown of the gazette, its coral, the soft ink. */
private val Brown = Fam.Ink
private val Coral = GlassColors.Coral
private val SoftInk = Fam.InkSoft
private val ChosenSoft = Fam.Sand
private val GlassCream = Fam.Glass
private val LineCream = Fam.Line
private val PillShape = FamRadius.LargeShape

private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d\u00A0MMM", Locale.FRANCE)
private val LONG_DAY = DateTimeFormatter.ofPattern("EEEE d\u00A0MMMM", Locale.FRANCE)
private val LONG_DAY_YEAR = DateTimeFormatter.ofPattern("EEEE d\u00A0MMMM yyyy", Locale.FRANCE)
private val WEEKDAY_DAY = DateTimeFormatter.ofPattern("EEEE d", Locale.FRANCE)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE)
private val SHORT_WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
private val DAY_MONTH = DateTimeFormatter.ofPattern("d\u00A0MMMM", Locale.FRANCE)
private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d\u00A0MMMM yyyy", Locale.FRANCE)
private val SHORT_DAY_MONTH = DateTimeFormatter.ofPattern("d\u00A0MMM", Locale.FRANCE)

/** The color of an event: terracotta for a party, violet otherwise, as in the frise of the Accueil. */
internal fun eventTone(event: Event): DayTone = if (isFestive(event.title)) DayTone.Party else DayTone.Organise

/** « 18 h » and nothing under it for 18:00, « 14 h » and « 30 » under it for 14:30 (AUDIT-33, TRA-14). */
internal fun hourParts(time: LocalTime): Pair<String, String> =
    "${time.hour}\u00A0h" to if (time.minute == 0) "" else time.minute.toString().padStart(2, '0')

/**
 * The two ends of « Du … au … » for the week from [monday]: « 18 » and « 24 novembre » in one month,
 * « 30 novembre » and « 6 décembre » across two, with the years across two years.
 */
internal fun weekRange(monday: LocalDate): Pair<String, String> {
    val sunday = monday.plusDays(6)
    return when {
        monday.year != sunday.year -> dayLabel(monday, DAY_MONTH_YEAR) to dayLabel(sunday, DAY_MONTH_YEAR)
        monday.month != sunday.month -> dayLabel(monday, DAY_MONTH) to dayLabel(sunday, DAY_MONTH)
        else -> (if (monday.dayOfMonth == 1) "1er" else monday.dayOfMonth.toString()) to dayLabel(sunday, DAY_MONTH)
    }
}

/** « 6 décembre », and « 1er décembre » for the first day of a month, as one says it in French. */
private fun dayLabel(date: LocalDate, format: DateTimeFormatter): String {
    val text = date.format(format)
    return if (date.dayOfMonth == 1) "1er" + text.removePrefix("1") else text
}

/** « 27 » and « 29 nov. », the dates of a trip on its card. */
internal fun tripRange(trip: Trip): Pair<String, String> =
    (if (trip.startDate.month == trip.endDate.month) trip.startDate.dayOfMonth.toString() else trip.startDate.format(SHORT_DAY_MONTH)) to
        trip.endDate.format(SHORT_DAY_MONTH)

/** Which day of the trip [date] is, and how many days it lasts: « JOUR 2 sur 3 ». */
internal fun tripDay(trip: Trip, date: LocalDate): Pair<Int, Int> {
    val total = ChronoUnit.DAYS.between(trip.startDate, trip.endDate).toInt() + 1
    val day = (ChronoUnit.DAYS.between(trip.startDate, date).toInt() + 1).coerceIn(1, total.coerceAtLeast(1))
    return day to total.coerceAtLeast(1)
}

/** The chosen day, then the next days of its week that have something, as on PL1. */
internal fun weekDaysShown(chosen: LocalDate, busy: Set<LocalDate>): List<LocalDate> {
    val sunday = weekStart(chosen).plusDays(6)
    return listOf(chosen) + generateSequence(chosen.plusDays(1)) { it.plusDays(1) }.takeWhile { it <= sunday }.filter { it in busy }
}

/**
 * The day chosen after an arrow: a week or a month away, today when the arrow comes back to the
 * period of today, the 1st of the month otherwise.
 */
internal fun planningMove(mode: PlanningMode, chosen: LocalDate, today: LocalDate, forward: Boolean): LocalDate {
    val step = if (forward) 1L else -1L
    val target = if (mode == PlanningMode.Month) {
        YearMonth.from(chosen).plusMonths(step).atDay(1).let { if (YearMonth.from(it) == YearMonth.from(today)) today else it }
    } else {
        weekStart(chosen).plusWeeks(step).let { if (weekStart(it) == weekStart(today)) today else it }
    }
    return target
}

/** Back to the first day the planning reads ([planningStart]): a few months, to see what was. */
internal fun canMoveBack(mode: PlanningMode, chosen: LocalDate, today: LocalDate): Boolean =
    if (mode == PlanningMode.Month) {
        YearMonth.from(chosen) > YearMonth.from(planningStart(today))
    } else {
        weekStart(chosen).minusWeeks(1).plusDays(6) >= planningStart(today)
    }

/** At most a year ahead, the span of the birthdays. */
internal fun canMoveForward(mode: PlanningMode, chosen: LocalDate, today: LocalDate): Boolean =
    if (mode == PlanningMode.Month) {
        YearMonth.from(chosen) < YearMonth.from(today).plusMonths(MONTHS_AHEAD.toLong())
    } else {
        weekStart(chosen).plusWeeks(1) <= today.plusMonths(MONTHS_AHEAD.toLong())
    }

@FamiliaPreviews
@Composable
private fun PlanningV2WeekPreview() {
    val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    FamiliaTheme { Surface { PlanningV2(previewPlanning(), me, {}, {}, null) } }
}

@FamiliaPreviews
@Composable
private fun PlanningV2MonthPreview() {
    val me = Member("c", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, listOf("a"), null)
    FamiliaTheme { Surface { PlanningV2(previewPlanning(), me, {}, {}, null, initialMode = PlanningMode.Month) } }
}

/** « Les deux » and each family, in the glass of the Planning; the one chosen is filled. */
@Composable
private fun FamilyFilterRow(
    families: List<fr.familia.app.core.family.FamilyTag>,
    chosen: String?,
    onChoose: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FamilyChip(stringResource(if (families.size == 2) R.string.planning_families_both else R.string.planning_families_all), null, chosen == null) { onChoose(null) }
        families.forEach { tag -> FamilyChip(tag.name, tag.colorIndex, chosen == tag.id) { onChoose(tag.id) } }
    }
}

@Composable
private fun FamilyChip(label: String, colorIndex: Int?, on: Boolean, onClick: () -> Unit) {
    val color = colorIndex?.let { fr.familia.app.feature.families.familyColor(it) } ?: Brown
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .heightIn(min = 56.dp)
            .planningGlass(radius = 24.dp)
            .then(if (on) Modifier.border(2.dp, color, RoundedCornerShape(24.dp)) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        if (colorIndex != null) Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(label, fontSize = FamSize.Note, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold, color = Brown)
    }
}
