package fr.familia.app.feature.tales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleResult
import fr.familia.app.core.model.cleanTaleText
import fr.familia.app.core.model.taleWait
import fr.familia.app.core.model.writesTaleFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the volet of the story shows (maquette B to F). */
sealed interface TaleSheetUiState {
    data object Loading : TaleSheetUiState

    data object Done : TaleSheetUiState

    data class Ready(
        /** The story being written; null: « Lancer une histoire » (B, C). */
        val open: Tale?,
        val mine: TaleMine?,
        val text: String,
        /** The three beginnings offered (B), and the one touched (C). */
        val starters: List<String>,
        val chosen: String?,
        /** The children without the app I write for (« J'écris pour »); empty: the line is hidden. */
        val children: List<Member>,
        /** Null: I write for myself. */
        val forId: String?,
        val sending: Boolean,
        /** Someone wrote just before me: the orange box E, my text kept. */
        val moved: Boolean,
        /** The child I write for waits: how many sentences of others are missing. */
        val childWait: Int,
        /** « Écris au moins un mot », once the inactive button was touched. */
        val emptyTouched: Boolean,
        val failed: Boolean,
    ) : TaleSheetUiState {
        /** Sentences of others to wait for before I write again (F); never for a child I write for. */
        val wait: Int get() = if (open == null || forId != null) 0 else taleWait(open.count, mine)

        val canSend: Boolean get() = cleanTaleText(text).isNotEmpty() && text.length <= Tale.MAX_TEXT && wait == 0 && !sending
    }
}

/**
 * The volet of « L'histoire sans fin » inside « Publier » (maquette B to F): begin a story, or write
 * the next sentence of the one being written. Every send goes through the function « tale »; the
 * server keeps the rules (2 sentences of others, the first one to arrive passes).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TaleSheetViewModel(
    private val tales: TaleRepository?,
    members: MemberRepository?,
    private val meId: String,
    starters: List<String>,
    private val pick: (List<String>) -> List<String> = { it.shuffled().take(STARTERS) },
) : ViewModel() {

    private val form = MutableStateFlow(Form(starters = pick(starters)))

    private data class Form(
        val text: String = "",
        val starters: List<String> = emptyList(),
        val chosen: String? = null,
        val forId: String? = null,
        val sending: Boolean = false,
        /** The count shown when I began to write: another one means someone wrote just before. */
        val seenCount: Int? = null,
        val movedShown: Boolean = false,
        val childWait: Int = 0,
        val emptyTouched: Boolean = false,
        val failed: Boolean = false,
        val done: Boolean = false,
    )

    private val openTale = tales?.observeLatest(1)
        ?.map { list -> list.firstOrNull { !it.revealed } }
        ?.catch { e -> if (e is CancellationException) throw e else emit(null) }
        ?: flowOf(null)

    private val mine = openTale.flatMapLatest { tale ->
        if (tale == null || tales == null) flowOf(null) else tales.observeMine(tale.id, meId).catch { e -> if (e is CancellationException) throw e else emit(null) }
    }

    private val children = members?.observeFamily()
        ?.map { family ->
            val me = family.members.firstOrNull { it.id == meId }
            if (me == null) emptyList() else family.members.filter { writesTaleFor(me, it) }
        }
        ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        ?: flowOf(emptyList())

    val uiState: StateFlow<TaleSheetUiState> = combine(openTale, mine, children, form) { open, mine, kids, f ->
        if (f.done) return@combine TaleSheetUiState.Done
        val moved = f.movedShown || (open != null && f.seenCount != null && f.seenCount != open.count && f.text.isNotBlank())
        TaleSheetUiState.Ready(
            open = open,
            mine = mine,
            text = f.text,
            starters = f.starters,
            chosen = f.chosen,
            children = kids,
            forId = f.forId?.takeIf { id -> kids.any { it.id == id } },
            sending = f.sending,
            moved = moved,
            childWait = f.childWait,
            emptyTouched = f.emptyTouched,
            failed = f.failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaleSheetUiState.Loading)

    fun setText(text: String) {
        if (text.length > Tale.MAX_TEXT) return
        val shown = (uiState.value as? TaleSheetUiState.Ready)?.open?.count
        form.value = form.value.let { it.copy(text = text, seenCount = it.seenCount ?: shown, emptyTouched = false, failed = false) }
    }

    /** A beginning touched (C): copied into the field, where it can be changed. */
    fun choose(starter: String) {
        form.value = form.value.copy(text = starter.take(Tale.MAX_TEXT), chosen = starter, emptyTouched = false)
    }

    /** « J'écris pour »: a child without the app, or null for myself. */
    fun writeFor(id: String?) {
        form.value = form.value.copy(forId = id, childWait = 0)
    }

    fun send() {
        val state = uiState.value as? TaleSheetUiState.Ready ?: return
        val repository = tales ?: return
        if (state.sending) return
        if (!state.canSend) {
            if (cleanTaleText(state.text).isEmpty()) form.value = form.value.copy(emptyTouched = true)
            return
        }
        val text = cleanTaleText(state.text)
        val open = state.open
        form.value = form.value.copy(sending = true, failed = false, movedShown = false, childWait = 0)
        viewModelScope.launch {
            val result = try {
                if (open == null) repository.start(text) else repository.write(open.id, text, open.count, state.forId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            form.value = when (result) {
                is TaleResult.Done -> form.value.copy(sending = false, done = true)
                // E: the new last sentence shows, my text stays for me to adapt.
                is TaleResult.Moved -> form.value.copy(sending = false, movedShown = true, seenCount = result.count)
                is TaleResult.Wait -> form.value.copy(sending = false, childWait = result.missing)
                // A story began meanwhile: the volet turns into « Écrire la suite », the text kept.
                is TaleResult.Refused -> if (result.reason == "open") form.value.copy(sending = false, movedShown = true) else form.value.copy(sending = false, failed = true)
                null -> form.value.copy(sending = false, failed = true)
            }
        }
    }

    /** Something would be lost on closing. */
    val hasChanges: Boolean get() = form.value.text.isNotBlank()

    companion object {
        const val STARTERS = 3
    }
}
