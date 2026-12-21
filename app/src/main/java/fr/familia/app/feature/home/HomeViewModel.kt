package fr.familia.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.BringRepository
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.PollRepository
import fr.familia.app.core.data.RsvpRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.model.TripArrival
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate

/**
 * The Accueil tab (PRD, récit 29): what I have to do, the coming week, birthdays and the trips I
 * follow. Each module only feeds its card while it is switched on (a null
 * repository), and a card that cannot load stays hidden rather than blocking the others.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val members: MemberRepository?,
    private val events: EventRepository?,
    private val currentMemberId: String,
    private val rsvps: RsvpRepository? = null,
    private val trips: TripRepository? = null,
    private val today: Flow<LocalDate> = currentDayFlow(),
    /** Null while the polls module is off: no block « Sondages ». */
    private val polls: PollRepository? = null,
    private val clock: () -> Instant = Instant::now,
    /** « À apporter » (19/12): the lists I have not answered join « Ma journée ». */
    private val bring: BringRepository? = null,
) : ViewModel() {

    /** Plusieurs familles (AUDIT-3): the other families of a member of several, for « Ma journée ». */
    private val others = MutableStateFlow<List<HomeSource>>(emptyList())

    /** The other families of a member of several, found once signed in; never for a member of one. */
    fun setOtherFamilies(sources: List<HomeSource>) {
        others.value = sources
    }

    /** Read once and shared by the cards, so no card adds its own listener on the family. */
    private val family: Flow<Family>? =
        members?.observeFamily()?.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val uiState: StateFlow<HomeUiState> = today
        .flatMapLatest { day ->
            val shared = family
            if (shared == null || events == null) {
                flowOf(HomeUiState.Ready(day)) // Firebase not configured (previews).
            } else {
                // Only the weeks the home screen shows, and only my own answers (lectures Firestore).
                val window = events.observeBetween(day, day.plusDays(HomeWindow.TODO_DAYS))
                val answersFlow = myAnswers(rsvps, currentMemberId, window)
                val open: Flow<HomeUiState> = combine(
                    shared,
                    window,
                    answersFlow,
                    combine(followedTrips(shared, day), openPolls()) { t, p -> t to p },
                    // Firestore shares one listener between identical queries: the window is read once.
                    bringLists(bring, currentMemberId, shared, window, answersFlow, day),
                ) { fam, list, answers, extras, lists ->
                    val me = fam.members.firstOrNull { it.id == currentMemberId }
                    if (me == null) {
                        HomeUiState.Ready(day)
                    } else {
                        val (asked, votes) = extras.second
                        val now = clock()
                        val toVote = pollsToVote(me, asked, votes, now, day)
                        homeState(me, fam, day, list, answers, extras.first, toVote, pollsVoted(me, asked, votes, now), pollsOn = polls != null, bring = lists)
                    }
                }.catch { e ->
                    if (e is CancellationException) throw e
                    emit(HomeUiState.Ready(day))
                }
                // AUDIT-3: what waits for me in my other families joins « Ma journée », marked.
                combine(open, otherFamiliesLines(day)) { state, parts -> if (state is HomeUiState.Ready) withOtherFamilies(state, parts) else state }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    /** The trips I follow that are not over, with the last « Bien arrivé » of the ongoing ones. */
    private fun followedTrips(family: Flow<Family>, day: LocalDate): Flow<List<HomeTrip>> {
        val repo = trips ?: return flowOf(emptyList())
        val shown = bonus(repo.observeFollowedTrips(currentMemberId), emptyList()).map { shownTrips(it, day) }.distinctUntilChanged()
        return shown.flatMapLatest { list ->
            val ongoing = list.filter { it.startDate <= day }
            val arrivals: Flow<Map<String, TripArrival?>> = if (ongoing.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(ongoing.map { trip -> bonus(repo.observeSteps(trip.id).map { trip.id to lastArrival(it) }, trip.id to null) }) {
                    it.toMap()
                }
            }
            combine(arrivals, family) { found, fam -> homeTrips(list, found, fam, day) }
        }
    }

    /**
     * AUDIT-3 (l'admin, 21/12): for each other family of mine, its events to answer, its lists « À
     * apporter » and its events of the week, read as for the open family. A family that cannot load
     * is left out, the others still show.
     */
    private fun otherFamiliesLines(day: LocalDate): Flow<List<HomeElsewhere>> =
        others.flatMapLatest { sources ->
            if (sources.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(
                    sources.map { source ->
                        val theirs = source.members.observeFamily().shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)
                        val window = source.events.observeBetween(day, day.plusDays(HomeWindow.TODO_DAYS))
                        val answers = myAnswers(source.rsvps, source.meId, window)
                        combine(theirs, window, answers, bringLists(source.bring, source.meId, theirs, window, answers, day)) { fam, list, mine, lists ->
                            val me = fam.members.firstOrNull { it.id == source.meId }
                            if (me == null) HomeElsewhere(source.tag) else elsewhere(source.tag, me, fam, day, list, mine, lists)
                        }
                            .onStart { emit(HomeElsewhere(source.tag)) }
                            .catch { e ->
                                if (e is CancellationException) throw e
                                emit(HomeElsewhere(source.tag))
                            }
                    },
                ) { it.toList() }
            }
        }

    /**
     * The lists « À apporter » of the events [memberId] comes or may come to (19/12): their lines and
     * who said « Non concerné », two small listeners per such event. Read again only when those events change.
     */
    private fun bringLists(
        bringRepo: BringRepository?,
        memberId: String,
        family: Flow<Family>,
        window: Flow<List<Event>>,
        answers: Flow<Map<String, List<Rsvp>>>,
        day: LocalDate,
    ): Flow<Map<String, HomeBring>> {
        val repo = bringRepo ?: return flowOf(emptyMap())
        // Only the events that have a list (bringLists, one small query): no listener on the others.
        val withList = bonus(repo.observeLists(day).map { lists -> lists.map { it.eventId }.toSet() }, emptySet())
        val ids = combine(family, window, answers, withList) { fam, list, mine, listed ->
            val me = fam.members.firstOrNull { it.id == memberId } ?: return@combine emptyList()
            bringCandidates(me, fam, list, mine, day).map { it.id }.filter { it in listed }
        }.distinctUntilChanged()
        return ids.flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    list.map { id ->
                        // « Non concerné » unreadable (rules not published yet): the list still waits for me.
                        val out = repo.observeOut(id).catch { e ->
                            if (e is CancellationException) throw e
                            emit(emptySet())
                        }
                        bonus(combine(repo.observe(id), out) { items, said -> id to HomeBring(items, said) }, id to HomeBring(emptyList(), emptySet()))
                    },
                ) { it.toMap() }
            }
        }.onStart { emit(emptyMap()) }
    }

    /** The open polls that ask me, with their votes: one listener per such poll, a handful at most. */
    private fun openPolls(): Flow<Pair<List<Poll>, Map<String, List<PollVote>>>> {
        val repo = polls ?: return flowOf(emptyList<Poll>() to emptyMap())
        val asked = bonus(repo.observeMine(currentMemberId), emptyList())
            .map { list -> list.filter { showsOnHome(it, clock()) && currentMemberId in it.askedIds } }
            .distinctUntilChanged()
        return asked.flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(list to emptyMap())
            } else {
                combine(list.map { poll -> bonus(repo.observeVotes(poll.id).map { poll.id to it }, poll.id to emptyList()) }) {
                    list to it.toMap()
                }
            }
        }
    }

    /** A card that cannot load shows nothing, and the others still show. */
    private val _answerFailed = MutableStateFlow(false)

    /** Set when an answer from the Accueil (« Je viens » · « Peut-être » · « Non ») did not reach the server. */
    val answerFailed: StateFlow<Boolean> = _answerFailed.asStateFlow()

    /**
     * My own answer to an event, straight from « À faire » (R1 bis). The card leaves the list once
     * the answer is read back, as if it was given on the event. [familyId]: an event of another
     * family of mine (AUDIT-3), answered there as the member I am there.
     */
    fun answer(eventId: String, status: RsvpStatus, familyId: String? = null) {
        val source = familyId?.let { id -> others.value.firstOrNull { it.tag.id == id } ?: return }
        val repo = (if (source != null) source.rsvps else rsvps) ?: return
        val memberId = source?.meId ?: currentMemberId
        viewModelScope.launch {
            try {
                // Offline, the write waits in the cache and is sent later: not a failure.
                withTimeoutOrNull(ANSWER_TIMEOUT_MILLIS) {
                    repo.setRsvp(eventId, memberId, status, answeredBy = memberId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _answerFailed.value = true
            }
        }
    }

    fun answerFailureShown() {
        _answerFailed.value = false
    }

    /** The answers of [memberId] to the events of [window]; read again only when the list of events changes. */
    private fun myAnswers(answersRepo: RsvpRepository?, memberId: String, window: Flow<List<Event>>): Flow<Map<String, List<Rsvp>>> {
        val repo = answersRepo ?: return flowOf(emptyMap())
        return window.map { list -> list.map { it.id } }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                // Unreadable: every answer stays unknown rather than « à répondre » (note C de #317).
                repo.observeAnswersOf(memberId, ids).catch { e ->
                    if (e is CancellationException) throw e
                    emit(ids.associateWith { emptyList<Rsvp>() })
                }
            }
            .onStart { emit(emptyMap()) }
    }

    private fun <T> bonus(source: Flow<T>?, empty: T): Flow<T> =
        (source ?: flowOf(empty))
            .onStart { emit(empty) }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(empty)
            }
}

private const val ANSWER_TIMEOUT_MILLIS = 10_000L

/** Another family of a member of several (AUDIT-3): its repositories, its mark, and who the member is there. */
class HomeSource(
    val tag: FamilyTag,
    val events: EventRepository,
    val members: MemberRepository,
    val meId: String,
    val rsvps: RsvpRepository? = null,
    val bring: BringRepository? = null,
)
