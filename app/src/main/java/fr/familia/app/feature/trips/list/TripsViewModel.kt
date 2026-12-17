package fr.familia.app.feature.trips.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.trips.TripPhase
import fr.familia.app.feature.trips.canCreateTrip
import fr.familia.app.feature.trips.firstNames
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.feature.trips.tripPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import fr.familia.app.core.family.FamilyTag

sealed interface TripsUiState {
    data object Loading : TripsUiState
    data object Error : TripsUiState

    /** Ongoing trips first, then upcoming ones, then past ones, most recent first. */
    data class Success(
        val ongoing: List<TripSummary>,
        val upcoming: List<TripSummary>,
        val past: List<TripSummary>,
        val today: LocalDate,
        /** Adults only: a child never creates a trip (PRD rév. 131). */
        val canCreate: Boolean = true,
        /** The accounts of the members of this family other than the one who looks (DESIGN-2), never shown. */
        val memberAccounts: Set<String> = emptySet(),
    ) : TripsUiState {
        val isEmpty: Boolean get() = ongoing.isEmpty() && upcoming.isEmpty() && past.isEmpty()
    }
}

/** The trips this member follows (PRD, récit 12): only those, as the rules allow. */
@OptIn(ExperimentalCoroutinesApi::class)
class TripsViewModel(
    private val trips: TripRepository?,
    private val members: MemberRepository?,
    private val currentMemberId: String,
    private val today: Flow<LocalDate> = currentDayFlow(),
) : ViewModel() {

    private val attempt = MutableStateFlow(0)

    /** Plusieurs familles (récit 145): the open family's mark and the member's other families. */
    private val others = MutableStateFlow<Pair<FamilyTag?, List<TripsSource>>>(null to emptyList())

    /** The other families of a member of several, found once signed in; never for a member of one. */
    fun setOtherFamilies(open: FamilyTag, sources: List<TripsSource>) {
        others.value = open to sources
    }

    /** Plusieurs familles (DEV-9): the trips of other families this member follows as a guest. */
    private val guests = MutableStateFlow<List<TripSummary>>(emptyList())

    fun setGuestTrips(list: List<TripSummary>) {
        guests.value = list
    }

    val uiState: StateFlow<TripsUiState> = attempt
        .flatMapLatest { n ->
            if (trips == null || members == null) {
                today.flatMapLatest { flowOf(TripsUiState.Success(emptyList(), emptyList(), emptyList(), it)) }
            } else {
                trips.observeFollowedTrips(currentMemberId).flatMapLatest { list ->
                    combine(placesOf(trips, list), members.observeFamily(), today) { places, family, day -> state(list, family, day, places) }
                }
                    .onStart { if (n > 0) emit(TripsUiState.Loading) }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        emit(TripsUiState.Error)
                    }
            }
        }
        .flatMapLatest { state ->
            // Plusieurs familles: the trips followed in the other families beside the open one's.
            if (state !is TripsUiState.Success) {
                flowOf(state)
            } else {
                combine(otherTrips(), guests) { (openTag, extra), shared -> withGuestTrips(withOtherFamilies(state, openTag, extra), shared) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TripsUiState.Loading)

    fun retry() {
        attempt.update { it + 1 }
    }

    /** The trips the member follows in each other family, as there; a family that cannot be read is left out. */
    private fun otherTrips(): Flow<Pair<FamilyTag?, List<Pair<FamilyTag, TripsUiState.Success>>>> =
        others.flatMapLatest { (openTag, sources) ->
            if (sources.isEmpty()) {
                flowOf(openTag to emptyList())
            } else {
                combine(
                    sources.map { source ->
                        source.trips.observeFollowedTrips(source.meId).flatMapLatest { list ->
                            combine(placesOf(source.trips, list), source.members.observeFamily(), today) { places, family, day ->
                                (summaries(list, family, day, places, source.meId) as? TripsUiState.Success)?.let { source.tag to it }
                            }
                        }
                            .onStart { emit(null) }
                            .catch { e -> if (e is CancellationException) throw e else emit(null) }
                    },
                ) { parts -> openTag to parts.filterNotNull() }
            }
        }

    /** Where it goes (its first destination with a position, else its first step with one) and how far (E-31). A trip whose steps cannot be read has neither. */
    private fun placesOf(repo: TripRepository, list: List<Trip>): Flow<Map<String, TripWhere>> =
        if (list.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(
                list.map { trip ->
                    combine(repo.observeSteps(trip.id), repo.observeOwnCover(trip.id)) { steps, cover -> steps to cover }
                        .map { (steps, cover) ->
                            // Its first destination, never a transport nor its departure (retour du 25/11 soir); a trip
                            // without a stay takes the first arrival or activity.
                            val first = fr.familia.app.feature.trips.detail.coverPlaces(trip, steps).firstOrNull { it.fromStep }
                            trip.id to TripWhere(
                                point = first?.point ?: steps.firstOrNull { it.hasPosition }?.let { GeoPoint(it.lat!!, it.lng!!) },
                                name = first?.name,
                                km = fr.familia.app.feature.trips.detail.tripFigures(trip, steps, 0)?.distanceKm,
                                // Récit 124 b: the photo added by hand, the only one (no search, 29/11).
                                cover = cover,
                            )
                        }
                        .catch { e -> if (e is CancellationException) throw e else emit(trip.id to TripWhere(null, null, null)) }
                },
            ) { pairs -> pairs.toMap() }
        }

    private fun state(list: List<Trip>, family: Family, day: LocalDate, places: Map<String, TripWhere>): TripsUiState =
        summaries(list, family, day, places, currentMemberId)

    private fun summaries(list: List<Trip>, family: Family, day: LocalDate, places: Map<String, TripWhere>, currentMemberId: String): TripsUiState {
        val byId = family.members.associateBy { it.id }
        val myKeys = byId[currentMemberId]?.let(::accountKeys).orEmpty()
        val byPhase = list.map { trip ->
            TripSummary(
                trip,
                firstNames(trip.participantIds, family),
                people = trip.participantIds.mapNotNull { byId[it] },
                isParticipant = currentMemberId in trip.participantIds,
                place = places[trip.id]?.point,
                placeName = places[trip.id]?.name?.ifEmpty { null },
                distanceKm = places[trip.id]?.km,
                cover = places[trip.id]?.cover,
                followers = followersOf(trip, byId, currentMemberId) - myKeys,
            )
        }
            .groupBy { tripPhase(it.trip, day) }
        return TripsUiState.Success(
            ongoing = byPhase[TripPhase.Ongoing].orEmpty(),
            upcoming = byPhase[TripPhase.Upcoming].orEmpty(),
            past = byPhase[TripPhase.Past].orEmpty().reversed(),
            today = day,
            canCreate = family.members.firstOrNull { it.id == currentMemberId }?.let(::canCreateTrip) == true,
            memberAccounts = family.members.filter { it.id != currentMemberId }.flatMap(::accountKeys).toSet() - myKeys,
        )
    }
}

/** Another family of a member of several (récit 145): its trips and members, and who the member is there. */
class TripsSource(val tag: FamilyTag, val trips: TripRepository, val members: MemberRepository, val meId: String)

/**
 * Plusieurs familles (récit 145): the trips the member follows in each family, each marked with its
 * family, in the order of the list. Nothing changes for a member of one family. DESIGN-2 (17/12): a
 * trip that concerns every family of the member (created in one, followed in the others) shows no
 * mark; a trip of one of their families keeps it.
 */
internal fun withOtherFamilies(state: TripsUiState.Success, openTag: FamilyTag?, extra: List<Pair<FamilyTag, TripsUiState.Success>>): TripsUiState.Success {
    if (openTag == null || extra.isEmpty()) return state
    val families = listOf(openTag to state) + extra
    fun mark(list: List<TripSummary>, tag: FamilyTag) = list.map { trip ->
        val all = families.all { (other, s) -> other.id == tag.id || trip.followers.any { it in s.memberAccounts } }
        trip.copy(family = tag, sharedByAllMyFamilies = all)
    }
    return state.copy(
        ongoing = (mark(state.ongoing, openTag) + extra.flatMap { (tag, s) -> mark(s.ongoing, tag) }).sortedBy { it.trip.startDate },
        upcoming = (mark(state.upcoming, openTag) + extra.flatMap { (tag, s) -> mark(s.upcoming, tag) }).sortedBy { it.trip.startDate },
        past = (mark(state.past, openTag) + extra.flatMap { (tag, s) -> mark(s.past, tag) }).sortedByDescending { it.trip.startDate },
    )
}

/**
 * Who follows [trip] by their accounts: its participants and readers of its family, and its
 * followers of another family (guestUids). Read on the phone only: nothing is added to the trip (audit F1).
 */
internal fun followersOf(trip: Trip, byId: Map<String, fr.familia.app.core.model.Member>, currentMemberId: String): Set<String> =
    (trip.participantIds + trip.readerIds).distinct().filter { it != currentMemberId }.flatMap { id -> byId[id]?.let(::accountKeys).orEmpty() }.toSet() +
        trip.guests.filterNot { it.isPending }.map { "uid:${it.uid}" }

/** Plusieurs familles (DEV-9): the trips followed as a guest, each in its place by its dates. */
internal fun withGuestTrips(state: TripsUiState.Success, shared: List<TripSummary>): TripsUiState.Success {
    if (shared.isEmpty()) return state
    val byPhase = shared.groupBy { tripPhase(it.trip, state.today) }
    return state.copy(
        ongoing = (state.ongoing + byPhase[TripPhase.Ongoing].orEmpty()).sortedBy { it.trip.startDate },
        upcoming = (state.upcoming + byPhase[TripPhase.Upcoming].orEmpty()).sortedBy { it.trip.startDate },
        past = (state.past + byPhase[TripPhase.Past].orEmpty()).sortedByDescending { it.trip.startDate },
    )
}

/** What the steps of a trip tell the list: where it goes, its name, how far it goes. */
private data class TripWhere(val point: GeoPoint?, val name: String?, val km: Int?, val cover: fr.familia.app.core.place.PlacePhoto? = null)
