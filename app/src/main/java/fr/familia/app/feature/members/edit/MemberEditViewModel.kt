package fr.familia.app.feature.members.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.theme.MemberColors
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.canAddMembers
import fr.familia.app.core.ui.WriteSent
import fr.familia.app.core.ui.sendWrite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * « Ajouter un membre », for the admin principal only (PRD, "Utilisateurs"). Changing or removing a
 * member is « Modifier » on their page (MemberProfileV2ViewModel). Offline, the write lands in the
 * cache at once and Firestore sends it when the network is back.
 */
class MemberEditViewModel(
    private val members: MemberRepository?,
    private val currentMember: Member,
    private val today: () -> LocalDate = LocalDate::now,
    private val writeTimeoutMillis: Long = 4_000,
    /** Keeps the draft if Android closes the app in the background (audit DESIGN du 15/11). */
    private val savedState: SavedStateHandle? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow<MemberEditUiState>(MemberEditUiState.Loading)
    val uiState: StateFlow<MemberEditUiState> = _uiState.asStateFlow()

    private var family = Family(emptyList(), emptyList())
    private var newId = ""
    private var showErrors = false
    private var initialForm = MemberForm()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        // Stopped by Android while the write was leaving: it is in Firestore's queue, never sent twice.
        sentBefore()?.let { done ->
            _uiState.value = done
            return
        }
        val repo = members ?: return
        family = try {
            repo.observeFamily().first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = MemberEditUiState.NotFound
            return
        }
        // Read live: someone who is no longer the admin principal cannot open the form any more.
        val me = family.members.firstOrNull { it.id == currentMember.id }
        if (me == null || !family.canAddMembers(me)) {
            _uiState.value = MemberEditUiState.NotFound
            return
        }
        newId = savedState?.get<String>(KEY_ID) ?: repo.newMemberId()
        savedState?.set(KEY_ID, newId)
        initialForm = MemberForm(householdId = family.households.singleOrNull()?.id, colorIndex = freeColor(family))
        val draft = savedState?.let { restoreDraft(it) }?.let { d ->
            d.copy(householdId = d.householdId?.takeIf { id -> family.households.any { it.id == id } } ?: initialForm.householdId)
        }
        val form = draft ?: initialForm
        _uiState.value = MemberEditUiState.Editing(
            form = form,
            hasChanges = form != initialForm,
            households = family.households.sortedBy { it.name.lowercase() },
            adults = family.members
                .filter { it.profile == MemberProfile.Adult }
                .sortedBy { it.firstName.lowercase() },
            errors = emptySet(),
        )
    }

    fun update(change: (MemberForm) -> MemberForm) {
        val state = _uiState.value as? MemberEditUiState.Editing ?: return
        val form = change(state.form)
        savedState?.let { saveDraft(it, form) }
        _uiState.value = state.copy(
            form = form,
            errors = errorsFor(form),
            hasChanges = form != initialForm,
            saveFailed = false,
        )
    }

    /** Creates a household from the form and selects it. */
    fun addHousehold(name: String) {
        val state = _uiState.value as? MemberEditUiState.Editing ?: return
        val repo = members ?: return
        val trimmed = name.trim().take(MAX_FIRST_NAME)
        if (trimmed.isEmpty()) return
        val household = Household(repo.newHouseholdId(), trimmed)
        family = family.copy(households = family.households + household)
        val form = state.form.copy(householdId = household.id)
        _uiState.value = state.copy(
            form = form,
            households = family.households.sortedBy { it.name.lowercase() },
            errors = errorsFor(form),
            hasChanges = true,
        )
        viewModelScope.launch {
            if (write { repo.saveHousehold(household) } == null) markFailed()
        }
    }

    fun save() {
        val state = _uiState.value as? MemberEditUiState.Editing ?: return
        if (state.isSaving) return
        val repo = members ?: return
        showErrors = true
        val errors = errorsFor(state.form)
        if (errors.isNotEmpty()) {
            _uiState.value = state.copy(errors = errors)
            return
        }
        // Only current adults are kept: the rules refuse any other responsible adult (lot 7 audit).
        val adults = family.members.filter { it.profile == MemberProfile.Adult }.map { it.id }.toSet()
        // Chefs are named in the Administration menu only: the form never sets the flag.
        val form = state.form.copy(isAdmin = false, parentIds = state.form.parentIds.filter { it in adults }.toSet())
        val member = form.toMember(newId, uid = null)
        _uiState.value = state.copy(isSaving = true, saveFailed = false)
        viewModelScope.launch {
            savedState?.let { markSent(it, member) }
            write { repo.saveMember(member, previousEmail = null) } ?: return@launch markFailed()
            _uiState.value = MemberEditUiState.Added(member.firstName, member.email, hasApp = member.profile != MemberProfile.ChildWithoutApp)
        }
    }

    private fun errorsFor(form: MemberForm): Set<FormError> =
        if (showErrors) validate(form, family, newId, today()) else emptySet()

    /** What the screen showed once the write left, when Android stopped the app right then. */
    private fun sentBefore(): MemberEditUiState? {
        val handle = savedState ?: return null
        if (handle.get<String>(KEY_SENT) == null) return null
        return MemberEditUiState.Added(
            handle.get<String>(KEY_SENT + ".firstName").orEmpty(),
            handle.get<String>(KEY_SENT + ".email"),
            hasApp = handle.get<Boolean>(KEY_SENT + ".hasApp") ?: true,
        )
    }

    private fun markFailed() {
        savedState?.remove<String>(KEY_SENT)
        val state = _uiState.value as? MemberEditUiState.Editing ?: return
        _uiState.value = state.copy(isSaving = false, saveFailed = true)
    }

    /** How the write ended, null when the server refused it (see [sendWrite]). */
    private suspend fun write(block: suspend () -> Unit): WriteSent? = sendWrite(writeTimeoutMillis, block)
}

private const val KEY_ID = "memberDraft.id"
private const val KEY_SENT = "memberDraft.sent"
private const val SENT_ADDED = "added"

/** The write leaves: noted, so a restart after Android stopped the app does not offer it again. */
private fun markSent(handle: SavedStateHandle, member: Member) {
    handle[KEY_SENT + ".firstName"] = member.firstName
    handle[KEY_SENT + ".email"] = member.email
    handle[KEY_SENT + ".hasApp"] = member.profile != MemberProfile.ChildWithoutApp
    handle[KEY_SENT] = SENT_ADDED
}

private const val KEY_DRAFT = "memberDraft."

/** The form as plain values, the only kind a SavedStateHandle keeps across the end of the process. */
private fun saveDraft(handle: SavedStateHandle, form: MemberForm) {
    handle[KEY_DRAFT + "firstName"] = form.firstName
    handle[KEY_DRAFT + "profile"] = form.profile.firestoreValue
    handle[KEY_DRAFT + "email"] = form.email
    handle[KEY_DRAFT + "householdId"] = form.householdId
    handle[KEY_DRAFT + "birthDate"] = form.birthDate?.toString()
    handle[KEY_DRAFT + "parentIds"] = ArrayList(form.parentIds)
    handle[KEY_DRAFT + "colorIndex"] = form.colorIndex
    handle[KEY_DRAFT + "isAdmin"] = form.isAdmin
}

private fun restoreDraft(handle: SavedStateHandle): MemberForm? {
    val firstName = handle.get<String>(KEY_DRAFT + "firstName") ?: return null
    return MemberForm(
        firstName = firstName,
        profile = MemberProfile.fromFirestore(handle.get<String>(KEY_DRAFT + "profile")),
        email = handle.get<String>(KEY_DRAFT + "email").orEmpty(),
        householdId = handle.get<String>(KEY_DRAFT + "householdId"),
        birthDate = handle.get<String>(KEY_DRAFT + "birthDate")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        parentIds = handle.get<ArrayList<String>>(KEY_DRAFT + "parentIds").orEmpty().toSet(),
        colorIndex = handle.get<Int>(KEY_DRAFT + "colorIndex"),
        isAdmin = handle.get<Boolean>(KEY_DRAFT + "isAdmin") ?: false,
    )
}

/** The first of the member colors nobody has yet (DESIGN-5), or null when all 13 are taken. */
internal fun freeColor(family: Family): Int? {
    val taken = family.members.mapNotNull { it.colorIndex }.toSet()
    return MemberColors.indices.firstOrNull { it !in taken }
}
