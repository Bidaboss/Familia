package fr.familia.app.feature.whoisit

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.Reloads
import fr.familia.app.core.data.WhoIsItRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.caresFor
import fr.familia.app.core.model.WhoIsItRevealChoice
import fr.familia.app.core.model.whoIsItRevealAt
import fr.familia.app.core.model.whoIsItRevealDay
import fr.familia.app.core.model.whoIsItRevealDays
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.core.model.WhoIsItFaceReview
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.model.WhoIsItSheet
import fr.familia.app.core.model.WhoIsItVerdicts
import fr.familia.app.core.model.parseWhoIsItYear
import fr.familia.app.core.model.whoIsItSummary
import fr.familia.app.core.photo.PhotoStorage
import fr.familia.app.core.photo.BackgroundPhotoSender
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.PhotoSendFinish
import fr.familia.app.core.photo.PhotoToSend
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.photo.follow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Year

/*
 * « Qui est-ce ? » (PRD, récits 43 et 131): an old photo, the family guesses who and the year, and
 * everything shows at the date its author chose. Before, one sees who answered, never what; only the
 * author of a photo with faces reads the answers, to judge them. No score, nobody is « right ».
 */

/** What this phone remembers for a member: the photos set aside, and those already guessed here. */
interface WhoIsItMemory {
    fun load(memberId: String, kind: String): Set<String>
    fun save(memberId: String, kind: String, ids: Set<String>)
}

class WhoIsItPreferences(context: Context) : WhoIsItMemory {
    private val prefs = context.getSharedPreferences("familia", Context.MODE_PRIVATE)
    override fun load(memberId: String, kind: String): Set<String> = prefs.getStringSet("whoIsIt-$kind-$memberId", emptySet()).orEmpty().toSet()
    override fun save(memberId: String, kind: String, ids: Set<String>) = prefs.edit { putStringSet("whoIsIt-$kind-$memberId", ids) }
}

const val GUESSED = "guessed"

// --- One photo: guess, then the reveal -----------------------------------------------------------

/** A member in the pastilles of « qui a répondu ». */
data class WhoIsItPlayer(val id: String, val name: String)

sealed interface WhoIsItPostUiState {
    data object Loading : WhoIsItPostUiState

    /** Its document is gone: removed. */
    data object Missing : WhoIsItPostUiState

    /** Not read (no network, a server error): it may well still be there (FAM-103). */
    data object Error : WhoIsItPostUiState

    data class Ready(
        val post: WhoIsItPost,
        /** At its date, or without one (a photo from before v2): the answer and every guess show. */
        val revealed: Boolean,
        /** Read by its author at any time, by the others once revealed; null before. */
        val answer: WhoIsItAnswer?,
        /** Everyone's guesses, once revealed; at once for the author of a photo with faces. */
        val guesses: List<WhoIsItGuess>,
        val isAuthor: Boolean,
        val canDelete: Boolean,
        /** Until the reveal, never its author, never in « Voir comme ». */
        val canGuess: Boolean,
        /** My guess, kept and changed until the reveal. */
        val myGuess: WhoIsItGuess? = null,
        /** Who answered, in the order of the server (pastilles, never their answer). */
        val answered: List<WhoIsItPlayer> = emptyList(),
        /** The members with the app, its author left out: « 3 sur 12 ont répondu ». */
        val players: Int = 0,
        /** Its author, until revealed: « Dévoiler maintenant », « Repousser ». */
        val canMoveReveal: Boolean = false,
        /** The guess form is open: no guess yet, or « Modifier ma réponse ». */
        val editing: Boolean = false,
        /** Its author, at any time: « Modifier l'indice ou la réponse » (l'admin, 23/12). */
        val canCorrect: Boolean = false,
        /** The form of the author is open: [hint], [who] and [year] are what it says. */
        val correcting: Boolean = false,
        val hint: String = "",
        val who: String = "",
        val year: String = "",
        val yearInvalid: Boolean = false,
        val sending: Boolean = false,
        val failed: Boolean = false,
        /** What the open form says of each face; null for one not touched yet. Empty without faces. */
        val names: List<WhoIsItName?> = emptyList(),
        /** The face whose names are open. */
        val naming: Int? = null,
        /** The faces with what was said of each, for who may read it; as the author holds them while [judging]. */
        val faces: List<WhoIsItFaceReview> = emptyList(),
        /** As written, whatever the author is choosing. */
        val verdicts: WhoIsItVerdicts = emptyMap(),
        /** Its author, on a photo with faces someone answered: « Valider les réponses ». */
        val canJudge: Boolean = false,
        val judging: Boolean = false,
        /** The author chose something « Valider les réponses » has not written yet. */
        val unsaved: Boolean = false,
        /** All is decided, and something is to write: a verdict proposed by the app counts. */
        val canValidate: Boolean = false,
    ) : WhoIsItPostUiState {
        /** « Encore 2 à décider ». */
        val toDecide: Int get() = faces.sumOf { it.left }

        /** Nothing waits for the author any more. */
        val validated: Boolean get() = canJudge && toDecide == 0 && !canValidate
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WhoIsItPostViewModel(
    private val repo: WhoIsItRepository?,
    private val memberId: String,
    private val memberName: String,
    private val postId: String,
    private val isOwner: Boolean,
    private val canWrite: Boolean = true,
    private val memory: WhoIsItMemory? = null,
    private val thisYear: Int = Year.now().value,
    private val writeTimeoutMillis: Long = 4_000,
    family: Flow<Family?> = flowOf(null),
    private val clock: () -> Instant = Instant::now,
) : ViewModel() {

    private val draft = MutableStateFlow(Draft())

    private data class Draft(
        val editing: Boolean = false,
        val correcting: Boolean = false,
        val hint: String = "",
        val who: String = "",
        val year: String = "",
        val yearInvalid: Boolean = false,
        val sending: Boolean = false,
        val failed: Boolean = false,
        val names: Map<Int, WhoIsItName> = emptyMap(),
        val naming: Int? = null,
        val judging: Boolean = false,
        /** What the author decided, not written yet; null while they changed nothing. */
        val sheet: WhoIsItSheet? = null,
    )

    /** What one may read of the answers. */
    private data class Read(val answer: WhoIsItAnswer?, val guesses: List<WhoIsItGuess>, val verdicts: WhoIsItVerdicts)

    private data class Readable(val answer: Boolean, val guesses: Boolean, val faces: Boolean)

    /** The photo, and whether it is revealed: true at its date, even before the server writes anything. */
    private val postAndReveal: Flow<Pair<WhoIsItPost?, Boolean>> = (repo?.observePost(postId) ?: flowOf(null)).flatMapLatest { post ->
        flow {
            val now = clock()
            val at = post?.revealAt
            if (post == null || at == null || post.isRevealed(now)) {
                emit(post to true)
            } else {
                emit(post to false)
                delay(Duration.between(now, at).toMillis() + REVEAL_MARGIN_MILLIS)
                emit(post to true)
            }
        }
    }

    /**
     * The answer to its author at once, to the others once revealed; the guesses once revealed, or at
     * once to the author of a photo with faces.
     * Firestore closes a refused listener for good: they are listened to again at the reveal.
     */
    private val readable: Flow<Readable> = postAndReveal
        .map { (post, revealed) ->
            val mine = post?.authorId == memberId
            val faces = post?.faces?.isNotEmpty() == true
            Readable(answer = revealed || mine, guesses = revealed || (mine && faces), faces = faces)
        }
        .distinctUntilChanged()

    private val reloads = Reloads()

    /** « Réessayer », or the network is back: a failed read is over, so this starts a new one. */
    fun retry() = reloads.again()

    val uiState: StateFlow<WhoIsItPostUiState> = if (repo == null) {
        MutableStateFlow(WhoIsItPostUiState.Missing)
    } else {
        reloads.states<WhoIsItPostUiState>(WhoIsItPostUiState.Loading) {
            combine(
                postAndReveal,
                readable.flatMapLatest { may ->
                    combine(
                        if (may.answer) repo.observeAnswer(postId) else flowOf(null),
                        if (may.guesses) repo.observeGuesses(postId) else flowOf(emptyList()),
                        if (may.answer && may.faces) repo.observeVerdicts(postId) else flowOf(emptyMap()),
                        ::Read,
                    )
                },
                combine(repo.observeMyGuess(postId, memberId).catch { emit(null) }, family.catch { emit(null) }) { mine, f -> mine to f },
                draft,
            ) { (post, revealed), (answer, guesses, verdicts), (mine, f), d ->
                if (post == null) return@combine WhoIsItPostUiState.Missing
                val isAuthor = post.authorId == memberId
                val canGuess = canWrite && !isAuthor && !revealed
                val canCorrect = canWrite && isAuthor && answer != null
                val saved = answer?.takeIf { post.faces.isNotEmpty() }?.let { WhoIsItSheet(it.withNames(post.faces.size), verdicts) }
                val sheet = d.sheet?.takeIf { d.judging } ?: saved
                val faces = sheet?.review(guesses).orEmpty()
                val canJudge = canCorrect && saved != null && guesses.isNotEmpty()
                val unsaved = canJudge && sheet != saved
                WhoIsItPostUiState.Ready(
                    post = post,
                    revealed = revealed,
                    answer = answer,
                    guesses = guesses,
                    isAuthor = isAuthor,
                    canDelete = canWrite && (isAuthor || isOwner || canCare(f, post.authorId)),
                    canGuess = canGuess,
                    myGuess = mine,
                    answered = post.guessers.map { id -> WhoIsItPlayer(id, f?.members?.firstOrNull { it.id == id }?.firstName ?: guesses.firstOrNull { it.memberId == id }?.name.orEmpty()) },
                    players = f?.members?.count { it.id != post.authorId && !it.uid.isNullOrBlank() } ?: 0,
                    canMoveReveal = canWrite && isAuthor && !revealed && post.revealAt != null,
                    editing = canGuess && (mine == null || d.editing),
                    canCorrect = canCorrect,
                    correcting = canCorrect && d.correcting,
                    hint = d.hint,
                    who = d.who,
                    year = d.year,
                    yearInvalid = d.yearInvalid,
                    sending = d.sending,
                    failed = d.failed,
                    names = post.faces.indices.map { d.names[it] },
                    naming = d.naming?.takeIf { it in post.faces.indices },
                    faces = faces,
                    verdicts = verdicts,
                    canJudge = canJudge,
                    judging = canJudge && d.judging,
                    unsaved = unsaved,
                    canValidate = canJudge && faces.sumOf { it.left } == 0 && (unsaved || sheet?.pending(guesses) == true),
                )
            }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(WhoIsItPostUiState.Error)
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WhoIsItPostUiState.Loading)
    }

    /** One name per face, even after an app from before the faces wrote the answer. */
    private fun WhoIsItAnswer.withNames(faces: Int): WhoIsItAnswer = copy(names = List(faces) { names.getOrNull(it) ?: WhoIsItName.Unknown })

    private fun canCare(family: Family?, authorId: String): Boolean {
        val me = family?.members?.firstOrNull { it.id == memberId } ?: return false
        val author = family.members.firstOrNull { it.id == authorId } ?: return false
        return caresFor(me, author)
    }

    fun setWho(text: String) = draft.update { it.copy(who = text.take(WhoIsItPost.MAX_WHO), failed = false) }
    fun setYear(text: String) = draft.update { it.copy(year = text.filter(Char::isDigit).take(4), yearInvalid = false, failed = false) }

    /** « Modifier ma réponse »: the form opens with what I said. */
    fun editGuess() {
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        if (!ready.canGuess) return
        val mine = ready.myGuess
        draft.value = Draft(
            editing = true,
            who = mine?.who.orEmpty(),
            year = mine?.year?.toString().orEmpty(),
            names = mine?.names.orEmpty().withIndex().associate { (face, name) -> face to name },
        )
    }

    /** A touch on a face, or on its row: the names open. */
    fun openFace(face: Int) = draft.update { if (it.sending) it else it.copy(naming = face) }

    fun closeFace() = draft.update { it.copy(naming = null) }

    /** What is said of the open face: someone, a text, or « Je ne connais pas ». */
    fun nameFace(name: WhoIsItName) = draft.update { d ->
        val face = d.naming ?: return@update d
        d.copy(names = d.names + (face to name), naming = null, failed = false)
    }

    /** « Annuler »: my answer, or what the author wrote, stays as it was. */
    fun cancelEdit() = draft.update { Draft() }

    /** « Envoyer »: the name and maybe the year. */
    fun guess() {
        val d = draft.value
        val year = parseWhoIsItYear(d.year, thisYear).getOrElse {
            draft.update { it.copy(yearInvalid = true) }
            return
        }
        val faces = (uiState.value as? WhoIsItPostUiState.Ready)?.post?.faces.orEmpty()
        if (faces.isEmpty()) {
            send(d.who.trim(), year)
        } else if (d.names.isNotEmpty()) {
            // The faces left aside are « Je ne connais pas ».
            val names = faces.indices.map { d.names[it] ?: WhoIsItName.Unknown }
            send(whoIsItSummary(names), year, names)
        }
    }

    /** « Je ne sais pas »: an answer too, it counts in « tout le monde a répondu ». */
    fun dontKnow() {
        val faces = (uiState.value as? WhoIsItPostUiState.Ready)?.post?.faces.orEmpty()
        send("", null, faces.map { WhoIsItName.Unknown })
    }

    private fun send(who: String, year: Int?, names: List<WhoIsItName> = emptyList()) {
        val r = repo ?: return
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        if (!ready.canGuess || draft.value.sending) return
        draft.update { it.copy(sending = true, failed = false) }
        viewModelScope.launch {
            val ok = attempt { r.guess(postId, WhoIsItGuess(memberId, memberName, who, year, names)) }
            if (ok) memory?.let { it.save(memberId, GUESSED, it.load(memberId, GUESSED) + postId) }
            draft.update { if (ok) Draft() else it.copy(sending = false, failed = true) }
        }
    }

    fun setHint(text: String) = draft.update { it.copy(hint = text.take(WhoIsItPost.MAX_HINT), failed = false) }

    /** « Modifier l'indice ou la réponse », its author only: the form opens with what they wrote. */
    fun correct() {
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        val answer = ready.answer ?: return
        if (!ready.canCorrect || draft.value.sending) return
        draft.value = Draft(
            correcting = true,
            hint = ready.post.hint,
            who = answer.who,
            year = answer.year?.toString().orEmpty(),
            names = ready.faces.withIndex().associate { (i, face) -> i to face.name },
        )
    }

    /** « Enregistrer »: only what changed is sent; nothing changed closes the form. */
    fun saveCorrection() {
        val r = repo ?: return
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        val before = ready.answer ?: return
        val d = draft.value
        val faces = ready.post.faces.size
        if (!ready.correcting || d.sending || (faces == 0 && d.who.isBlank())) return
        val year = parseWhoIsItYear(d.year, thisYear).getOrElse {
            draft.update { it.copy(yearInvalid = true) }
            return
        }
        // Another name for a face: how its answers were judged no longer holds.
        val sheet = if (faces == 0) null else WhoIsItSheet(before.withNames(faces), ready.verdicts).rename(List(faces) { d.names[it] ?: WhoIsItName.Unknown })
        val who = d.who.trim()
        val corrected = sheet?.answer?.takeIf { it.names != before.names }?.copy(year = year)
            ?: if (faces > 0) before.copy(year = year)
            // Someone else is on it: the link to the person of the tree no longer holds.
            else before.copy(who = who, year = year, personId = before.personId.takeIf { who == before.who })
        val answer = corrected.takeIf { it != before }
        val verdicts = sheet?.verdicts?.takeIf { it != ready.verdicts }
        val hint = d.hint.trim().takeIf { it != ready.post.hint }
        if (answer == null && hint == null) {
            draft.value = Draft()
            return
        }
        draft.update { it.copy(sending = true, failed = false) }
        viewModelScope.launch {
            val ok = attempt { r.correct(postId, hint, answer, verdicts) }
            draft.update { if (ok) Draft() else it.copy(sending = false, failed = true) }
        }
    }

    /** « Valider les réponses »: the author reads what was said of each face. */
    fun openJudging() {
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        if (ready.canJudge && !draft.value.sending) draft.value = Draft(judging = true)
    }

    /** What was not validated is forgotten: the screen asks before. */
    fun closeJudging() = draft.update { if (it.sending) it else Draft() }

    /** « ✓ » or « ✕ » on what was said of [face]. */
    fun judge(face: Int, key: String, right: Boolean) = decide { sheet, _ -> sheet.judge(face, key, right) }

    /** « Retenir » a name for a face the author does not know; null: « Personne ne sait ». */
    fun keep(face: Int, key: String?) = decide { sheet, guesses -> sheet.keep(face, key, guesses) }

    private fun decide(change: (WhoIsItSheet, List<WhoIsItGuess>) -> WhoIsItSheet) {
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        val answer = ready.answer ?: return
        if (!ready.judging) return
        draft.update { d ->
            if (d.sending) return@update d
            d.copy(sheet = change(d.sheet ?: WhoIsItSheet(answer.withNames(ready.post.faces.size), ready.verdicts), ready.guesses), failed = false)
        }
    }

    /** « Valider les réponses »: the names kept and every verdict at once, the proposed ones too. */
    fun validate() {
        val r = repo ?: return
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        val before = ready.answer ?: return
        if (!ready.judging || !ready.canValidate || draft.value.sending) return
        val sheet = (draft.value.sheet ?: WhoIsItSheet(before.withNames(ready.post.faces.size), ready.verdicts)).settled(ready.guesses)
        draft.update { it.copy(sending = true, failed = false) }
        viewModelScope.launch {
            val ok = attempt { r.correct(postId, null, sheet.answer.takeIf { it != before }, sheet.verdicts) }
            draft.update { if (ok) Draft(judging = true) else it.copy(sending = false, failed = true) }
        }
    }

    /** « Dévoiler maintenant », its author only: the server time, then the family is told. */
    fun revealNow() = moveReveal(null)

    /** « Repousser »: 18 h on [day], within the 30 days. */
    fun postpone(day: LocalDate) {
        if (day !in whoIsItRevealDays(clock(), FAMILY_ZONE)) return
        moveReveal(whoIsItRevealAt(day, FAMILY_ZONE))
    }

    private fun moveReveal(at: Instant?) {
        val r = repo ?: return
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        if (!ready.canMoveReveal || draft.value.sending) return
        draft.update { it.copy(sending = true, failed = false) }
        viewModelScope.launch {
            val ok = attempt { r.setRevealAt(postId, at) }
            draft.update { it.copy(sending = false, failed = !ok) }
        }
    }

    /** « Dévoiler plus tôt si tout le monde a répondu », its author only, until revealed. */
    fun setRevealEarly(early: Boolean) {
        val r = repo ?: return
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        if (!ready.canMoveReveal) return
        viewModelScope.launch {
            if (!attempt { r.setRevealEarly(postId, early) }) draft.update { it.copy(failed = true) }
        }
    }

    private suspend fun attempt(write: suspend () -> Unit): Boolean = try {
        withTimeoutOrNull(writeTimeoutMillis) { write() } != null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    fun delete() {
        val r = repo ?: return
        val ready = uiState.value as? WhoIsItPostUiState.Ready ?: return
        if (!ready.canDelete) return
        viewModelScope.launch {
            try {
                r.delete(postId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                draft.update { it.copy(failed = true) }
            }
        }
    }

    private companion object {
        /** The rules compare with the server's clock: a second later, the reads are open. */
        const val REVEAL_MARGIN_MILLIS = 1_000L
    }
}

// --- The list and the form ------------------------------------------------------------------------

sealed interface WhoIsItListUiState {
    data object Loading : WhoIsItListUiState
    data object Error : WhoIsItListUiState
    data class Ready(val posts: List<WhoIsItPost>) : WhoIsItListUiState
}

class WhoIsItListViewModel(repo: WhoIsItRepository?) : ViewModel() {
    private val reloads = Reloads()

    /** « Réessayer », or the network is back: a failed read is over, so this starts a new one. */
    fun retry() = reloads.again()

    val uiState: StateFlow<WhoIsItListUiState> = reloads.states<WhoIsItListUiState>(WhoIsItListUiState.Loading) {
        (repo?.observeLatest(LIST) ?: flowOf(emptyList()))
            .map<List<WhoIsItPost>, WhoIsItListUiState> { WhoIsItListUiState.Ready(it) }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(WhoIsItListUiState.Error)
            }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WhoIsItListUiState.Loading)

    private companion object {
        const val LIST = 100
    }
}

/** A face marked by the author, with who it is (or that they do not know). */
data class WhoIsItNamedFace(val face: WhoIsItFace, val name: WhoIsItName)

/** The face whose names are open: the one at [index] of the form, or a new one, not in it yet. */
data class WhoIsItNaming(val index: Int, val face: WhoIsItFace, val isNew: Boolean)

data class WhoIsItForm(
    val photo: String? = null,
    /** The faces to guess (30/12); without any, [who] names everyone. */
    val faces: List<WhoIsItNamedFace> = emptyList(),
    val hint: String = "",
    val who: String = "",
    val year: String = "",
    /** « Dans 3 jours » by default (récit 131). */
    val reveal: WhoIsItRevealChoice = WhoIsItRevealChoice.InThreeDays,
    /** The day picked with « Choisir une date ». */
    val revealDay: LocalDate? = null,
    /** « Dévoiler plus tôt si tout le monde a répondu », ticked by default. */
    val revealEarly: Boolean = true,
)

enum class WhoIsItFormError { PhotoMissing, WhoMissing, YearInvalid, RevealDayMissing }

enum class WhoIsItSaveFailure { NeedsNetwork, PhotoUnreadable, Failed }

sealed interface WhoIsItEditUiState {
    data class Editing(
        val form: WhoIsItForm = WhoIsItForm(),
        val errors: Set<WhoIsItFormError> = emptySet(),
        val sending: Boolean = false,
        val failure: WhoIsItSaveFailure? = null,
        val naming: WhoIsItNaming? = null,
    ) : WhoIsItEditUiState

    data class Done(val postId: String) : WhoIsItEditUiState
}

/**
 * « Publier une photo »: the photo first, then the post and its answer, so a post never shows
 * without its photo. The draft, its photo included, survives Android stopping the app.
 */
class WhoIsItEditViewModel(
    private val repo: WhoIsItRepository?,
    private val uploader: PhotoUploader?,
    private val memberId: String,
    private val memberName: String,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val isOnline: Flow<Boolean> = flowOf(true),
    private val storage: PhotoStorage? = null,
    private val thisYear: Int = Year.now().value,
    private val writeTimeoutMillis: Long = 10_000,
    private val clock: () -> Instant = Instant::now,
    /** Sends the photo then writes the post in the background, even if the app is closed (AUDIT-8). */
    private val background: BackgroundPhotoSender? = null,
) : ViewModel() {

    private val state = MutableStateFlow<WhoIsItEditUiState>(
        WhoIsItEditUiState.Editing(
            WhoIsItForm(
                hint = savedState[HINT] ?: "",
                who = savedState[WHO] ?: "",
                year = savedState[YEAR] ?: "",
                photo = savedState[PHOTO],
                faces = savedFaces(),
                reveal = WhoIsItRevealChoice.fromKey(savedState[REVEAL]),
                revealDay = savedState.get<String>(REVEAL_DAY)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                revealEarly = savedState[REVEAL_EARLY] ?: true,
            ),
        ),
    )

    /** The days « Choisir une date » offers. */
    fun revealDays(): ClosedRange<LocalDate> = whoIsItRevealDays(clock(), FAMILY_ZONE)

    /** The day of the reveal as the form stands; null while « Choisir une date » has none. */
    fun revealDay(form: WhoIsItForm): LocalDate? = whoIsItRevealDay(form.reveal, form.revealDay, clock(), FAMILY_ZONE)
    val uiState: StateFlow<WhoIsItEditUiState> = state.asStateFlow()
    private var showErrors = false

    private fun validate(form: WhoIsItForm): Set<WhoIsItFormError> = buildSet {
        if (form.photo == null) add(WhoIsItFormError.PhotoMissing)
        if (form.faces.isEmpty() && form.who.isBlank()) add(WhoIsItFormError.WhoMissing)
        if (parseWhoIsItYear(form.year, thisYear).isFailure) add(WhoIsItFormError.YearInvalid)
        if (revealDay(form) == null) add(WhoIsItFormError.RevealDayMissing)
    }

    private fun edit(change: (WhoIsItForm) -> WhoIsItForm) = state.update { current ->
        if (current !is WhoIsItEditUiState.Editing || current.sending) return@update current
        val form = change(current.form)
        savedState[HINT] = form.hint
        savedState[WHO] = form.who
        savedState[YEAR] = form.year
        savedState[PHOTO] = form.photo
        savedState[FACES] = form.faces.flatMap { listOf(it.face.x, it.face.y) }.toDoubleArray()
        savedState[FACE_NAMES] = form.faces.map { it.name.name }.toTypedArray()
        savedState[FACE_PEOPLE] = form.faces.map { it.name.personId.orEmpty() }.toTypedArray()
        savedState[REVEAL] = form.reveal.key
        savedState[REVEAL_DAY] = form.revealDay?.toString()
        savedState[REVEAL_EARLY] = form.revealEarly
        current.copy(form = form, errors = if (showErrors) validate(form) else emptySet(), failure = null)
    }

    private fun savedFaces(): List<WhoIsItNamedFace> {
        val names = savedState.get<Array<String>>(FACE_NAMES).orEmpty()
        val people = savedState.get<Array<String>>(FACE_PEOPLE).orEmpty()
        return savedState.get<DoubleArray>(FACES)?.toList().orEmpty().chunked(2).mapIndexed { i, (x, y) ->
            WhoIsItNamedFace(WhoIsItFace(x, y), WhoIsItName(names.getOrElse(i) { "" }, people.getOrNull(i)?.takeIf { it.isNotEmpty() }))
        }
    }

    /** Another photo has other faces: its marks start again. */
    fun setPhoto(uri: String?) = edit { if (uri == it.photo) it else it.copy(photo = uri, faces = emptyList()) }

    private fun naming(change: (WhoIsItEditUiState.Editing) -> WhoIsItNaming?) = state.update { current ->
        if (current is WhoIsItEditUiState.Editing && !current.sending) current.copy(naming = change(current)) else current
    }

    /** A touch on the photo: a new number there, whose names open at once. It stays once it has an answer. */
    fun placeFace(face: WhoIsItFace) = naming { s ->
        val next = s.form.faces.size
        if (next < WhoIsItPost.MAX_FACES) WhoIsItNaming(next, face, isNew = true) else null
    }

    fun openFace(index: Int) = naming { s -> s.form.faces.getOrNull(index)?.let { WhoIsItNaming(index, it.face, isNew = false) } }

    fun closeFace() = naming { null }

    fun nameFace(name: WhoIsItName) {
        val at = (state.value as? WhoIsItEditUiState.Editing)?.naming ?: return
        val named = WhoIsItNamedFace(at.face, name)
        edit { form -> form.copy(faces = if (at.isNew) form.faces + named else form.faces.mapIndexed { i, f -> if (i == at.index) named else f }) }
        closeFace()
    }

    /** « Enlever ce repère »: the next ones take the number before. */
    fun removeFace() {
        val at = (state.value as? WhoIsItEditUiState.Editing)?.naming ?: return
        if (!at.isNew) edit { form -> form.copy(faces = form.faces.filterIndexed { i, _ -> i != at.index }) }
        closeFace()
    }
    fun setHint(text: String) = edit { it.copy(hint = text.take(WhoIsItPost.MAX_HINT)) }
    fun setWho(text: String) = edit { it.copy(who = text.take(WhoIsItPost.MAX_WHO)) }
    fun setYear(text: String) = edit { it.copy(year = text.filter(Char::isDigit).take(4)) }
    fun setReveal(choice: WhoIsItRevealChoice) = edit { it.copy(reveal = choice) }
    fun setRevealDay(day: LocalDate) = edit { it.copy(reveal = WhoIsItRevealChoice.OnDate, revealDay = day) }
    fun setRevealEarly(early: Boolean) = edit { it.copy(revealEarly = early) }

    fun publish() {
        val current = state.value as? WhoIsItEditUiState.Editing ?: return
        if (current.sending) return
        val errors = validate(current.form)
        if (errors.isNotEmpty()) {
            showErrors = true
            state.value = current.copy(errors = errors)
            return
        }
        viewModelScope.launch { state.value = write(current) }
    }

    private suspend fun write(s: WhoIsItEditUiState.Editing): WhoIsItEditUiState {
        val r = repo ?: return s.copy(failure = WhoIsItSaveFailure.Failed)
        val upload = uploader
        val photo = s.form.photo ?: return s
        if (upload == null || !isOnline.first()) return s.copy(failure = WhoIsItSaveFailure.NeedsNetwork)
        val day = revealDay(s.form) ?: return s.copy(errors = setOf(WhoIsItFormError.RevealDayMissing))
        val post = WhoIsItPost(
            r.newPostId(),
            memberId,
            memberName,
            s.form.hint.trim(),
            null,
            revealAt = whoIsItRevealAt(day, FAMILY_ZONE),
            revealEarly = s.form.revealEarly,
            faces = s.form.faces.map { it.face },
        )
        val names = s.form.faces.map { it.name }
        val who = if (names.isEmpty()) s.form.who.trim() else whoIsItSummary(names)
        val answer = WhoIsItAnswer(who, parseWhoIsItYear(s.form.year, thisYear).getOrNull(), names = names)
        state.value = s.copy(sending = true, failure = null)
        return try {
            if (background != null) {
                val sendId = background.start(listOf(PhotoToSend(photo, post.photoPath, post.thumbPath)), PhotoSendFinish.NewWhoIsIt(post, answer))
                val end = background.follow(sendId)
                if (end is BackgroundSendState.Failed) throw IllegalStateException(end.reason.name)
            } else {
                upload.upload(photo, post.photoPath, post.thumbPath)
                withTimeoutOrNull(writeTimeoutMillis) { r.publish(post, answer) } ?: throw IOException("timeout")
            }
            listOf(HINT, WHO, YEAR, PHOTO, FACES, FACE_NAMES, FACE_PEOPLE, REVEAL, REVEAL_DAY, REVEAL_EARLY).forEach { savedState.remove<Any>(it) }
            WhoIsItEditUiState.Done(post.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            removeFiles(post)
            val failure = when {
                e is IOException && e.message != "timeout" -> WhoIsItSaveFailure.PhotoUnreadable
                isOnline.first() -> WhoIsItSaveFailure.Failed
                else -> WhoIsItSaveFailure.NeedsNetwork
            }
            s.copy(sending = false, failure = failure)
        }
    }

    /** Best effort: a file left behind is only a photo nobody is shown. */
    private suspend fun removeFiles(post: WhoIsItPost) {
        val files = storage ?: return
        for (path in listOf(post.photoPath, post.thumbPath)) {
            try {
                files.delete(path)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never sent, or offline.
            }
        }
    }

    private companion object {
        const val HINT = "whoIsIt_hint"
        const val WHO = "whoIsIt_who"
        const val YEAR = "whoIsIt_year"
        const val PHOTO = "whoIsIt_photo"
        const val FACES = "whoIsIt_faces"
        const val FACE_NAMES = "whoIsIt_faceNames"
        const val FACE_PEOPLE = "whoIsIt_facePeople"
        const val REVEAL = "whoIsIt_reveal"
        const val REVEAL_DAY = "whoIsIt_revealDay"
        const val REVEAL_EARLY = "whoIsIt_revealEarly"
    }
}
