package fr.familia.app.feature.planning

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.feature.events.edit.TargetChoice
import fr.familia.app.feature.home.DayItem
import fr.familia.app.feature.home.DayOpen
import fr.familia.app.feature.home.DayTone
import fr.familia.app.feature.home.isFestive
import fr.familia.app.feature.home.shortWord
import fr.familia.app.feature.polls.PollsSummary
import java.time.LocalDate
import java.time.LocalTime

/**
 * The Planning tab (PRODUIT-126, the only one since DESIGN-29 / PRODUIT-131): while it loads, a
 * wheel; on an error, « Réessayer »; then the new Planning, Semaine or Mois. Its filter and its « + »
 * are round buttons of the bar of the tab. Stateless.
 */
@Composable
fun PlanningScreen(
    state: PlanningUiState,
    onRetry: () -> Unit,
    me: Member?,
    onOpenEvent: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenTrip: (tripId: String) -> Unit = {},
    /** « Partager » on a birthday (PRD, récit 31); hidden when null. */
    onShareBirthday: ((Birthday) -> Unit)? = null,
    initialMode: PlanningMode = PlanningMode.Week,
    /** « + Ajouter » at the bottom (récit 75), with the day touched (null while it loads); null hides it. */
    onAddEvent: ((day: LocalDate?) -> Unit)? = null,
    /** « Un sondage » in the choice of « + Ajouter »; null (module off) adds an event at once. */
    onAddPoll: (() -> Unit)? = null,
    /** The card « Sondages » at the top, while one is open; null hides it. */
    onOpenPolls: (() -> Unit)? = null,
    polls: PollsSummary = PollsSummary(),
    /** The day to open on, shown once (then [onStartShown]); null: today. */
    startDay: LocalDate? = null,
    onStartShown: () -> Unit = {},
    /** Récit 135: the days of custody, in the Planning of the household concerned only. */
    custody: PlanningCustody? = null,
    /** Plusieurs familles (récit 145): the filter of families, and an event of another family. */
    onFamilyFilter: (String?) -> Unit = {},
    onOpenOtherEvent: (familyId: String, eventId: String) -> Unit = { _, _ -> },
    /** A trip of another family of the member, and one shared with their account (DEV-9). */
    onOpenOtherTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
    onOpenGuestTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    // The day touched in the Planning (epoch day): a new event starts on it (retour d'essai 07/12).
    var chosenDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val addEvent: (() -> Unit)? = onAddEvent?.let { add -> { add(chosenDay?.let(LocalDate::ofEpochDay)) } }
    val fab = rememberFabScroll()
    Box(modifier.fillMaxSize().nestedScroll(fab.connection)) {
        when (state) {
            PlanningUiState.Loading -> SkeletonList(Modifier.fillMaxSize().padding(horizontal = ClaySpacing.screen, vertical = 16.dp))
            PlanningUiState.Error -> ErrorState(onRetry = onRetry)
            is PlanningUiState.Success -> {
                val pollsCard: @Composable () -> Unit = { if (onOpenPolls != null) PlanningPollsCard(polls, onOpenPolls) }
                PlanningV2(
                    state, me, onOpenEvent, onOpenTrip, onShareBirthday,
                    initialMode = initialMode,
                    startDay = startDay,
                    onStartShown = onStartShown,
                    custody = custody,
                    onFamilyFilter = onFamilyFilter,
                    onOpenOtherEvent = onOpenOtherEvent,
                    onOpenOtherTrip = onOpenOtherTrip,
                    onOpenGuestTrip = onOpenGuestTrip,
                    onChosen = { chosenDay = it.toEpochDay() },
                    top = pollsCard.takeIf { onOpenPolls != null && polls.open > 0 },
                )
            }
        }
        if (addEvent != null && state !is PlanningUiState.Loading) {
            PlanningAddButton(
                onClick = { if (onAddPoll == null) addEvent() else choosing = true },
                expanded = fab.expanded,
                modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
            )
        }
    }
    if (choosing && addEvent != null && onAddPoll != null) {
        PlanningAddSheet(onEvent = addEvent, onPoll = onAddPoll, onDismiss = { choosing = false })
    }
}

/** Fictional planning for previews and screenshots. */
internal fun previewPlanning(): PlanningUiState.Success {
    fun item(id: String, title: String, date: LocalDate, time: LocalTime?, place: String?, target: TargetChoice, author: String, manage: Boolean) =
        PlanningItem(Event(id, title, date, time, place, null, target.target, "a", author), target, author, canManage = manage)
    val today = LocalDate.of(2026, 12, 19)
    val day1 = LocalDate.of(2026, 12, 20)
    val day2 = LocalDate.of(2026, 12, 24)
    val noe = Member("c", "Noé", null, LocalDate.of(2016, 12, 20), "h1", MemberProfile.ChildWithoutApp, false, listOf("a"), null)
    return PlanningUiState.Success(
        today = today,
        tripDays = setOf(LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23)),
        days = listOf(
            PlanningDay(
                today,
                listOf(item("0", "Cinéma", today, LocalTime.of(14, 30), null, TargetChoice(EventTarget.ForSelf("a"), null), "Camille", true)),
            ),
            PlanningDay(
                day1,
                birthdays = listOf(Birthday(noe, day1, 10)),
                items = listOf(
                    item("1", "Piscine", day1, LocalTime.of(10, 0), "Centre aquatique", TargetChoice(EventTarget.ForChild("c"), "Noé"), "Camille", true),
                    item("2", "Marché de Noël", day1, null, null, TargetChoice(EventTarget.ForHousehold("h2"), "Foyer Bernard"), "Inès", false),
                ),
            ),
            PlanningDay(
                LocalDate.of(2026, 12, 22),
                items = emptyList(),
                trips = listOf(
                    PlanningTrip(
                        Trip("t1", "Ski à Morzine", LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23), listOf("a"), listOf("a"), "a", "Camille"),
                        listOf("Camille", "Inès"),
                        ongoing = false,
                    ),
                ),
            ),
            PlanningDay(
                day2,
                listOf(item("3", "Repas de Noël", day2, LocalTime.of(19, 30), "Chez les parents", TargetChoice(EventTarget.ForFamily, null), "Camille", true).copy(coming = 7, maybe = 2)),
            ),
        ),
    )
}

@FamiliaPreviews
@Composable
private fun PlanningScreenErrorPreview() {
    FamiliaTheme { Surface { PlanningScreen(PlanningUiState.Error, {}, null, {}) } }
}

/** A day of the planning as the frise shows it: the birthdays, then the events by hour. */
internal fun planningDayItems(day: PlanningDay): List<DayItem> =
    day.birthdays.map {
        DayItem(null, it.member.firstName, null, shortWord(it.member.firstName), DayTone.Party, DayOpen.Birthday(it.member.id))
    } + day.items.map {
        DayItem(it.event.time, it.event.title, null, shortWord(it.event.title), if (isFestive(it.event.title)) DayTone.Party else DayTone.Organise, DayOpen.Event(it.event.id))
    }.sortedWith(compareBy(nullsLast()) { it.time })
