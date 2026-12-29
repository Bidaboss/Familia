package fr.familia.app.feature.tales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleResult
import fr.familia.app.core.model.TaleBallotEnd
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.taleBallot
import fr.familia.app.core.model.cleanTaleText
import fr.familia.app.core.model.taleVoicesLeft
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
import kotlinx.coroutines.flow.onEach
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
        /** The vote (I): the ends in my own order, the one touched, and the key of the end of the voice that votes. */
        val ballot: List<TaleBallotEnd> = emptyList(),
        val picked: String? = null,
        /** « Choisis une fin avant de voter », once the inactive button was touched. */
        val pickTouched: Boolean = false,
        /** The time passed while the volet was open (the vote opened, the story showed). */
        val closed: Boolean = false,
        /** A voice was just given and another one of mine is left: said on top, the volet now on that one. */
        val saved: Boolean = false,
    ) : TaleSheetUiState {
        /** The time of the story: write the next sentence, an end, or vote. */
        val status: TaleStatus get() = open?.status ?: TaleStatus.Open

        /** The end of the voice that votes now (mine or the child's): never chosen. */
        val ownKey: String? get() = mine?.voice(forId)?.endKey

        /** Sentences of others to wait for before I write again (F); never for a child I write for. */
        val wait: Int get() = if (open == null || forId != null || status != TaleStatus.Open) 0 else taleWait(open.count, mine)

        val canSend: Boolean get() = !sending && when (status) {
            TaleStatus.Voting -> picked != null && picked != ownKey && ballot.any { it.key == picked }
            TaleStatus.Revealed -> false
            else -> cleanTaleText(text).isNotEmpty() && text.length <= Tale.MAX_TEXT && wait == 0
        }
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
        /** The text was changed by hand: an end already written no longer fills the field. */
        val edited: Boolean = false,
        /** The end touched in the vote; null: the vote already given (or none). */
        val picked: String? = null,
        val pickTouched: Boolean = false,
        val closed: Boolean = false,
        /** [forId] was chosen (touched, or fixed by what I began): else the volet opens on a voice still to give. */
        val voiceChosen: Boolean = false,
        val saved: Boolean = false,
    )

    /** The voices given since the volet opened: my phone may hear of them after the server's answer. */
    private val given = mutableSetOf<String?>()

    private val openTale = tales?.observeLatest(1)
        ?.map { list -> list.firstOrNull { !it.revealed } }
        ?.onEach { open -> watchTime(open) }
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
        val moved = f.movedShown || (open != null && open.writing && f.seenCount != null && f.seenCount != open.count && f.text.isNotBlank())
        val forId = (if (f.voiceChosen) f.forId else firstVoice(open, mine, kids))?.takeIf { id -> kids.any { it.id == id } }
        val voice = mine?.voice(forId)
        // An end already written fills the field until the text is changed (« Modifier ma fin », F).
        val text = if (open?.status == TaleStatus.Ending && !f.edited) voice?.end.orEmpty() else f.text
        TaleSheetUiState.Ready(
            open = open,
            mine = mine,
            text = text,
            starters = f.starters,
            chosen = f.chosen,
            children = kids,
            forId = forId,
            sending = f.sending,
            moved = moved,
            childWait = f.childWait,
            emptyTouched = f.emptyTouched,
            failed = f.failed,
            ballot = if (open?.status == TaleStatus.Voting) taleBallot(open, meId) else emptyList(),
            picked = f.picked ?: voice?.vote,
            pickTouched = f.pickTouched,
            closed = f.closed,
            saved = f.saved,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaleSheetUiState.Loading)

    /** Me while my own end or vote is missing, or when nothing is; else the first child whose voice is left. */
    private fun firstVoice(open: Tale?, mine: TaleMine?, kids: List<Member>): String? {
        val left = if (open == null) emptyList() else taleVoicesLeft(open, mine, kids.map { it.id })
        return if (null in left) null else left.firstOrNull()
    }

    fun setText(text: String) {
        if (text.length > Tale.MAX_TEXT) return
        val state = uiState.value as? TaleSheetUiState.Ready
        val shown = state?.open?.count
        form.value = form.value.let { it.copy(forId = state?.forId, voiceChosen = state != null, text = text, seenCount = it.seenCount ?: shown, emptyTouched = false, failed = false, edited = true) }
    }

    /** An end touched in the vote (I); my own end, or the child's, is never chosen. */
    fun pick(key: String) {
        val state = uiState.value as? TaleSheetUiState.Ready ?: return
        if (key == state.ownKey) return
        form.value = form.value.copy(forId = state.forId, voiceChosen = true, picked = key, pickTouched = false, failed = false)
    }

    /** The status seen when the volet opened: another one means the time passed under my fingers. */
    private var seenStatus: TaleStatus? = null

    private fun watchTime(open: Tale?) {
        val status = open?.status ?: TaleStatus.Revealed
        val first = seenStatus
        if (first == null) {
            seenStatus = status
        } else if (first != TaleStatus.Open && status != first) {
            form.value = form.value.copy(closed = true)
        }
    }

    /** A beginning touched (C): copied into the field, where it can be changed. */
    fun choose(starter: String) {
        form.value = form.value.copy(text = starter.take(Tale.MAX_TEXT), chosen = starter, emptyTouched = false)
    }

    /** « J'écris pour »: a child without the app, or null for myself. */
    fun writeFor(id: String?) {
        form.value = form.value.copy(forId = id, voiceChosen = true, saved = false, childWait = 0, edited = false, picked = null, pickTouched = false, failed = false)
    }

    fun send() {
        val state = uiState.value as? TaleSheetUiState.Ready ?: return
        val repository = tales ?: return
        if (state.sending) return
        if (!state.canSend) {
            if (state.status == TaleStatus.Voting) {
                form.value = form.value.copy(pickTouched = true)
            } else if (cleanTaleText(state.text).isEmpty()) {
                form.value = form.value.copy(emptyTouched = true)
            }
            return
        }
        val text = cleanTaleText(state.text)
        val open = state.open
        val picked = state.picked
        form.value = form.value.copy(forId = state.forId, voiceChosen = true, saved = false, sending = true, failed = false, movedShown = false, childWait = 0)
        viewModelScope.launch {
            val result = try {
                when {
                    open == null -> repository.start(text)
                    open.status == TaleStatus.Ending -> repository.writeEnd(open.id, text, state.forId)
                    open.status == TaleStatus.Voting && picked != null -> repository.vote(open.id, picked, state.forId)
                    else -> repository.write(open.id, text, open.count, state.forId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            form.value = when (result) {
                is TaleResult.Done -> afterVoice(state)
                // E: the new last sentence shows, my text stays for me to adapt.
                is TaleResult.Moved -> form.value.copy(sending = false, movedShown = true, seenCount = result.count)
                is TaleResult.Wait -> form.value.copy(sending = false, childWait = result.missing)
                // A story began meanwhile: the volet turns into « Écrire la suite », the text kept.
                is TaleResult.Refused -> when {
                    result.reason == "open" -> form.value.copy(sending = false, movedShown = true)
                    // The time passed (the vote opened, the story showed): said in the volet, nothing sent.
                    result.reason == "closed" && open != null && !open.writing -> form.value.copy(sending = false, closed = true)
                    else -> form.value.copy(sending = false, failed = true)
                }
                null -> form.value.copy(sending = false, failed = true)
            }
        }
    }

    /**
     * My end or my vote arrived: a parent whose child's is still missing goes on with it at once, else
     * the volet closes. Closing in between looked like a vote that was lost (retour du 29/12): the
     * story still waited, with the same words and the same button.
     */
    private fun afterVoice(sent: TaleSheetUiState.Ready): Form {
        val open = sent.open ?: return form.value.copy(sending = false, done = true)
        given += sent.forId
        val mine = (uiState.value as? TaleSheetUiState.Ready)?.mine ?: sent.mine
        val left = taleVoicesLeft(open, mine, sent.children.map { it.id }).filter { it !in given }
        if (left.isEmpty()) return form.value.copy(sending = false, done = true)
        return form.value.copy(sending = false, saved = true, forId = left.first(), text = "", edited = false, picked = null, pickTouched = false, emptyTouched = false)
    }

    /** Something would be lost on closing. */
    val hasChanges: Boolean get() = form.value.text.isNotBlank() && (form.value.edited || (uiState.value as? TaleSheetUiState.Ready)?.status == TaleStatus.Open)

    companion object {
        const val STARTERS = 3
    }
}
