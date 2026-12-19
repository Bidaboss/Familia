package fr.familia.app.feature.events.bring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.BringRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.Member
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class BringUiState(
    val rows: List<BringRow> = emptyList(),
    /** The family by id: the faces and first names of the takers. */
    val members: Map<String, Member> = emptyMap(),
    /** Who said « Non concerné » (19/12). */
    val outIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val isBusy: Boolean = false,
)

/**
 * « Qui apporte quoi » of an event (PRD, récit 4 bis): every member with the app adds a line or takes
 * one, and lets it go (only whoever took it: l'admin, 19/12), or says « Non concerné ».
 * [canManageEvent] (the event's « Modifier ») also deletes a line nobody took.
 * Offline, the writes land in the cache at once and Firestore sends them when the network is back.
 */
class BringViewModel(
    private val bring: BringRepository?,
    members: MemberRepository?,
    private val currentMemberId: String,
    private val eventId: String,
    private val canManageEvent: Boolean,
    private val writeTimeoutMillis: Long = 4_000,
) : ViewModel() {

    private data class Action(val busy: Boolean = false, val failed: Boolean = false)

    private val action = MutableStateFlow(Action())
    private var myName = ""
    private var names: Map<String, String> = emptyMap()

    /** The children without the app I answer for who come (« Pour qui ? »): they may take a line too. */
    private val care = MutableStateFlow<Set<String>>(emptySet())
    private val careIds: Set<String> get() = care.value

    fun setCareIds(ids: Set<String>) {
        care.value = ids
    }

    val uiState: StateFlow<BringUiState> = run {
        val repo = bring
        val memberRepo = members
        if (repo == null || memberRepo == null) {
            flowOf(BringUiState(isLoading = false))
        } else {
            val outs = repo.observeOut(eventId).catch { emit(emptySet()) }
            combine(repo.observe(eventId), memberRepo.observeFamily(), action, care, outs) { items, family, act, cared, out ->
                myName = family.members.firstOrNull { it.id == currentMemberId }?.firstName.orEmpty()
                names = family.members.associate { it.id to it.firstName }
                BringUiState(
                    rows = bringRows(items, currentMemberId, canManageEvent, cared),
                    members = family.members.associateBy { it.id },
                    outIds = out,
                    isLoading = false,
                    failed = act.failed,
                    isBusy = act.busy,
                )
            }.catch { emit(BringUiState(isLoading = false, failed = true)) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BringUiState())

    /**
     * Adds [label], taken by me at once when [take] is set, with the recipe [recipeId] if one is joined.
     * False when the label is empty or too long.
     */
    fun add(label: String, take: Boolean, recipeId: String? = null, many: Boolean = false): Boolean {
        val clean = label.trim()
        val repo = bring ?: return false
        if (clean.isEmpty() || clean.length > BringItem.MAX_LABEL || myName.isEmpty()) return false
        write { repo.add(eventId, clean, currentMemberId, myName, take, recipeId, many) }
        return true
    }

    /** Takes a free line for me, or for [forId], a child I answer for (« Pour qui ? »). */
    fun take(itemId: String, forId: String = currentMemberId) {
        val repo = bring ?: return
        val row = uiState.value.rows.firstOrNull { it.item.id == itemId } ?: return
        val name = names[forId].orEmpty()
        if (row.item.many || row.item.takerId != null || name.isEmpty() || !mayAnswerFor(forId)) return
        write { repo.take(eventId, itemId, forId, name) }
    }

    /** « Moi aussi » on a line « plusieurs possibles », for me or a child I answer for. */
    fun join(itemId: String, forId: String = currentMemberId) {
        val repo = bring ?: return
        val item = uiState.value.rows.firstOrNull { it.item.id == itemId }?.item ?: return
        if (!item.many || forId in item.takerIds || item.takerIds.size >= BringItem.MAX_TAKERS || !mayAnswerFor(forId)) return
        write { repo.join(eventId, itemId, forId) }
    }

    /** « Je ne l’apporte plus » on a line « plusieurs possibles », for me or a child I answer for, nobody else (19/12). */
    fun leave(itemId: String, forId: String = currentMemberId) {
        val repo = bring ?: return
        val row = uiState.value.rows.firstOrNull { it.item.id == itemId } ?: return
        if (!row.item.many || forId !in row.item.takerIds || !mayAnswerFor(forId)) return
        write { repo.leave(eventId, itemId, forId) }
    }

    /** « Non concerné » for me ([out]), or taken back. */
    fun setOut(out: Boolean) {
        val repo = bring ?: return
        if (out == (currentMemberId in uiState.value.outIds)) return
        write { repo.setOut(eventId, currentMemberId, currentMemberId, out) }
    }

    private fun mayAnswerFor(memberId: String): Boolean = memberId == currentMemberId || memberId in careIds

    fun release(itemId: String) {
        val repo = bring ?: return
        val row = uiState.value.rows.firstOrNull { it.item.id == itemId } ?: return
        if (!row.canRelease) return
        write { repo.release(eventId, itemId) }
    }

    fun delete(itemId: String) {
        val repo = bring ?: return
        val row = uiState.value.rows.firstOrNull { it.item.id == itemId } ?: return
        if (!row.canDelete) return
        write { repo.delete(eventId, itemId) }
    }

    fun dismissError() {
        action.update { it.copy(failed = false) }
    }

    private fun write(block: suspend () -> Unit) {
        if (action.value.busy) return
        viewModelScope.launch {
            action.value = Action(busy = true)
            action.value = try {
                withTimeoutOrNull(writeTimeoutMillis) { block() }
                Action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Action(failed = true)
            }
        }
    }
}
