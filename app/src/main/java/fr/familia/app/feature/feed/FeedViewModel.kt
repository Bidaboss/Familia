package fr.familia.app.feature.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.feature.yearago.YearAgoMemory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * The gazette of the Accueil, out of the screen (AUDIT-5): the ~15 sources stay open while the member
 * goes to a page and back, or puts the app aside a moment ([STOP_AFTER_MS]); before, each return
 * opened every listener again. One per Accueil (the entry of its navigation), per member.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val memberId: String,
    families: Flow<Family?>,
    days: Flow<LocalDate>,
    firstDay: LocalDate,
    /** The sources of the gazette for what is known now ([feedSources] in the app). */
    private val sourcesOf: (FeedInputs) -> List<FeedSource>,
    private val saved: SavedStateHandle = SavedStateHandle(),
    threads: GazetteThreadRepository? = null,
    private val clock: () -> Instant = Instant::now,
) : ViewModel() {

    /** What the screen knows and the sources need: the member, « Il y a un an », « Notre année ». */
    private val screen = MutableStateFlow<ScreenInputs?>(null)

    /** « Voir plus ancien »: 14 days more each time; kept if Android closes the app in the background. */
    val pages: StateFlow<Int> = saved.getStateFlow(PAGES_KEY, 1)

    /** How many cards each window brought: « Voir plus ancien » goes once going back brings nothing more. */
    private val loaded = MutableStateFlow<Map<Int, Int>>(emptyMap())

    /** Pull to refresh (AUDIT-8): goes up at each pull; the photos that failed try again with it. */
    val refreshes: StateFlow<Int> get() = refreshCount
    private val refreshCount = MutableStateFlow(0)

    /** True from the pull until the fresh cards are there, [REFRESH_MAX_MS] at most. */
    val refreshing: StateFlow<Boolean> get() = refreshingNow
    private val refreshingNow = MutableStateFlow(false)

    /** « Réessayer » after the family failed: its listener is opened again. */
    private val familyTries = MutableStateFlow(0)

    /**
     * The family once read (null inside: no family, without Firebase); null: not read yet. A family
     * that could not be read is [Known.failed] (GAZ-04): the screen says so instead of waiting forever.
     */
    private val knownFamily: StateFlow<Known?> = familyTries
        .flatMapLatest { families.map { Known(it) }.catch { emit(Known(null, failed = true)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** True when the family could not be read: the gazette shows the error and « Réessayer ». */
    val familyFailed: StateFlow<Boolean> = knownFamily.map { it?.failed == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), false)

    /** What failed among the sources of the window shown (GAZ-04); [FeedFailure.None] when all answered. */
    val failure: StateFlow<FeedFailure> get() = failureNow
    private val failureNow = MutableStateFlow(FeedFailure.None)

    val family: StateFlow<Family?> = knownFamily.map { it?.family }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    val today: StateFlow<LocalDate> = days.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), firstDay)

    /**
     * The cards, newest first; null while they load the first time. Back from a publication the last
     * cards of this member show while the fresh ones come (FeedCardsMemory), never an empty gazette.
     */
    val cards: StateFlow<List<FeedCard>?> =
        // The family is awaited: the sources are built once with it, not first without it then again.
        combine(knownFamily, today, pages, screen, refreshCount) { known, today, pages, screen, refresh ->
            if (known == null || screen == null) null else Triple(FeedInputs(screen.me, known.family, today, screen.yearAgo, screen.reviewYear), pages, refresh)
        }
            .filterNotNull()
            .distinctUntilChanged()
            .flatMapLatest { (what, pages, _) ->
                // A new « now » with each change: a publication of a moment ago is in the window.
                val window = FeedWindow(pages, clock())
                val sources = sourcesOf(what)
                if (sources.isEmpty()) {
                    failureNow.value = FeedFailure.None
                    flowOf(emptyList())
                } else {
                    // A source that fails gives no card, and says it failed (GAZ-04): never a silent hole.
                    combine(sources.map { source -> source.cards(window).map { SourceCards(it) }.catch { emit(SourceCards(emptyList(), failed = true)) } }) { answers ->
                        failureNow.value = feedFailure(answers.count { it.failed }, answers.size)
                        mergeFeed(answers.map { it.cards })
                    }
                }.onEach { list ->
                    loaded.update { it + (window.pages to list.size) }
                    refreshingNow.value = false
                }
            }
            .onEach { list -> FeedCardsMemory.keep(memberId, list) }
            .stateIn<List<FeedCard>?>(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), FeedCardsMemory.of(memberId))

    /** Whether « Voir plus ancien » shows: 12 weeks at most, and not once the gazette has ended. */
    val canLoadMore: StateFlow<Boolean> = combine(pages, loaded) { pages, loaded -> pages < MAX_PAGES && !feedEnded(pages, loaded) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), true)

    /** The J'aime and last comments of the cards, one listener per thread shared by the card and its detail. */
    val sharedThreads: GazetteThreadRepository? = threads?.let { SharedGazetteThreads(it, viewModelScope) }

    /** Told by the screen at each composition; nothing is read again unless something changed. */
    fun show(me: Member, yearAgo: Flow<YearAgoMemory?>?, reviewYear: Int?) {
        val now = screen.value
        // The member's other fields (a new photo…) never change the sources: same id, same gazette.
        if (now != null && now.me.id == me.id && now.yearAgo === yearAgo && now.reviewYear == reviewYear) return
        screen.value = ScreenInputs(me, yearAgo, reviewYear)
    }

    fun more() {
        saved[PAGES_KEY] = pages.value + 1
    }

    /** Pull to refresh: a new window from now, so every source is read again. */
    fun refresh() {
        refreshingNow.value = true
        refreshCount.update { it + 1 }
        viewModelScope.launch {
            delay(REFRESH_MAX_MS)
            refreshingNow.value = false
        }
    }

    /** « Réessayer » (GAZ-04): the family again if it failed, and every source from now. */
    fun retry() {
        if (knownFamily.value?.failed == true) familyTries.update { it + 1 }
        refresh()
    }

    private class Known(val family: Family?, val failed: Boolean = false)

    private class SourceCards(val cards: List<FeedCard>, val failed: Boolean = false)

    private class ScreenInputs(val me: Member, val yearAgo: Flow<YearAgoMemory?>?, val reviewYear: Int?)

    companion object {
        /** Away from the Accueil less than this (a page, the app put aside): nothing is closed. */
        const val STOP_AFTER_MS = 5_000L

        /** The longest the refresh circle turns. */
        const val REFRESH_MAX_MS = 10_000L
        private const val PAGES_KEY = "gazette-pages"
    }
}

/** What the sources are built from. Equal inputs: the same sources, nothing opened again. */
class FeedInputs(
    val me: Member,
    val family: Family?,
    val today: LocalDate,
    val yearAgo: Flow<YearAgoMemory?>?,
    val reviewYear: Int?,
) {
    override fun equals(other: Any?): Boolean = other is FeedInputs && other.me.id == me.id && other.family == family &&
        other.today == today && other.yearAgo === yearAgo && other.reviewYear == reviewYear

    override fun hashCode(): Int = listOf(me.id, family, today, reviewYear).hashCode()
}

/** What did not load in the gazette (GAZ-04). */
enum class FeedFailure {
    /** Every source answered. */
    None,

    /** Some sources failed: their cards are missing, the others show, under a band « Réessayer ». */
    Partial,

    /** Every source failed: the gazette shows the error, never « Rien de nouveau ». */
    All,
}

internal fun feedFailure(failed: Int, total: Int): FeedFailure = when {
    failed == 0 -> FeedFailure.None
    failed >= total -> FeedFailure.All
    else -> FeedFailure.Partial
}

/** « Voir plus ancien » goes back 14 days each time, 12 weeks at most. */
internal const val MAX_PAGES = 6

/**
 * The threads of the gazette (J'aime, comments) read once per thread, whoever asks: a card and its
 * detail share one listener, and a card scrolled away keeps it [LINGER_MS], so scrolling back and
 * forth opens nothing again. The rules of gazetteThreads depend on the id of each thread, so a
 * grouped query (whereIn) would be refused: one listener per thread stays the way to read them.
 */
internal class SharedGazetteThreads(
    private val base: GazetteThreadRepository,
    private val scope: CoroutineScope,
) : GazetteThreadRepository {
    private val shared = ConcurrentHashMap<String, Flow<GazetteThread>>()

    override fun observe(threadId: String): Flow<GazetteThread> = shared.getOrPut(threadId) {
        base.observe(threadId)
            // An error never reaches the scope of the gazette: the card shows an empty thread, as before.
            .catch { emit(GazetteThread()) }
            .shareIn(scope, SharingStarted.WhileSubscribed(LINGER_MS, 0), replay = 1)
    }

    override suspend fun react(threadId: String, memberId: String, reaction: String?) = base.react(threadId, memberId, reaction)

    companion object {
        const val LINGER_MS = 30_000L
    }
}
