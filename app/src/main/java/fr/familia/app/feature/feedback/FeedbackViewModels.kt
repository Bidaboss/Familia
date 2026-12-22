package fr.familia.app.feature.feedback

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import fr.familia.app.core.data.FeedbackRepository
import fr.familia.app.core.data.Reloads
import fr.familia.app.core.model.Feedback
import fr.familia.app.core.model.FeedbackContext
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PhotoRefusedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class FeedbackFormState(
    val kind: Feedback.Kind = Feedback.Kind.Idea,
    val text: String = "",
    val isSending: Boolean = false,
    val sent: Boolean = false,
    /** Why the last send did not go, null when it did or none was tried. */
    val failure: FeedbackFailure? = null,
    /** Sent, but the screenshot could not go with it: the text went alone. */
    val sentWithoutScreenshot: Boolean = false,
    /** The screenshot chosen on the phone, as a content URI, before it is sent. */
    val screenshot: String? = null,
    /** False when Storage is not there: no button to add one. */
    val canAddScreenshot: Boolean = false,
) {
    val canSend: Boolean get() = text.isNotBlank() && text.trim().length <= Feedback.MAX_TEXT && !isSending
    val failed: Boolean get() = failure != null
}

/**
 * Why a request did not go (retour d'essai du 19/12): « vérifie ta connexion » was said for every
 * failure, even when the phone was online and the request was refused. A screenshot that cannot go
 * is no failure any more: the text goes alone (FeedbackFormState.sentWithoutScreenshot).
 */
enum class FeedbackFailure {
    /** No network, or too slow: try again later. */
    Offline,

    /** Firestore said no: the phone is online, « vérifie ta connexion » would be wrong. */
    Refused,
}

/** The kind of [error], looking through its causes. */
fun feedbackFailure(error: Throwable): FeedbackFailure {
    var current: Throwable? = error
    var depth = 0
    while (current != null && depth < 8) {
        when {
            current is PhotoRefusedException -> return FeedbackFailure.Refused
            current is FirebaseFirestoreException && current.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> return FeedbackFailure.Refused
        }
        current = current.cause
        depth++
    }
    return FeedbackFailure.Offline
}

/**
 * « Une idée ? Un souci ? » (PRD, récit 6 sexies). [context] is added on its own: the versions,
 * the phone and the screen it came from. The draft is kept in [savedState], so a text half
 * written survives Android stopping the app. Offline, Firestore keeps it and sends it later.
 */
class FeedbackFormViewModel(
    private val feedback: FeedbackRepository?,
    private val me: Member,
    private val context: FeedbackContext,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    /** Turns the chosen picture into a JPEG of at most 150 KB; null when there is no Storage. */
    private val encodeScreenshot: (suspend (String) -> ByteArray)? = null,
    private val writeTimeoutMillis: Long = 4_000,
    private val uploadTimeoutMillis: Long = 30_000,
    /** Keeps the reason of a failure for « Plantages », so the admin sees why it did not go. */
    private val onFailure: (Throwable) -> Unit = {},
) : ViewModel() {

    private val status = MutableStateFlow(FeedbackFormState(canAddScreenshot = encodeScreenshot != null))

    val uiState: StateFlow<FeedbackFormState> = combine(
        status,
        savedState.getStateFlow(KIND, Feedback.Kind.Idea.key),
        savedState.getStateFlow(TEXT, ""),
        savedState.getStateFlow<String?>(SHOT, null),
    ) { s, kind, text, shot ->
        s.copy(kind = Feedback.Kind.fromKey(kind) ?: Feedback.Kind.Idea, text = text, screenshot = shot.takeIf { encodeScreenshot != null })
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FeedbackFormState(canAddScreenshot = encodeScreenshot != null))

    fun choose(kind: Feedback.Kind) {
        savedState[KIND] = kind.key
    }

    fun type(text: String) {
        savedState[TEXT] = text.take(Feedback.MAX_TEXT)
        status.value = status.value.copy(failure = null)
    }

    /** A picture chosen in the photo picker, or null to take it off. */
    fun pickScreenshot(uri: String?) {
        savedState[SHOT] = uri
        status.value = status.value.copy(failure = null)
    }

    fun send() {
        val repo = feedback ?: return
        val state = uiState.value
        if (!state.canSend) return
        status.value = status.value.copy(isSending = true, failure = null)
        viewModelScope.launch {
            try {
                val shot = state.screenshot
                val encode = encodeScreenshot
                // The picture needs the network: when it cannot go (refused, too slow, unreadable),
                // the text still goes alone, so a problem always reaches the admin (retour d'essai
                // du 19/12: nothing went, and « vérifie ta connexion » hid the reason).
                val withShot = if (shot != null && encode != null) {
                    try {
                        val bytes = encode(shot)
                        withTimeoutOrNull(uploadTimeoutMillis) { repo.send(state.kind, state.text.trim(), me, context, bytes) }
                            ?: throw IllegalStateException("Screenshot too slow")
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        runCatching { onFailure(e) }
                        false
                    }
                } else {
                    false
                }
                if (!withShot) {
                    // Offline, Firestore keeps it and sends it later.
                    withTimeoutOrNull(writeTimeoutMillis) { repo.send(state.kind, state.text.trim(), me, context) }
                }
                val shotLeftOut = shot != null && encode != null && !withShot
                savedState[TEXT] = ""
                savedState[SHOT] = null
                status.value = status.value.copy(isSending = false, sent = true, sentWithoutScreenshot = shotLeftOut)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { onFailure(e) }
                status.value = status.value.copy(isSending = false, failure = feedbackFailure(e))
            }
        }
    }

    /** « Envoyer une autre demande » after the thanks. */
    fun again() {
        status.value = FeedbackFormState(canAddScreenshot = encodeScreenshot != null)
    }

    private companion object {
        const val KIND = "feedback_kind"
        const val TEXT = "feedback_text"
        const val SHOT = "feedback_screenshot"
    }
}

sealed interface FeedbackListState {
    data object Loading : FeedbackListState
    data object Error : FeedbackListState
    data class Ready(val items: List<Feedback>) : FeedbackListState
}

private fun listState(source: Flow<List<Feedback>>?): Flow<FeedbackListState> =
    (source ?: flowOf(emptyList()))
        .map<List<Feedback>, FeedbackListState> { FeedbackListState.Ready(it) }
        .catch { e -> if (e is CancellationException) throw e else emit(FeedbackListState.Error) }

/** « Retours » in Administration, for the admin principal: a state and a word for each one. */
class FeedbackListViewModel(private val feedback: FeedbackRepository?, private val writeTimeoutMillis: Long = 4_000) : ViewModel() {

    private val _actionFailed = MutableStateFlow(false)
    val actionFailed: StateFlow<Boolean> = _actionFailed.asStateFlow()

    private val reloads = Reloads()

    val uiState: StateFlow<FeedbackListState> = reloads.states<FeedbackListState>(FeedbackListState.Loading) { listState(feedback?.observeAll()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedbackListState.Loading)

    fun retry() = reloads.again()

    fun answer(id: String, status: Feedback.Status, note: String) {
        val repo = feedback ?: return
        write { repo.setStatus(id, status, note.trim().takeIf { it.isNotEmpty() }?.take(Feedback.MAX_NOTE)) }
    }

    fun remove(id: String) {
        val repo = feedback ?: return
        val shot = (uiState.value as? FeedbackListState.Ready)?.items?.firstOrNull { it.id == id }?.screenshot
        write { repo.delete(id, shot) }
    }

    fun failureShown() {
        _actionFailed.value = false
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                withTimeoutOrNull(writeTimeoutMillis) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _actionFailed.value = true
            }
        }
    }
}

/** « Mes demandes »: what the member sent, and the answer of the admin principal. */
class MyFeedbackViewModel(feedback: FeedbackRepository?, memberId: String) : ViewModel() {
    private val reloads = Reloads()

    val uiState: StateFlow<FeedbackListState> = reloads.states<FeedbackListState>(FeedbackListState.Loading) { listState(feedback?.observeMine(memberId)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedbackListState.Loading)

    fun retry() = reloads.again()
}
