package fr.familia.app.feature.defis.admin

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.R
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiSections
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DefiListUiState {
    data object Loading : DefiListUiState
    data object Unavailable : DefiListUiState
    data class Ready(val sections: DefiSections) : DefiListUiState
}

/**
 * Administration > Défis (récit 35 ter): the admin principal creates, changes, removes and orders
 * the défis of the month. The défi in progress keeps its place; only the waiting ones move.
 */
class DefiListViewModel(
    private val repository: DefiRepository?,
    private val month: () -> YearMonth = { YearMonth.now(ZoneId.of("Europe/Paris")) },
) : ViewModel() {

    /** The order shown while a drag or a move is being written, so the list never jumps back. */
    private val pendingOrder = MutableStateFlow<List<String>?>(null)

    private val _failed = MutableStateFlow(false)

    /** A write was refused or failed: the screen says « Pas enregistré ». */
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    private val _said = Channel<Int>(Channel.BUFFERED)

    /** What was just written, to say once (CAD-12). */
    val said: Flow<Int> = _said.receiveAsFlow()

    val uiState: StateFlow<DefiListUiState> =
        if (repository == null) {
            flowOf<DefiListUiState>(DefiListUiState.Unavailable).stateIn(viewModelScope, SharingStarted.Eagerly, DefiListUiState.Unavailable)
        } else {
            combine(repository.observeList(), pendingOrder) { items, order -> DefiListUiState.Ready(DefiSections.of(ordered(items, order), month())) as DefiListUiState }
                .catch { emit(DefiListUiState.Unavailable) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DefiListUiState.Loading)
        }

    private fun ordered(items: List<DefiItem>, order: List<String>?): List<DefiItem> {
        if (order == null) return items
        val rankOf = order.withIndex().associate { (i, id) -> id to i }
        return items.map { item -> rankOf[item.id]?.let { item.copy(rank = it) } ?: item }
    }

    private fun sections(): DefiSections? = (uiState.value as? DefiListUiState.Ready)?.sections

    fun dismissFailure() {
        _failed.value = false
    }

    /** Writes [block]; once done, says [done] and takes away the message of a failure before. */
    private fun write(@StringRes done: Int? = null, block: suspend (DefiRepository) -> Unit) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                block(repo)
                _failed.value = false
                if (done != null) _said.send(done)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _failed.value = true
            } finally {
                pendingOrder.value = null
            }
        }
    }

    /** Creates a défi at the end of the list, or changes [id]. */
    fun save(id: String?, draft: DefiDraft) {
        if (!draft.canSave) return
        val clean = draft.trimmed().let {
            it.copy(
                title = it.title.take(DefiDraft.MAX_TITLE),
                sentence = it.sentence.take(DefiDraft.MAX_SENTENCE),
                button = it.button.take(DefiDraft.MAX_BUTTON),
                emoji = it.emoji.take(DefiDraft.MAX_EMOJI),
            )
        }
        val last = sections()?.upcoming?.maxOfOrNull { it.first.rank } ?: -1
        write(R.string.defis_admin_saved) { repo -> if (id == null) repo.add(clean, last + 1) else repo.update(id, clean) }
    }

    fun delete(id: String) = write(R.string.defis_admin_deleted) { it.delete(id) }

    /** Moves the waiting défi [id] up (-1) or down (+1), as the buttons Monter and Descendre. */
    fun move(id: String, delta: Int) {
        val ids = sections()?.upcoming?.map { it.first.id } ?: return
        val from = ids.indexOf(id)
        if (from < 0) return
        reorder(from, (from + delta).coerceIn(0, ids.lastIndex))
    }

    /** Puts the waiting défi at [from] at [to] (the drag), and renumbers the waiting ones 0, 1, 2… */
    fun reorder(from: Int, to: Int) {
        val ids = sections()?.upcoming?.map { it.first.id }?.toMutableList() ?: return
        if (from == to || from !in ids.indices || to !in ids.indices) return
        ids.add(to, ids.removeAt(from))
        pendingOrder.value = ids
        write { repo -> repo.setRanks(ids.withIndex().associate { (i, id) -> id to i }) }
    }

    /** « Remettre les défis déjà proposés »: after the waiting ones, the oldest first. */
    fun putBack() {
        val s = sections() ?: return
        val start = (s.upcoming.maxOfOrNull { it.first.rank } ?: -1) + 1
        val ids = s.done.reversed().map { it.id }
        if (ids.isEmpty()) return
        write(R.string.defis_admin_back) { repo -> repo.putBack(ids.withIndex().associate { (i, id) -> id to start + i }) }
    }
}
