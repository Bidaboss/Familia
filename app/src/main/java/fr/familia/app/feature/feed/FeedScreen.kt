package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.viewas.LocalViewAs
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import fr.familia.app.core.photo.LocalPhotoRetry
import fr.familia.app.core.ui.rememberTick
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import androidx.compose.runtime.mutableStateMapOf
import java.time.Instant
import androidx.compose.ui.input.nestedscroll.nestedScroll
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.rememberFabScroll

/** The fil as the Accueil holds it: the cards (null while they load) and the badge of « Le fil ». */
class FeedState(
    val cards: List<FeedCard>?,
    val context: FeedContext?,
    val unseen: Int,
    val canLoadMore: Boolean,
    val onMore: () -> Unit,
    val onSeen: () -> Unit,
    /** J'aime and comments under the cards (récit 115); null without Firebase. */
    val social: FeedSocialEnv? = null,
    /** Pull to refresh (AUDIT-8): reads the gazette again; null where it cannot (previews, tests). */
    val onRefresh: (() -> Unit)? = null,
    /** True from the pull until the fresh cards are there. */
    val refreshing: Boolean = false,
    /** Goes up at each pull: the photos that could not load try again ([LocalPhotoRetry]). */
    val refreshCount: Int = 0,
)

/** The brown of « ＋ Publier » (brief §3: « brun très foncé, texte clair »). */
private val PublishBrown = Color(0xFF3A2A1A)

/** The cream glass of « Voir plus ancien » and of the refresh circle, readable on the photo. */
private val GlassCream = Color(0xF2FFFAF2)

/** « Voir plus ancien » goes back 14 days each time, 12 weeks at most. */
private const val MAX_PAGES = 6

/**
 * The end of the gazette: the last « Voir plus ancien » brought no card more than the window before.
 * While the window is still loading, or the one before is not known, there may be more.
 */
internal fun feedEnded(pages: Int, loaded: Map<Int, Int>): Boolean {
    if (pages <= 1) return false
    val now = loaded[pages] ?: return false
    val before = loaded[pages - 1] ?: return false
    return now <= before
}

@Composable
fun rememberFeedState(container: AppContainer?, me: Member): FeedState {
    val families = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by families.collectAsStateWithLifecycle(initialValue = null)
    val days = remember { currentDayFlow() }
    val today by days.collectAsStateWithLifecycle(initialValue = familyToday())
    var pages by rememberSaveable(key = "gazette-pages") { mutableIntStateOf(1) }
    // Pull to refresh (AUDIT-8): a new window, so every source is read again from now.
    var refreshCount by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    val now = remember(pages, today, refreshCount) { Instant.now() }
    val sources = rememberFeedSources(container, me, family, today)
    // How many cards each window brought: « Voir plus ancien » goes once going back brings nothing
    // more (l'admin, 29/11: « ne pas mettre "Voir plus ancien" quand c'est la fin »).
    val loaded = remember { mutableStateMapOf<Int, Int>() }
    val flow: Flow<List<FeedCard>> = remember(sources, pages, now) {
        val window = FeedWindow(pages, now)
        if (sources.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(sources.map { source -> source.cards(window).catch { emit(emptyList()) } }) { lists -> mergeFeed(lists.toList()) }
        }.onEach {
            loaded[window.pages] = it.size
            refreshing = false
        }
    }
    // The cards are often the same: the circle still shows a short moment, never more than 10 s.
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(REFRESH_MAX_MS)
            refreshing = false
        }
    }
    // Back from a publication the gazette comes back at once, where it was (l'admin, 26/11): the last
    // cards of this member show while the fresh ones load, so the list is never empty (and scrolled to
    // the top) for a moment.
    val cards by flow.collectAsStateWithLifecycle(initialValue = FeedCardsMemory.of(me.id))
    LaunchedEffect(cards) { cards?.let { FeedCardsMemory.keep(me.id, it) } }
    val context = LocalContext.current
    val prefs = remember(context) { FeedPreferences(context.applicationContext) }
    var seenAt by remember(me.id) { mutableStateOf(prefs.seenAt(me.id)) }
    // Read only in « Voir comme » (récit 67).
    val readOnly = LocalViewAs.current.viewed != null
    return FeedState(
        cards = cards,
        context = family?.let { FeedContext(me, it, today, readOnly) },
        unseen = cards?.let { unseenCount(it, seenAt, me.id) } ?: 0,
        canLoadMore = pages < MAX_PAGES && !feedEnded(pages, loaded),
        social = remember(container, me, readOnly) {
            container?.gazetteThreadRepository?.let { FeedSocialEnv(it, container.gazetteCommentRepository, me, readOnly, container) }
        },
        onMore = { pages += 1 },
        onRefresh = {
            refreshing = true
            refreshCount += 1
        },
        refreshing = refreshing,
        refreshCount = refreshCount,
        onSeen = {
            val at = Instant.now()
            seenAt = at
            // Read only (« Voir comme »): looking does not mark the fil as seen.
            if (!readOnly) prefs.setSeenAt(me.id, at)
        },
    )
}

/**
 * « Le fil » (maquette F2 bis): the cards newest first, cut by day, then « Voir plus ancien ». It
 * says when nothing happened in the window.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedList(
    state: FeedState,
    modifier: Modifier = Modifier,
    top: (@Composable () -> Unit)? = null,
    /** « ＋ Publier » floating at the bottom (brief §3); null in « Voir comme ». */
    onPublish: (() -> Unit)? = null,
    /**
     * What stays at the top once [top] has scrolled away (the pill of « Ma journée », piste B), given
     * the way back to the top of the gazette; null: nothing stays.
     */
    pinned: (@Composable (onTop: () -> Unit) -> Unit)? = null,
) {
    val cards = state.cards
    val context = state.context
    LaunchedEffect(cards) { state.onSeen() }
    // Before the early return below, so the scroll is kept (saved) whatever the loading does.
    // Own keys: several rememberSaveable of one function share a key and are restored in the order of the
    // calls, so a state saved by another version (calls in another order) crashed with a ClassCastException
    // (« Plantages », 29/11).
    val listState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.foundation.lazy.LazyListState.Saver,
        key = "gazette-list",
    ) { androidx.compose.foundation.lazy.LazyListState() }
    // Back from a tile, the gazette comes back on the card that was touched (retour du 30/11). The saved
    // index alone is not enough: the cards come back in several steps (the family, then each source), so
    // a first, shorter list clamped the index and the gazette came back near the top. The key of the
    // first card shown is kept with its offset, and the list goes back to it once that card is there.
    var anchorKey by rememberSaveable(key = "gazette-anchor-key") { mutableStateOf<String?>(null) }
    var anchorOffset by rememberSaveable(key = "gazette-anchor-offset") { mutableIntStateOf(0) }
    var restoring by remember { mutableStateOf(anchorKey != null) }
    if (cards == null || context == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val todayLabel = stringResource(R.string.feed_day_today)
    val yesterdayLabel = stringResource(R.string.feed_day_yesterday)
    // The card opened by its counter of comments (brief §4), over the gazette; kept by its key.
    var detailKey by rememberSaveable(key = "gazette-detail") { mutableStateOf<String?>(null) }
    val detail = detailKey?.let { key -> cards.firstOrNull { it.key == key } }
    // A touched notification (a comment, a mention) opens the detail of its card once it shows;
    // a card no longer in the gazette leaves the gazette as it is.
    val askedThread by GazetteThreadRequest.asked.collectAsStateWithLifecycle()
    LaunchedEffect(askedThread, cards) {
        val threadId = askedThread ?: return@LaunchedEffect
        cardOfThread(cards, threadId)?.let {
            detailKey = it.key
            GazetteThreadRequest.consume()
        }
    }
    LaunchedEffect(askedThread) {
        if (askedThread != null) {
            delay(10_000)
            GazetteThreadRequest.consume()
        }
    }
    val memberOf: (String) -> Member? = remember(context) { { id -> context.member(id) } }
    val fab = rememberFabScroll()
    // A day pill opens the Planning on its day (l'admin, 29/11); not in « Voir comme ».
    val openDay = fr.familia.app.feature.planning.LocalOpenPlanningOn.current.takeIf { !context.readOnly }
    val scope = rememberCoroutineScope()
    val topGone by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val itemKeys = feedItemKeys(top != null, cards, state.canLoadMore)
    LaunchedEffect(itemKeys, restoring) {
        if (!restoring) return@LaunchedEffect
        anchorIndex(itemKeys, anchorKey)?.let { index ->
            // Done first: this scroll is not a gesture of the member, and nothing cancels it.
            restoring = false
            scope.launch { listState.scrollToItem(index, anchorOffset) }
        }
    }
    // A card gone in the meantime: the gazette stays where it is, and follows the scroll again.
    LaunchedEffect(restoring) {
        if (restoring) {
            delay(ANCHOR_WAIT_MS)
            restoring = false
        }
    }
    // The member scrolls while the card is awaited: the gazette follows the finger, it never jumps back.
    LaunchedEffect(listState, restoring) {
        if (restoring) {
            snapshotFlow { listState.isScrollInProgress }.first { it }
            restoring = false
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            val index = listState.firstVisibleItemIndex
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key?.toString() to listState.firstVisibleItemScrollOffset
        }.collect { (key, offset) ->
            if (!restoring && key != null) {
                anchorKey = key
                anchorOffset = offset
            }
        }
    }
    val tick = rememberTick()
    val pull = rememberPullToRefreshState()
    val refreshLabel = stringResource(R.string.feed_refresh)
    val onRefresh = state.onRefresh
    Box(modifier.fillMaxSize().nestedScroll(fab.connection)) {
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = {
            tick()
            onRefresh?.invoke()
        },
        state = pull,
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                if (onRefresh != null) customActions = listOf(CustomAccessibilityAction(refreshLabel) { onRefresh(); true })
            },
        // Cream glass and dark brown ink, over the photo of the theme and under nothing.
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pull,
                isRefreshing = state.refreshing,
                containerColor = GlassCream,
                color = PublishBrown,
                modifier = Modifier.align(Alignment.TopCenter).zIndex(1f),
            )
        },
    ) {
    CompositionLocalProvider(LocalPhotoRetry provides state.refreshCount) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        // Room under the last card for « ＋ Publier ».
        contentPadding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 4.dp, bottom = if (onPublish != null) FamiliaFabDefaults.ListBottomSpace else 24.dp),
        // 8 dp between two actualités of a day (PRODUIT-127); the day titles keep their 12 dp.
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        top?.let { item(key = FEED_TOP_KEY) { it() } }
        if (cards.isEmpty()) {
            item(key = FEED_EMPTY_KEY) {
                Text(
                    stringResource(R.string.feed_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (LocalFeedGlass.current) fr.familia.app.core.theme.PhotoSectionText else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
        feedDays(cards).forEach { (day, onDay) ->
            item(key = feedDayKey(day), contentType = FEED_DAY_TYPE) {
                val label = feedDayLabel(day, context.today, todayLabel, yesterdayLabel)
                FeedDayHeader(
                    label,
                    feedDayEmoji(day, context.today),
                    onOpen = openDay?.let { open -> { open(day) } },
                    spoken = stringResource(R.string.feed_day_open_planning, fr.familia.app.core.ui.frenchDate(day, "EEEE d MMMM")),
                    fallback = feedDayShortLabel(day, context.today),
                )
            }
            // The type of each card: scrolling reuses a card of the same kind, not any card (lot « appli plus rapide »).
            items(onDay, key = { it.key }, contentType = { it::class }) { card ->
                // Only a card whose comments live on its thread has a detail; the others open their page.
                val openDetail: (() -> Unit)? = if (state.social != null && card.social?.own == null) ({ detailKey = card.key }) else null
                CompositionLocalProvider(
                    LocalFeedMember provides memberOf,
                    LocalFeedSocialEnv provides state.social,
                    LocalFeedCardSocial provides card.social,
                    LocalFeedCardDetail provides openDetail,
                ) {
                    card.Content(context)
                }
            }
        }
        if (state.canLoadMore) {
            item(key = FEED_MORE_KEY) {
                // A button of cream glass, dark brown text (prototype), readable on the photo.
                Button(
                    onClick = state.onMore,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GlassCream, contentColor = PublishBrown),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.feed_more), fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
    }
    }
    if (pinned != null && top != null && topGone) {
        Box(Modifier.align(Alignment.TopCenter).padding(horizontal = ClaySpacing.screen, vertical = 8.dp)) {
            pinned { scope.launch { listState.animateScrollToItem(0) } }
        }
    }
    if (onPublish != null) {
        // « ＋ Publier », the one creation button of every menu (spec boutons-creation): folded into
        // « ＋ » while the gazette scrolls down, unfolded when it scrolls back up.
        FamiliaFab(
            stringResource(R.string.gazette_publish_fab),
            onClick = onPublish,
            expanded = fab.expanded,
            modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
        )
    }
    val social = detail?.social
    if (detail != null && social != null && state.social != null) {
        FeedCardDetail(detail, social, context, state.social, onClose = { detailKey = null })
    }
    }
}

/** The longest the refresh circle turns. */
private const val REFRESH_MAX_MS = 10_000L

private const val FEED_TOP_KEY = "top"
private const val FEED_EMPTY_KEY = "empty"
private const val FEED_MORE_KEY = "more"
private const val FEED_DAY_TYPE = "day"

/**
 * How long the gazette waits for the card it was on before following the scroll again. 15 s, not 5
 * (retour du 30/11 sur une carte Envies): the wishes come last, once every wish list has sent its
 * items, and the gazette came back at the top. A finger on the list stops the wait at once anyway.
 */
internal const val ANCHOR_WAIT_MS = 15_000L

internal fun feedDayKey(day: java.time.LocalDate): String = "day-$day"

/** The keys of the items of [FeedList], in their order: the same as its LazyColumn. */
internal fun feedItemKeys(hasTop: Boolean, cards: List<FeedCard>, canLoadMore: Boolean): List<String> = buildList {
    if (hasTop) add(FEED_TOP_KEY)
    if (cards.isEmpty()) add(FEED_EMPTY_KEY)
    feedDays(cards).forEach { (day, onDay) ->
        add(feedDayKey(day))
        onDay.forEach { add(it.key) }
    }
    if (canLoadMore) add(FEED_MORE_KEY)
}

/** Where the gazette goes back to: the item of [anchor], once it is in the list; null: not yet. */
internal fun anchorIndex(keys: List<String>, anchor: String?): Int? =
    anchor?.let { keys.indexOf(it) }?.takeIf { it >= 0 }

/** The last cards shown for a member, kept for the session so the gazette reopens as it was. */
internal object FeedCardsMemory {
    private var memberId: String? = null
    private var cards: List<FeedCard>? = null

    fun of(member: String): List<FeedCard>? = if (memberId == member) cards else null

    fun keep(member: String, list: List<FeedCard>) {
        memberId = member
        cards = list
    }
}
