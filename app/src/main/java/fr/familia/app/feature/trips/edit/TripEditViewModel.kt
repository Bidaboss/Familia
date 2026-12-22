package fr.familia.app.feature.trips.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripKind
import fr.familia.app.core.model.TripLandscape
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.pickGroups
import fr.familia.app.feature.trips.canCreateTrip
import fr.familia.app.feature.trips.canManageTrip
import fr.familia.app.feature.trips.participantChoices
import fr.familia.app.feature.trips.tripAudience
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A member offered in the form, with their household name to tell two namesakes apart. */
/** Plusieurs familles (DEV-9): a member of another family of the creator, who may follow the trip. */
data class GuestChoice(val memberId: String, val uid: String, val name: String, val familyId: String)

/**
 * The members of one other family, under its name, for « Qui suit le voyage ? ». [byHousehold]: the
 * same members by household, as the creator's own family shows them (retour d'essai du 17/12).
 */
data class GuestGroup(
    val tag: fr.familia.app.core.family.FamilyTag,
    val people: List<GuestChoice>,
    val members: List<Member>,
    val byHousehold: List<fr.familia.app.core.ui.PickGroup> = emptyList(),
)

data class MemberChoice(val id: String, val firstName: String, val householdName: String?, val locked: Boolean = false, val householdId: String? = null)

sealed interface TripEditUiState {
    data object Loading : TripEditUiState

    /** Deleted meanwhile, or not a trip this member may edit. */
    data object Unavailable : TripEditUiState

    data class Editing(
        val form: TripForm,
        val isNew: Boolean,
        /** Who may take part; the creator is locked. */
        val participants: List<MemberChoice>,
        /** The whole family: who follows the trip. */
        val readers: List<MemberChoice>,
        /** [participants] and [readers] by household, for the pickers (règle de l'admin, 17/11). */
        val participantGroups: List<PickGroup> = emptyList(),
        val readerGroups: List<PickGroup> = emptyList(),
        /** Plusieurs familles (DEV-9): the creator's other families, empty for a member of one. */
        val guestGroups: List<GuestGroup> = emptyList(),
        val errors: Set<TripFormError>,
        val hasChanges: Boolean = false,
        val isSaving: Boolean = false,
        val saveFailed: Boolean = false,
    ) : TripEditUiState

    /** Saved or deleted (or queued until the network is back). [tripId] is the trip to open next. */
    data class Done(val tripId: String?, val deleted: Boolean) : TripEditUiState
}

/**
 * Create a trip ([tripId] null), or edit and delete one (PRD, récits 11 and 12). By default, the
 * whole family follows it; the creator unticks whoever should not see it.
 */
class TripEditViewModel(
    private val trips: TripRepository?,
    private val members: MemberRepository?,
    private val currentMemberId: String,
    private val tripId: String?,
    private val writeTimeoutMillis: Long = 4_000,
    /** Keeps the draft when Android stops the app in the background (audit design n° 3). */
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    private val _uiState = MutableStateFlow<TripEditUiState>(TripEditUiState.Loading)
    val uiState: StateFlow<TripEditUiState> = _uiState.asStateFlow()

    private var original: Trip? = null
    private var me: Member? = null
    private var editedId = ""
    private var initialForm = TripForm()
    private var showErrors = false
    private var familyIds: Set<String> = emptySet()

    /** Followers of the foyer de test, not shown in the form: saving keeps them. */
    private var testReaders: List<String> = emptyList()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val tripRepo = trips ?: return
        val memberRepo = members ?: return
        val loaded = try {
            val family = memberRepo.observeFamily().first()
            family to tripId?.let { tripRepo.getTrip(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        val family: Family = loaded?.first ?: return unavailable()
        val existing = loaded.second
        val current = family.members.firstOrNull { it.id == currentMemberId } ?: return unavailable()
        if (tripId != null && (existing == null || !canManageTrip(existing, current, family))) return unavailable()
        if (tripId == null && !canCreateTrip(current)) return unavailable()

        me = current
        original = existing
        testReaders = family.testMembersAmong(existing?.readerIds.orEmpty())
        familyIds = tripAudience(family).map { it.id }.toSet()
        // Kept with the draft: a trip saved just before Android stopped the app is not written twice.
        editedId = existing?.id ?: savedState.get<String>(DRAFT_ID) ?: tripRepo.newTripId().also { savedState[DRAFT_ID] = it }
        val creatorId = existing?.creatorId ?: current.id
        val households = family.households.associate { it.id to it.name }
        fun choice(m: Member) = MemberChoice(m.id, m.firstName, households[m.householdId], locked = m.id == creatorId, householdId = m.householdId)
        // Editing keeps the participants already chosen, even those this member could not add.
        val offered = participantChoices(current, family)
        val kept = family.members.filter { it.id in existing?.participantIds.orEmpty() && offered.none { o -> o.id == it.id } }
        initialForm = existing?.let { TripForm.from(it) }
            ?: TripForm(participantIds = setOf(current.id), readerIds = familyIds)
        val form = restoreDraft() ?: initialForm
        _uiState.value = TripEditUiState.Editing(
            form = form,
            hasChanges = form != initialForm,
            isNew = existing == null,
            participants = (offered + kept).map(::choice),
            readers = tripAudience(family).sortedBy { it.firstName.lowercase() }.map { choice(it).copy(locked = false) },
            participantGroups = pickGroups(offered + kept, family, current.householdId),
            readerGroups = pickGroups(tripAudience(family), family, current.householdId),
            errors = emptySet(),
        )
    }

    /**
     * Plusieurs familles (DEV-9): the members of the creator's other families, with the app or not
     * yet ([pending]: those waiting for their first sign-in). The guests already following the trip,
     * or waiting to, come ticked.
     */
    fun setGuestChoices(groups: List<GuestGroup>, pending: List<fr.familia.app.core.model.TripGuest> = emptyList()) {
        val state = _uiState.value as? TripEditUiState.Editing ?: return
        if (groups.isEmpty()) return
        original?.let { trip -> original = trip.copy(guests = (trip.guests + pending).distinctBy { it.uid }) }
        val known = original?.guests.orEmpty().map { it.uid }.toSet()
        val ticked = tickedGuests(groups.flatMap { it.people }, known)
        guestChoices = groups.flatMap { it.people }
        if (initialForm.guestIds != ticked) {
            val wasInitial = state.form == initialForm
            initialForm = initialForm.copy(guestIds = ticked)
            val form = if (wasInitial) initialForm else state.form.copy(guestIds = state.form.guestIds + ticked)
            _uiState.value = state.copy(form = form, guestGroups = groups, hasChanges = form != initialForm)
        } else {
            _uiState.value = state.copy(guestGroups = groups)
        }
    }

    private var guestChoices: List<GuestChoice> = emptyList()

    private fun unavailable() {
        _uiState.value = TripEditUiState.Unavailable
    }

    fun update(change: (TripForm) -> TripForm) {
        val state = _uiState.value as? TripEditUiState.Editing ?: return
        val form = change(state.form)
        keepDraft(form)
        _uiState.value = state.copy(
            form = form,
            errors = if (showErrors) validate(form) else emptySet(),
            hasChanges = form != initialForm,
            saveFailed = false,
        )
    }

    private fun keepDraft(form: TripForm) {
        savedState[DRAFT_TITLE] = form.title
        savedState[DRAFT_START] = form.startDate?.toString().orEmpty()
        savedState[DRAFT_END] = form.endDate?.toString().orEmpty()
        savedState[DRAFT_PARTICIPANTS] = ArrayList(form.participantIds)
        savedState[DRAFT_READERS] = ArrayList(form.readerIds)
        savedState[DRAFT_LANDSCAPE] = form.landscape.key
        savedState[DRAFT_KIND] = form.kind.key
        savedState[DRAFT_SHIP] = form.shipName
    }

    /** The draft kept before Android stopped the app, or null when there is none. */
    private fun restoreDraft(): TripForm? {
        val title = savedState.get<String>(DRAFT_TITLE) ?: return null
        return TripForm(
            title = title,
            startDate = savedState.get<String>(DRAFT_START).toDate(),
            endDate = savedState.get<String>(DRAFT_END).toDate(),
            participantIds = savedState.get<ArrayList<String>>(DRAFT_PARTICIPANTS).orEmpty().toSet(),
            readerIds = savedState.get<ArrayList<String>>(DRAFT_READERS).orEmpty().toSet(),
            landscape = TripLandscape.of(savedState.get<String>(DRAFT_LANDSCAPE)),
            kind = TripKind.of(savedState.get<String>(DRAFT_KIND)),
            shipName = savedState.get<String>(DRAFT_SHIP).orEmpty(),
        )
    }

    /** [firstDestination]: the place chosen for a new trip, saved as its first destination. */
    fun save(firstDestination: fr.familia.app.feature.trips.step.DestinationChoice? = null) {
        val state = _uiState.value as? TripEditUiState.Editing ?: return
        val repo = trips ?: return
        val author = me ?: return
        if (state.isSaving) return
        showErrors = true
        val errors = validate(state.form)
        if (errors.isNotEmpty()) {
            _uiState.value = state.copy(errors = errors)
            return
        }
        val form = state.form
        val creatorId = original?.creatorId ?: author.id
        // Participants in the order of the form, the creator first; followers include them all.
        val participants = state.participants.map { it.id }.filter { it in form.participantIds || it == creatorId }
        val readers = (participants + state.readers.map { it.id }.filter { it in form.readerIds } + testReaders).distinct()
        val trip = Trip(
            id = editedId,
            title = form.title.trim(),
            startDate = requireNotNull(form.startDate),
            endDate = requireNotNull(form.endDate),
            participantIds = participants,
            readerIds = readers,
            creatorId = creatorId,
            creatorName = original?.creatorName ?: author.firstName,
            landscape = form.landscape,
            kind = form.kind,
            shipName = form.shipName.trim().takeIf { it.isNotEmpty() && form.kind == TripKind.Cruise },
            guests = tripGuests(form.guestIds, guestChoices, original?.guests.orEmpty()),
        )
        _uiState.value = state.copy(isSaving = true, saveFailed = false)
        viewModelScope.launch {
            if (write { repo.saveTrip(trip, isNew = original == null) }) {
                // The trip is saved: its destination follows; offline, Firestore sends it later.
                if (original == null && firstDestination != null) {
                    write {
                        val step = fr.familia.app.feature.trips.step.firstDestinationStep(repo.newStepId(trip.id), trip, firstDestination)
                        repo.saveStep(trip.id, step, isNew = true, remindAt = null)
                    }
                }
                _uiState.value = TripEditUiState.Done(tripId = trip.id, deleted = false)
            } else {
                markFailed()
            }
        }
    }

    /** Deletes the trip and its steps, after the screen asked for confirmation. */
    fun delete() {
        val state = _uiState.value as? TripEditUiState.Editing ?: return
        val repo = trips ?: return
        val trip = original ?: return
        if (state.isSaving) return
        _uiState.value = state.copy(isSaving = true, saveFailed = false)
        viewModelScope.launch {
            if (write { repo.deleteTrip(trip.id) }) _uiState.value = TripEditUiState.Done(tripId = null, deleted = true) else markFailed()
        }
    }

    private fun markFailed() {
        val state = _uiState.value as? TripEditUiState.Editing ?: return
        _uiState.value = state.copy(isSaving = false, saveFailed = true)
    }

    /** True once the write is accepted, or still pending after the timeout (queued offline). */
    private suspend fun write(block: suspend () -> Unit): Boolean = try {
        withTimeoutOrNull(writeTimeoutMillis) { block() }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    companion object {
        const val DRAFT_TITLE = "trip_draft_title"
        const val DRAFT_START = "trip_draft_start"
        const val DRAFT_END = "trip_draft_end"
        const val DRAFT_PARTICIPANTS = "trip_draft_participants"
        const val DRAFT_READERS = "trip_draft_readers"
        const val DRAFT_LANDSCAPE = "trip_draft_landscape"
        const val DRAFT_KIND = "trip_draft_kind"
        const val DRAFT_SHIP = "trip_draft_ship"
        const val DRAFT_ID = "trip_draft_id"
    }
}

/** A date kept as text in the draft; empty or unreadable gives null. */
internal fun String?.toDate(): LocalDate? = this?.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/**
 * Plusieurs familles (DEV-9): the guests of the trip once saved: those ticked among [choices], and
 * those it already had that this phone was not offered (another family it cannot read), kept.
 */
internal fun tripGuests(ticked: Set<String>, choices: List<GuestChoice>, before: List<fr.familia.app.core.model.TripGuest>): List<fr.familia.app.core.model.TripGuest> {
    // Bug 13/12: a member offered with their account may still have a waiting line (m-{id}) from
    // before: it is theirs, so it goes with the choice made now instead of staying apart for ever.
    val offered = choices.flatMap { listOf(it.uid, fr.familia.app.core.model.pendingGuestId(it.memberId)) }.toSet()
    val chosen = choices.filter { it.memberId in ticked }.map { fr.familia.app.core.model.TripGuest(it.uid, it.name, it.familyId) }
    return (chosen + before.filter { it.uid !in offered }).distinctBy { it.uid }
}

/**
 * The members of [choices] to tick: those whose account follows the trip ([known]), and (bug 13/12)
 * those still waiting there under m-{memberId} although they have the app since.
 */
internal fun tickedGuests(choices: List<GuestChoice>, known: Set<String>): Set<String> =
    choices.filter { it.uid in known || fr.familia.app.core.model.pendingGuestId(it.memberId) in known }.map { it.memberId }.toSet()
