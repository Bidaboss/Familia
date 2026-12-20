package fr.familia.app.feature.planning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.RsvpRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.canSee
import fr.familia.app.core.model.upcomingBirthdays
import fr.familia.app.feature.events.authorDisplayName
import fr.familia.app.feature.events.canManage
import fr.familia.app.feature.events.edit.TargetChoice
import fr.familia.app.feature.events.targetName
import fr.familia.app.feature.trips.firstNames
import fr.familia.app.feature.trips.list.accountKeys
import fr.familia.app.feature.trips.list.followersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/**
 * Planning tab: upcoming events and the members' next birthdays, day by day (PRD, récit 3).
 * Birthdays are computed from the birth dates, so they come back every year with nothing to type.
 * The list works offline from the Firestore cache, and moves on by itself at midnight.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanningViewModel(
    private val events: EventRepository?,
    private val members: MemberRepository?,
    private val currentMemberId: String,
    private val today: Flow<LocalDate> = currentDayFlow(),
    private val rsvps: RsvpRepository? = null,
    initialScope: PlanningScope = PlanningScope.Family,
    /** Called on each change of the filter (no longer kept on the phone since 16/11). */
    private val saveScope: (PlanningScope) -> Unit = {},
    private val trips: TripRepository? = null,
) : ViewModel() {

    private val attempt = MutableStateFlow(0)
    private val scope = MutableStateFlow(initialScope)

    /** Plusieurs familles (récit 145): the open family's mark and the member's other families. */
    private val others = MutableStateFlow<Pair<FamilyTag?, List<PlanningSource>>>(null to emptyList())
    private val familyFilter = MutableStateFlow<String?>(null)

    /** The other families of a member of several, found once signed in; never for a member of one. */
    fun setOtherFamilies(open: FamilyTag, sources: List<PlanningSource>) {
        others.value = open to sources
    }

    /** DEV-9: the trips of families the member is not in, shared with their account (as in « Voyages »). */
    private val guests = MutableStateFlow<List<PlanningTrip>>(emptyList())

    fun setGuestTrips(list: List<PlanningTrip>) {
        guests.value = list
    }

    /** « Les deux » (null) or one family. */
    fun setFamilyFilter(familyId: String?) {
        familyFilter.value = familyId
    }

    val uiState: StateFlow<PlanningUiState> = combine(attempt, today) { n, day -> n to day }
        .flatMapLatest { (n, day) ->
            if (events == null || members == null) {
                scope.map { PlanningUiState.Success(emptyList(), day, it) } // Firebase not configured (previews).
            } else {
                combine<Pair<List<Event>, Map<String, List<Rsvp>>>, Family, PlanningScope, List<Trip>, PlanningUiState>(
                    events.observeBetween(planningStart(day), planningHorizon(day)).withAnswers(),
                    members.observeFamily(),
                    scope,
                    followedTrips(),
                ) { (list, answers), family, scope, trips ->
                    // The trips of the months gone by too, from November 2026 (l'admin, 01/12).
                    val upcoming = trips.filter { it.endDate >= tripsStart(day) }
                    PlanningUiState.Success(
                        days = days(list, family, answers, day, scope, upcoming),
                        today = day,
                        scope = scope,
                        tripDays = tripDays(upcoming, day),
                        memberAccounts = otherAccounts(family, currentMemberId),
                    )
                }
                    .onStart { if (n > 0) emit(PlanningUiState.Loading) }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        emit(PlanningUiState.Error)
                    }
            }
        }
        .flatMapLatest { state ->
            // Plusieurs familles: the events of the other families beside the open one's.
            if (state !is PlanningUiState.Success) {
                flowOf(state)
            } else {
                combine(otherDays(state.today), familyFilter, guests) { (openTag, extra), filter, shared ->
                    withGuestTrips(withOtherFamilies(state, openTag, extra, filter), shared)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanningUiState.Loading)

    /** The days of each other family, as the open one's (its members, its rights); a failure leaves it out. */
    private fun otherDays(today: LocalDate): Flow<Pair<FamilyTag?, List<OtherFamilyDays>>> =
        others.flatMapLatest { (openTag, sources) ->
            if (sources.isEmpty()) {
                flowOf(openTag to emptyList())
            } else {
                combine(
                    sources.map { source ->
                        combine(
                            source.events.observeBetween(planningStart(today), planningHorizon(today)),
                            source.members.observeFamily(),
                            // The trips followed there too, as in « Voyages » (l'admin, 20/12 : « les voyages dans le planning »).
                            followedTrips(source.trips, source.meId),
                        ) { list, family, trips ->
                            val shown = trips.filter { it.endDate >= tripsStart(today) }
                            OtherFamilyDays(
                                source.tag,
                                days(list, family, emptyMap(), today, PlanningScope.Family, shown, meId = source.meId),
                                otherAccounts(family, source.meId),
                            )
                        }
                            .onStart { emit(OtherFamilyDays(source.tag, emptyList())) }
                            .catch { e ->
                                if (e is CancellationException) throw e
                                emit(OtherFamilyDays(source.tag, emptyList()))
                            }
                    },
                ) { parts -> openTag to parts.toList() }
            }
        }

    fun retry() {
        attempt.update { it + 1 }
    }

    /** « Toute la famille » or « Mon foyer »; the choice is kept on the phone. */
    fun setScope(value: PlanningScope) {
        if (scope.value == value) return
        scope.value = value
        saveScope(value)
    }

    /**
     * The answers to the events shown only, listened to again only when the events themselves come
     * or go (an edited title keeps them). The same query is listened to twice: the Firestore SDK
     * shares one listener for identical queries, so it is read once. The counters are a bonus: if
     * they cannot load, the planning still shows, without them.
     */
    private fun Flow<List<Event>>.withAnswers(): Flow<Pair<List<Event>, Map<String, List<Rsvp>>>> =
        combine(this, map { list -> list.map { it.id } }.distinctUntilChanged().flatMapLatest(::answers)) { list, answers ->
            list to answers
        }

    private fun answers(eventIds: List<String>): Flow<Map<String, List<Rsvp>>> =
        (rsvps?.observeRsvpsOf(eventIds) ?: flowOf(emptyMap()))
            .onStart { emit(emptyMap()) }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(emptyMap())
            }

    /** Trips are a bonus too: if they cannot load, the planning still shows, without them. */
    private fun followedTrips(repo: TripRepository? = trips, memberId: String = currentMemberId): Flow<List<Trip>> =
        (repo?.observeFollowedTrips(memberId) ?: flowOf(emptyList()))
            .onStart { emit(emptyList()) }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }

    /** Every day of [trips] from [planningStart] on, at most a year ahead (the span of the month view). */
    private fun tripDays(trips: List<Trip>, today: LocalDate): Set<LocalDate> {
        val last = today.plusYears(1)
        return trips.flatMap { trip ->
            generateSequence(maxOf(trip.startDate, tripsStart(today))) { it.plusDays(1) }
                .takeWhile { it <= trip.endDate && it <= last }
                .toList()
        }.toSet()
    }

    private fun days(
        list: List<Event>,
        family: Family,
        answers: Map<String, List<Rsvp>>,
        today: LocalDate,
        scope: PlanningScope,
        trips: List<Trip> = emptyList(),
        meId: String = currentMemberId,
    ): List<PlanningDay> {
        val me = family.members.firstOrNull { it.id == meId }
        val byId = family.members.associateBy { it.id }
        val myKeys = me?.let(::accountKeys).orEmpty()
        // An answer from a member who has left the family no longer counts.
        val memberIds = family.members.map { it.id }.toSet()
        // An event only shows to those it concerns, in « Famille » as in « Mon foyer » (l'admin, 30/11);
        // every birthday stays (PRD, carte AVIS-8).
        val shown = list.filter { canSee(it, me, family) }
        val eventsByDay = shown.groupBy { it.date }
        // The birthdays of the months gone by too (one at most per member in that span).
        val gone = upcomingBirthdays(family.members, planningStart(today)).filter { it.date < today }
        val birthdaysByDay = (gone + upcomingBirthdays(family.members, today)).groupBy { it.date }
        val tripsByDay = tripsByDay(trips, today)
        return (eventsByDay.keys + birthdaysByDay.keys + tripsByDay.keys).sorted().map { date ->
            PlanningDay(
                date = date,
                birthdays = birthdaysByDay[date].orEmpty(),
                trips = tripsByDay[date].orEmpty().map {
                    PlanningTrip(
                        it,
                        firstNames(it.participantIds, family),
                        ongoing = it.startDate <= today && it.endDate >= today,
                        followers = followersOf(it, byId, meId) - myKeys,
                    )
                },
                items = eventsByDay[date].orEmpty().map { event ->
                    val isMe = event.target is EventTarget.ForSelf && event.target.memberId == meId
                    PlanningItem(
                        event = event,
                        target = TargetChoice(event.target, if (isMe) null else targetName(event.target, family)),
                        authorName = authorDisplayName(event, family),
                        author = family.members.firstOrNull { it.id == event.authorId },
                        canManage = me != null && canManage(event, me, family),
                        coming = answers[event.id].orEmpty().count { it.memberId in memberIds && it.status == RsvpStatus.Yes },
                        maybe = answers[event.id].orEmpty().count { it.memberId in memberIds && it.status == RsvpStatus.Maybe },
                        comers = answers[event.id].orEmpty().filter { it.status == RsvpStatus.Yes }
                            .mapNotNull { answer -> family.members.firstOrNull { it.id == answer.memberId } },
                    )
                },
            )
        }
    }
}

/**
 * The last day the planning reads: the end of the last month the month view reaches
 * ([MONTHS_AHEAD]). An event further ahead, and its answers, are not read at all (lectures
 * Firestore): a series that repeats for years no longer costs a listener per occurrence.
 */
internal fun planningHorizon(today: LocalDate): LocalDate =
    YearMonth.from(today).plusMonths(MONTHS_AHEAD.toLong()).atEndOfMonth()

/** The first day the planning reads: the 1st of the month [MONTHS_BACK] months before today's. */
internal fun planningStart(today: LocalDate): LocalDate =
    YearMonth.from(today).minusMonths(MONTHS_BACK.toLong()).atDay(1)

/** The first day of the trips of the months gone by: the planning's, but not before November 2026. */
internal fun tripsStart(today: LocalDate): LocalDate = maxOf(planningStart(today), LocalDate.of(2026, 11, 1))

/**
 * A trip shows on EVERY day it covers, so the day touched in the Planning gives « JOUR 2 sur 6 »
 * and not only the first one (l'admin, 05/12). Inside the days the Planning reads: from the trips'
 * start ([tripsStart]) to [planningHorizon].
 */
internal fun tripsByDay(trips: List<Trip>, today: LocalDate): Map<LocalDate, List<Trip>> {
    val from = tripsStart(today)
    val to = planningHorizon(today)
    return trips.flatMap { trip ->
        generateSequence(maxOf(trip.startDate, from)) { it.plusDays(1) }
            .takeWhile { it <= minOf(trip.endDate, to) }
            .map { it to trip }
            .toList()
    }.groupBy({ it.first }, { it.second })
}

/** Another family of a member of several (récit 145): its repositories, and who the member is there. */
class PlanningSource(
    val tag: FamilyTag,
    val events: EventRepository,
    val members: MemberRepository,
    val meId: String,
    /** Its trips, those the member follows there; null: none shown. */
    val trips: TripRepository? = null,
)

/** The days of another family, and the accounts of its members other than the one who looks (DESIGN-2). */
internal data class OtherFamilyDays(val tag: FamilyTag, val days: List<PlanningDay>, val accounts: Set<String> = emptySet())

/** The accounts of [family]'s members other than [meId] and the accounts of [meId] (the same person elsewhere). */
internal fun otherAccounts(family: Family, meId: String): Set<String> {
    val mine = family.members.firstOrNull { it.id == meId }?.let(::accountKeys).orEmpty()
    return family.members.filter { it.id != meId }.flatMap(::accountKeys).toSet() - mine
}

/**
 * Plusieurs familles (récit 145): the open family's days and those of the other families, merged
 * day by day, each event and trip marked with its family; [filter] keeps one family (null: all).
 * Nothing changes for a member of one family (no other family). DESIGN-2 (17/12): a trip that
 * concerns every family of the member shows no mark, as in « Voyages ».
 */
internal fun withOtherFamilies(
    state: PlanningUiState.Success,
    openTag: FamilyTag?,
    extra: List<OtherFamilyDays>,
    filter: String?,
): PlanningUiState.Success {
    if (openTag == null || extra.isEmpty()) return state
    val all = listOf(OtherFamilyDays(openTag, state.days, state.memberAccounts)) + extra
    val kept = all.filter { filter == null || it.tag.id == filter }
    fun mark(trip: PlanningTrip, tag: FamilyTag) = trip.copy(
        family = tag,
        sharedByAllMyFamilies = all.all { other -> other.tag.id == tag.id || trip.followers.any { it in other.accounts } },
    )
    val byDate = kept.flatMap { part ->
        part.days.map { day -> day.copy(items = day.items.map { it.copy(family = part.tag) }, trips = day.trips.map { mark(it, part.tag) }) }
    }
        .groupBy { it.date }
    val days = byDate.toSortedMap().map { (date, parts) ->
        PlanningDay(
            date = date,
            items = parts.flatMap { it.items }.sortedWith(compareBy<PlanningItem, java.time.LocalTime?>(nullsFirst()) { it.event.time }),
            // A member of both families has one birthday, not two.
            birthdays = parts.flatMap { it.birthdays }.distinctBy { it.member.firstName to it.date },
            trips = parts.flatMap { it.trips }.distinctBy { it.trip.id },
        )
    }
    // The green dots of the month: the days of the trips kept only (a family filtered out loses its own).
    val openKept = kept.any { it.tag.id == openTag.id }
    val tripDays = (if (openKept) state.tripDays else emptySet()) + days.filter { it.trips.isNotEmpty() }.map { it.date }
    return state.copy(days = days, families = all.map { it.tag }, familyFilter = filter, tripDays = tripDays)
}

/**
 * DEV-9: the trips of families the member is not in, shared with their account, on every day they
 * cover, as in « Voyages ». Only while every family is shown (a filter on one family hides them).
 */
internal fun withGuestTrips(state: PlanningUiState.Success, shared: List<PlanningTrip>): PlanningUiState.Success {
    if (shared.isEmpty() || state.familyFilter != null) return state
    val mine = state.days.flatMap { day -> day.trips.map { it.trip.id } }.toSet()
    val byId = shared.filter { it.trip.id !in mine }.associateBy { it.trip.id }
    if (byId.isEmpty()) return state
    val byDay = tripsByDay(byId.values.map { it.trip }, state.today)
    val existing = state.days.associateBy { it.date }
    val days = (existing.keys + byDay.keys).sorted().map { date ->
        val day = existing[date] ?: PlanningDay(date, emptyList())
        val added = byDay[date].orEmpty().mapNotNull { byId[it.id] }.map { it.copy(ongoing = it.trip.startDate <= state.today && it.trip.endDate >= state.today) }
        if (added.isEmpty()) day else day.copy(trips = day.trips + added)
    }
    return state.copy(days = days, tripDays = state.tripDays + byDay.keys)
}
