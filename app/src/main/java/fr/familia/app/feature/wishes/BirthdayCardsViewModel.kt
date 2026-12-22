package fr.familia.app.feature.wishes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.BirthdayCardRepository
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.data.WRITE_WAIT_MILLIS
import fr.familia.app.core.data.writeOrQueue
import fr.familia.app.core.model.BirthdayCard
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.caresFor
import fr.familia.app.core.model.nextBirthday
import fr.familia.app.core.ui.UndoQueue
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The cards of vœux on a member's page (récit 36, avis EXPERT n° 11): those of their last birthday,
 * and on the day, the card I write. No count, nobody named for not writing, no reminder.
 */
data class BirthdayCardsState(
    val cards: List<BirthdayCard> = emptyList(),
    /** The day, on someone else's page, outside « Voir comme »: I may write or change my card. */
    val canWrite: Boolean = false,
    val mine: BirthdayCard? = null,
    val saving: Boolean = false,
    val failed: Boolean = false,
    /** « J'aime » (récit 149): the person, or who looks after a child, may put a heart on each card. */
    val canLike: Boolean = false,
    /** The heart did not reach the server. */
    val likeFailed: Boolean = false,
) {
    val isEmpty: Boolean get() = cards.isEmpty() && !canWrite
}

object BirthdayWishes {
    /** The year of the last birthday of someone born on [birthDate], today included; null without a date. */
    fun lastBirthdayYear(birthDate: LocalDate?, today: LocalDate): Int? {
        if (birthDate == null || !birthDate.isBefore(today)) return null
        val next = nextBirthday(birthDate, today)
        return if (next == today) today.year else next.year - 1
    }

    /** True on the day: the Bonne nouvelle of Familia was published less than 24 h ago (the rules say the same). */
    fun isOpen(newsCreatedAt: Instant?, now: Instant): Boolean =
        newsCreatedAt != null && newsCreatedAt.isAfter(now.minus(Duration.ofHours(24)))
}

/**
 * The cards begun and not sent, kept while the app runs (CAD-104): leaving the page of the person
 * no longer loses the words. By author too: another account of the phone never sees them.
 */
class WishDrafts {
    private val texts = mutableMapOf<String, String>()

    operator fun get(key: String): String? = texts[key]

    operator fun set(key: String, text: String?) {
        if (text.isNullOrBlank()) texts.remove(key) else texts[key] = text
    }

    companion object {
        val Shared = WishDrafts()
    }
}

class BirthdayCardsViewModel(
    private val cards: BirthdayCardRepository?,
    goodNews: GoodNewsRepository?,
    private val me: Member,
    private val person: Member,
    today: LocalDate,
    /** False in « Voir comme ». */
    mayWrite: Boolean = true,
    /** The year of the birthday shown; the last one when null (on the member's page). */
    birthdayYear: Int? = null,
    private val writeTimeoutMillis: Long = WRITE_WAIT_MILLIS,
    private val drafts: WishDrafts = WishDrafts.Shared,
    /** Last, so the tests can give it as a trailing lambda. */
    private val clock: () -> Instant = Instant::now,
) : ViewModel() {
    private val canLike = mayWrite && (me.id == person.id || caresFor(me, person))
    private val year = birthdayYear ?: BirthdayWishes.lastBirthdayYear(person.birthDate, today)
    private val saving = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)
    private val likeFailed = MutableStateFlow(false)

    private fun <T> Flow<T>.orElse(value: T): Flow<T> = catch { e -> if (e is CancellationException) throw e else emit(value) }

    private val list: Flow<List<BirthdayCard>> =
        if (cards == null || year == null) flowOf(emptyList()) else cards.observeFor(person.id, year).orElse(emptyList())

    private val open: Flow<Boolean> =
        if (goodNews == null || year != today.year || !mayWrite || me.id == person.id) {
            flowOf(false)
        } else {
            goodNews.observePost(BirthdayCard.newsId(year, person.id)).map { BirthdayWishes.isOpen(it?.createdAt, clock()) }.orElse(false)
        }

    /** « Retirer ma carte » (CAD-22): shown gone at once, removed once « Annuler » is no longer offered. */
    private val undoQueue = UndoQueue<String>(viewModelScope, onFailure = { failed.value = true })

    /** The cards, without mine while its removal waits. */
    private val shown: Flow<List<BirthdayCard>> = combine(list, undoQueue.pending) { l, pending ->
        if (me.id in pending) l.filterNot { it.authorId == me.id } else l
    }

    val uiState: StateFlow<BirthdayCardsState> = combine(shown, open, saving, failed, likeFailed) { l, o, s, f, lf ->
        BirthdayCardsState(cards = l, canWrite = o, mine = l.firstOrNull { it.authorId == me.id }, saving = s, failed = f, canLike = canLike, likeFailed = lf)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BirthdayCardsState())

    private val draftKey = "${me.id}>${person.id}>$year"

    /** The words begun and not sent; null when there is nothing more than my card. */
    var draft: String?
        get() = drafts[draftKey]
        set(value) {
            drafts[draftKey] = value?.takeIf { it.trim() != uiState.value.mine?.text }
        }

    /** Sends my card, or changes it. */
    fun send(text: String) {
        val repo = cards ?: return
        val y = year ?: return
        val state = uiState.value
        val word = text.trim()
        if (!state.canWrite || word.isEmpty() || word.length > BirthdayCard.TEXT_MAX || state.saving) return
        // Sent again while its removal waits: the card stays and is changed.
        val kept = undoQueue.undo(me.id)
        write(done = { drafts[draftKey] = null }) { repo.save(BirthdayCard(person.id, me.id, me.firstName, word, y), isNew = state.mine == null && !kept) }
    }

    fun remove() {
        val repo = cards ?: return
        val mine = uiState.value.mine ?: return
        write { repo.remove(mine) }
    }

    /** « Retirer ma carte » with « Annuler » for a moment (CAD-22). */
    fun removeLater() {
        val repo = cards ?: return
        val mine = uiState.value.mine ?: return
        failed.value = false
        undoQueue.start(me.id) { repo.remove(mine) }
    }

    /** « Annuler »: false when it was already removed. */
    fun undoRemove(): Boolean = undoQueue.undo(me.id)

    override fun onCleared() {
        undoQueue.flush()
    }

    /** Puts the heart of [card], or takes it back (récit 149). Offline it shows at once and waits for the network. */
    fun toggleLike(card: BirthdayCard) {
        val repo = cards ?: return
        if (!canLike) return
        likeFailed.value = false
        viewModelScope.launch {
            val ok = writeOrQueue(viewModelScope, writeTimeoutMillis, onLateFailure = { likeFailed.value = true }) {
                repo.setLike(card, if (card.liked) null else me.id)
            }
            if (!ok) likeFailed.value = true
        }
    }

    private fun write(done: () -> Unit = {}, block: suspend () -> Unit) {
        saving.value = true
        failed.value = false
        viewModelScope.launch {
            // Offline the card waits for the network and shows at once: « Envoyer » comes back after
            // a few seconds rather than staying « en cours » until the network returns.
            val ok = writeOrQueue(viewModelScope, writeTimeoutMillis, onLateFailure = { failed.value = true }) { block() }
            if (ok) done() else failed.value = true
            saving.value = false
        }
    }
}
