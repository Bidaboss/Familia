package fr.familia.app.feature.planning

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import fr.familia.app.feature.custody.rememberCustody
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.family.FamilyTag
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.familyToday
import fr.familia.app.feature.polls.PollsSummary
import fr.familia.app.core.model.Member
import fr.familia.app.core.share.birthdayShare
import fr.familia.app.core.share.share

/** Connects the Planning tab to its ViewModel. */
@Composable
fun PlanningRoute(
    container: AppContainer?,
    currentMember: Member,
    /** « Un événement » of « + Ajouter », with the day touched in the Planning. */
    onAddEvent: (day: java.time.LocalDate?) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    onOpenTrip: (tripId: String) -> Unit = {},
    /** DEV-9: a trip of a family the member is not in, shared with their account. */
    onOpenGuestTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
    /** Récit 75: « Un sondage » of « + Ajouter », and the card « Sondages »; null while the module is off. */
    onAddPoll: (() -> Unit)? = null,
    onOpenPolls: (() -> Unit)? = null,
    polls: PollsSummary = PollsSummary(),
    /** The day to open on (LocalOpenPlanningOn), shown once; null: today. */
    startDay: java.time.LocalDate? = null,
    onStartShown: () -> Unit = {},
) {
    // Trips show in the planning once their module is switched on (PRD rév. 120).
    val viewModel: PlanningViewModel = viewModel(
        key = "planning-trips",
        factory = viewModelFactory {
            initializer { PlanningViewModel(
                    container?.eventRepository,
                    container?.memberRepository,
                    currentMember.id,
                    rsvps = container?.rsvpRepository,
                    // Always the whole family: no filter by household in the Planning (l'admin le 18/11, 22 h 39).
                    initialScope = PlanningScope.Family,
                    trips = container?.tripRepository,
                ) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val screenContext = LocalContext.current
    // Plusieurs familles (récit 145): a member of several families sees the events of each.
    LaunchedEffect(container, currentMember.email) {
        loadOtherFamilies(container, currentMember)?.let { (open, sources) -> viewModel.setOtherFamilies(open, sources) }
    }
    // DEV-9: the trips of other families shared with this account, as in « Voyages » (l'admin, 20/12).
    val sharedLabel = stringResource(R.string.guest_trip_mark)
    LaunchedEffect(container, currentMember.uid) {
        val uid = currentMember.uid ?: return@LaunchedEffect
        val repo = container?.tripRepository ?: return@LaunchedEffect
        val mine = try {
            currentMember.email?.let { container.memberRepository?.familiesOf(it) }.orEmpty().toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptySet()
        } + container.openFamilyId
        repo.observeGuestTrips(uid)
            .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            .collect { list ->
                // A trip of a family the member belongs to shows as theirs, never twice.
                viewModel.setGuestTrips(
                    list.filter { it.familyId !in mine }.map { shared ->
                        PlanningTrip(
                            shared.trip,
                            listOf(shared.trip.creatorName),
                            ongoing = false,
                            family = FamilyTag(shared.familyId, sharedLabel, 7),
                            guestFamilyId = shared.familyId,
                        )
                    },
                )
            }
    }
    // Récit 135: shown of course in the Planning of the household of the calendar of custody only
    // (l'admin, 30/11); the other households see it on the member's page.
    val custody = rememberCustody(container)
    val families = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by families.collectAsStateWithLifecycle(initialValue = null)
    val shownCustody = custody.takeIf { c ->
        val config = c.config
        config != null && config.householdId == currentMember.householdId && (c.days?.hasUrl == true || c.override != null)
    }?.let { PlanningCustody(it, family) }
    PlanningScreen(
        state = state,
        onRetry = viewModel::retry,
        me = currentMember,
        onOpenEvent = onOpenEvent,
        onOpenTrip = onOpenTrip,
        onOpenGuestTrip = onOpenGuestTrip,
        onOpenOtherTrip = { familyId, tripId -> openTripInFamily(screenContext, container, familyId, tripId) },
        onShareBirthday = ({ birthday -> share(screenContext, birthdayShare(screenContext, birthday, familyToday())) }),
        onAddEvent = onAddEvent,
        onAddPoll = onAddPoll,
        onOpenPolls = onOpenPolls,
        polls = polls,
        startDay = startDay,
        onStartShown = onStartShown,
        custody = shownCustody,
        onFamilyFilter = viewModel::setFamilyFilter,
        onOpenOtherEvent = { familyId, eventId -> openInFamily(screenContext, container, familyId, eventId) },
    )
}
