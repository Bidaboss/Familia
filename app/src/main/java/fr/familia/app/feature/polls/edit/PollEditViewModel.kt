package fr.familia.app.feature.polls.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.PollRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.concerns
import fr.familia.app.core.model.pollCount
import fr.familia.app.core.model.pollViewers
import fr.familia.app.core.model.tally
import fr.familia.app.feature.polls.canAskPoll
import fr.familia.app.feature.polls.canManagePoll
import fr.familia.app.feature.polls.closesAtFor
import fr.familia.app.feature.polls.pollKinds
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * « Nouveau sondage » (PRD, récits 2 bis et 2 ter): a date poll or a free poll, asked to the whole
 * family by default. Offline, the write lands in the cache at once and Firestore sends it when the
 * network is back.
 */
class PollEditViewModel(
    private val polls: PollRepository?,
    private val members: MemberRepository?,
    private val currentMemberId: String,
    private val today: () -> LocalDate = LocalDate::now,
    private val writeTimeoutMillis: Long = 4_000,
    /** Asked from the page of this event (récit 2 quater): its guests are ticked, and the poll is linked to it. */
    private val eventId: String? = null,
    private val events: EventRepository? = null,
    /** Keeps what is typed when Android stops the app in the background (appareil photo, WhatsApp…). */
    private val savedState: SavedStateHandle? = null,
    /** « Modifier le sondage » (récit 127): the poll to modify; null for a new poll. */
    private val pollId: String? = null,
    private val now: () -> Instant = Instant::now,
    /** The kind tile chosen at first: « Demander un coup de main » from « Publier » (récit 129 bis). */
    private val initialKind: Poll.Kind? = null,
    /** « Fin des réponses » chosen at first: « Dans 3 jours » in the sheet of « Publier » (spec v1 du 05/12). */
    private val defaultClosesInDays: Long? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow<PollEditUiState>(PollEditUiState.Loading)
    val uiState: StateFlow<PollEditUiState> = _uiState.asStateFlow()

    private var family: Family? = null
    private var me: Member? = null
    private var initialForm = PollForm()
    private var showErrors = false

    /** The options of the poll being modified, as stored. */
    private var kept: Set<String> = emptySet()

    /** The draft of a new poll is kept across a stop of the app; a modification is read again. */
    private val draftState: SavedStateHandle? get() = savedState.takeIf { pollId == null }

    /** The children without the app, left out of a « coup de main » (PLA-15). */
    private var noApp: Set<String> = emptySet()

    /** Those asked at first, whatever the kind of poll. */
    private var everyoneAsked: Set<String>? = null

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        // Stopped by Android while the poll was leaving: it is in Firestore's queue, never asked twice.
        if (draftState?.get<Boolean>(KEY_SENT) == true) {
            _uiState.value = PollEditUiState.Done
            return
        }
        val memberRepo = members ?: return unavailable()
        val loaded = try {
            memberRepo.observeFamily().first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return unavailable()
        val current = loaded.members.firstOrNull { it.id == currentMemberId } ?: return unavailable()
        if (pollId != null) return loadModify(pollId, loaded, current)
        if (!canAskPoll(current)) return unavailable()
        family = loaded
        me = current
        val everyone = loaded.members.map { it.id }.toSet()
        val event = loadEvent()
        noApp = loaded.members.filter { it.profile == MemberProfile.ChildWithoutApp }.map { it.id }.toSet()
        initialForm = PollForm(
            // A child with the app asks only a coup de main (PRODUIT, 30/11).
            kind = pollKinds(current).singleOrNull() ?: initialKind?.takeIf { event == null } ?: PollForm().kind,
            askedIds = eventGuests(loaded, event) ?: everyone,
            closesOn = defaultClosesInDays?.let { today().plusDays(it) },
        ).let { it.askedFor(it.kind) }
        // My household first, then the others; in each, the adults then the children.
        val households = loaded.households.sortedWith(compareBy({ it.id != current.householdId }, { it.name.lowercase() }))
        val groups = households.mapNotNull { household ->
            loaded.members
                .filter { it.householdId == household.id }
                .sortedWith(compareBy({ it.profile != MemberProfile.Adult }, { it.firstName.lowercase() }))
                .takeIf { it.isNotEmpty() }
                ?.let { AskGroup(household.name, it) }
        }
        val form = draftState?.let { restoreDraft(it) }?.let { draft -> draft.copy(askedIds = draft.askedIds.filter { it in everyone }.toSet()) } ?: initialForm
        _uiState.value = PollEditUiState.Editing(
            form = form,
            hasChanges = form != initialForm,
            groups = groups,
            shortcuts = listOf(AskShortcut(null, everyone)) + groups.map { g -> AskShortcut(g.name, g.members.map { it.id }.toSet()) },
            forEvent = event?.let { PollEvent(it.title, it.date) },
            kinds = pollKinds(current),
        )
    }

    /**
     * « Modifier le sondage » (récit 127): its author or the admin principal, while it is open and
     * its date not chosen. The form starts from the poll, with what was already answered.
     */
    private suspend fun loadModify(id: String, loaded: Family, current: Member) {
        val repo = polls ?: return unavailable()
        val read = try {
            withTimeoutOrNull(writeTimeoutMillis) { repo.observePoll(id).first() to repo.observeVotes(id).first() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        val (poll, allVotes) = read ?: return unavailable()
        if (poll == null || !canManagePoll(poll, current, loaded) || !poll.isOpen(now()) || poll.chosen != null) return unavailable()
        family = loaded
        me = current
        kept = poll.options.toSet()
        val byId = loaded.members.associateBy { it.id }
        val votes = allVotes.filter { it.memberId in poll.askedIds && it.memberId in byId }
        val tallies = tally(poll, votes)
        // « Pas concerné » (17/12) counts neither in those who answered nor in those asked.
        val count = pollCount(poll, votes) { it in byId }
        initialForm = formOf(poll)
        _uiState.value = PollEditUiState.Editing(
            form = initialForm,
            groups = emptyList(),
            shortcuts = emptyList(),
            modify = PollModify(
                answered = count.answered,
                asked = count.asked,
                counts = poll.options.mapIndexed { i, option -> option to OptionCount(tallies[i].yes.size, tallies[i].maybe.size) }.toMap(),
            ),
        )
    }

    /** « Supprimer le sondage », from « Modifier » once confirmed: its answers go with it. */
    fun delete() {
        val state = _uiState.value as? PollEditUiState.Editing ?: return
        val repo = polls ?: return
        val id = pollId ?: return
        if (state.isSaving) return
        _uiState.value = state.copy(isSaving = true, saveFailed = false)
        viewModelScope.launch {
            val done = try {
                withTimeoutOrNull(writeTimeoutMillis) { repo.delete(id) }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (done) {
                _uiState.value = PollEditUiState.Deleted
            } else {
                val failed = _uiState.value as? PollEditUiState.Editing ?: return@launch
                _uiState.value = failed.copy(isSaving = false, saveFailed = true)
            }
        }
    }

    /** The event the poll is asked from, or null outside an event or when it cannot be read. */
    private suspend fun loadEvent(): Event? {
        val id = eventId ?: return null
        return try {
            events?.getEvent(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** Those the event concerns, or null outside an event; an event gone meanwhile ticks nobody. */
    private fun eventGuests(family: Family, event: Event?): Set<String>? {
        if (eventId == null) return null
        event ?: return emptySet()
        return family.members.filter { concerns(event.target, it, family) }.map { it.id }.toSet()
    }

    /** From an event: [motive] chosen, with its [question] written in (still to change). */
    fun chooseMotive(motive: PollMotive, question: String) = update { it.withMotive(motive, question) }

    private fun unavailable() {
        _uiState.value = PollEditUiState.Unavailable
    }

    fun update(change: (PollForm) -> PollForm) {
        val state = _uiState.value as? PollEditUiState.Editing ?: return
        val form = change(state.form).let { changed ->
            if (state.modify == null && changed.kind != state.form.kind) changed.askedFor(changed.kind) else changed
        }.let { changed ->
            // Once someone answered, the question stays as it was asked (récit 127); the kind never changes.
            if (state.modify == null) changed else changed.copy(kind = initialForm.kind, question = if (state.modify.locked) initialForm.question else changed.question)
        }
        draftState?.let { saveDraft(it, form) }
        _uiState.value = state.copy(
            form = form,
            errors = if (showErrors) validate(form, today(), kept) else emptySet(),
            hasChanges = form != initialForm,
            saveFailed = false,
        )
    }

    /**
     * Who a new poll asks when nobody touched the list: a « coup de main » leaves out the children
     * without the app, often those to look after (PLA-15). They can still be ticked by hand.
     */
    private fun PollForm.askedFor(kind: Poll.Kind): PollForm {
        val all = everyoneAsked ?: askedIds.also { everyoneAsked = it }
        val helpers = (all - noApp).ifEmpty { all }
        return if (askedIds == all || askedIds == helpers) copy(askedIds = if (kind == Poll.Kind.Help) helpers else all) else this
    }

    /** The members asked, as the picker by household gives them. */
    fun setAsked(ids: Set<String>) = update { form -> form.copy(askedIds = ids) }

    fun toggle(memberId: String) = update { form ->
        form.copy(askedIds = if (memberId in form.askedIds) form.askedIds - memberId else form.askedIds + memberId)
    }

    /** A shortcut ticks only its group; tapped again when it is the only one ticked, it unticks it. */
    fun applyShortcut(shortcut: AskShortcut) = update { form ->
        form.copy(askedIds = if (form.askedIds == shortcut.memberIds) emptySet() else shortcut.memberIds)
    }

    fun addOption() = update { form ->
        if (!form.canAddOption) {
            form
        } else {
            when (form.kind) {
                Poll.Kind.Date -> form.copy(dates = form.dates + DateChoice())
                Poll.Kind.Choice -> form.copy(choices = form.choices + "")
                Poll.Kind.Help -> form
            }
        }
    }

    fun removeOption(index: Int) = update { form ->
        if (!form.canRemoveOption) {
            form
        } else {
            when (form.kind) {
                Poll.Kind.Date -> form.copy(dates = form.dates.filterIndexed { i, _ -> i != index })
                Poll.Kind.Choice -> form.copy(choices = form.choices.filterIndexed { i, _ -> i != index })
                Poll.Kind.Help -> form
            }
        }
    }

    fun save() {
        val state = _uiState.value as? PollEditUiState.Editing ?: return
        val repo = polls ?: return
        val author = me ?: return
        val members = family?.members ?: return
        if (state.isSaving) return
        showErrors = true
        val form = state.form
        val errors = validate(form, today(), kept)
        if (errors.isNotEmpty()) {
            _uiState.value = state.copy(errors = errors)
            return
        }
        val id = pollId
        if (id != null) return modify(id, state, repo)
        // Only members still in the family are asked, in the family's order.
        val asked = members.map { it.id }.filter { it in form.askedIds }
        _uiState.value = state.copy(isSaving = true, saveFailed = false)
        draftState?.set(KEY_SENT, true)
        viewModelScope.launch {
            val sent = try {
                withTimeoutOrNull(writeTimeoutMillis) {
                    repo.create(
                        kind = form.kind,
                        question = form.question.trim(),
                        options = form.options(),
                        multiple = form.kind == Poll.Kind.Choice && form.multiple,
                        askedIds = asked,
                        viewerIds = pollViewers(author.id, asked, members),
                        closesAt = closesAtOf(form),
                        authorId = author.id,
                        authorName = author.firstName,
                        eventId = eventId,
                        help = form.help.ask().takeIf { form.kind == Poll.Kind.Help },
                    )
                }
                // Still pending after the timeout: queued offline, sent when the network is back.
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (sent) {
                _uiState.value = PollEditUiState.Done
            } else {
                draftState?.set(KEY_SENT, false)
                val failed = _uiState.value as? PollEditUiState.Editing ?: return@launch
                _uiState.value = failed.copy(isSaving = false, saveFailed = true)
            }
        }
    }

    /** Saves the modification: the question (unless locked), the options and the end date. */
    private fun modify(id: String, state: PollEditUiState.Editing, repo: PollRepository) {
        val form = state.form
        _uiState.value = state.copy(isSaving = true, saveFailed = false)
        viewModelScope.launch {
            val sent = try {
                withTimeoutOrNull(writeTimeoutMillis) {
                    repo.modify(id, form.question.trim(), form.options(), form.closesOn?.let(::closesAtFor))
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (sent) {
                _uiState.value = PollEditUiState.Done
            } else {
                val failed = _uiState.value as? PollEditUiState.Editing ?: return@launch
                _uiState.value = failed.copy(isSaving = false, saveFailed = true)
            }
        }
    }
}

/**
 * When answers stop: the end date chosen; for a « coup de main » on a day (récit 129 bis), the end
 * of that day, so an old request does not stay open.
 */
internal fun closesAtOf(form: PollForm): java.time.Instant? {
    val helpDay = form.help.day.takeIf { form.kind == Poll.Kind.Help && !form.help.anyDay }
    return (helpDay ?: form.closesOn)?.let(::closesAtFor)
}

private const val KEY_SENT = "pollDraft.sent"
private const val KEY_DRAFT = "pollDraft."

/** The form as plain values, so the SavedStateHandle can keep it. */
internal fun saveDraft(handle: SavedStateHandle, form: PollForm) {
    handle[KEY_DRAFT + "kind"] = form.kind.key
    handle[KEY_DRAFT + "question"] = form.question
    handle[KEY_DRAFT + "dates"] = ArrayList(form.dates.map { "${it.day ?: ""}|${it.time ?: ""}" })
    handle[KEY_DRAFT + "choices"] = ArrayList(form.choices)
    handle[KEY_DRAFT + "multiple"] = form.multiple
    handle[KEY_DRAFT + "asked"] = ArrayList(form.askedIds)
    handle[KEY_DRAFT + "closesOn"] = form.closesOn?.toString()
    handle[KEY_DRAFT + "motive"] = form.motive?.name
    val help = form.help
    handle[KEY_DRAFT + "help"] = arrayListOf(
        help.details, help.day?.toString().orEmpty(), help.anyDay.toString(), help.start?.toString().orEmpty(),
        help.end?.toString().orEmpty(), help.wanted.toString(),
    )
}

/** The form kept before Android stopped the app, or null when nothing was typed yet. */
internal fun restoreDraft(handle: SavedStateHandle): PollForm? {
    val question = handle.get<String>(KEY_DRAFT + "question") ?: return null
    val day = { text: String -> text.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    val time = { text: String -> text.takeIf { it.isNotEmpty() }?.let { runCatching { LocalTime.parse(it) }.getOrNull() } }
    val defaults = PollForm()
    return PollForm(
        kind = Poll.Kind.entries.firstOrNull { it.key == handle.get<String>(KEY_DRAFT + "kind") } ?: defaults.kind,
        question = question,
        dates = handle.get<ArrayList<String>>(KEY_DRAFT + "dates")
            ?.map { DateChoice(day(it.substringBefore('|')), time(it.substringAfter('|', ""))) }
            ?.takeIf { it.isNotEmpty() } ?: defaults.dates,
        choices = handle.get<ArrayList<String>>(KEY_DRAFT + "choices")?.takeIf { it.isNotEmpty() } ?: defaults.choices,
        multiple = handle.get<Boolean>(KEY_DRAFT + "multiple") ?: false,
        askedIds = handle.get<ArrayList<String>>(KEY_DRAFT + "asked").orEmpty().toSet(),
        closesOn = handle.get<String>(KEY_DRAFT + "closesOn")?.let(day),
        motive = PollMotive.entries.firstOrNull { it.name == handle.get<String>(KEY_DRAFT + "motive") },
        help = handle.get<ArrayList<String>>(KEY_DRAFT + "help")?.takeIf { it.size == 6 }?.let { h ->
            HelpForm(
                details = h[0],
                day = day(h[1]),
                anyDay = h[2] == "true",
                start = time(h[3]),
                end = time(h[4]),
                wanted = h[5].toIntOrNull() ?: 1,
            )
        } ?: defaults.help,
    )
}
