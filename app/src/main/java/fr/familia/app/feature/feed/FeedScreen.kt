package fr.familia.app.feature.feed

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.LocalPhotoRetry
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.SkeletonFeed
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.core.video.LocalVideoOpener
import fr.familia.app.core.video.VideoPlayerSheet
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.core.viewas.ViewAsContainer
import fr.familia.app.feature.feed.publish.PendingGazetteSend
import fr.familia.app.feature.feed.publish.WorkManagerGazetteSender
import fr.familia.app.feature.yearago.rememberYearAgoMemory
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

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
    /** The publications of this phone on their way (12/12), shown at the top of the gazette. */
    val sends: List<PendingGazetteSend> = emptyList(),
    val onRetrySend: (String) -> Unit = {},
    val onAbandonSend: (String) -> Unit = {},
    /** What did not load among the sources (GAZ-04). */
    val failure: FeedFailure = FeedFailure.None,
    /** The family could not be read: the error takes the place of the skeleton (GAZ-04). */
    val familyFailed: Boolean = false,
    /** « Réessayer » of the error and of the band; null where it cannot (previews, tests). */
    val onRetry: (() -> Unit)? = null,
)

/** The brown of « ＋ Publier » (brief §3: « brun très foncé, texte clair »). */
private val PublishBrown = Fam.Ink

/** The cream glass of « Voir plus ancien » and of the refresh circle, readable on the photo. */
private val GlassCream = Fam.PhotoCream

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
    // Out of the screen (AUDIT-5): the sources stay open while the member goes to a page and back.
    val viewModel: FeedViewModel = viewModel(
        key = "gazette-${me.id}",
        factory = viewModelFactory {
            initializer {
                FeedViewModel(
                    memberId = me.id,
                    families = container?.memberRepository?.observeFamily() ?: flowOf(null),
                    days = currentDayFlow(),
                    firstDay = familyToday(),
                    sourcesOf = { inputs -> feedSources(container, inputs.me, inputs.family, inputs.today, inputs.yearAgo, inputs.reviewYear) },
                    saved = createSavedStateHandle(),
                    threads = container?.gazetteThreadRepository,
                )
            }
        },
    )
    val today by viewModel.today.collectAsStateWithLifecycle()
    val yearAgo = rememberYearAgoMemory(container, me)
    // « Notre année » (récit 154): the year whose tile may show, from its 31/12 to the 10/01.
    val tileYear = yearTileYear(today)
    SideEffect { viewModel.show(me, yearAgo, tileYear) }
    val family by viewModel.family.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val canLoadMore by viewModel.canLoadMore.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val refreshCount by viewModel.refreshes.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    val familyFailed by viewModel.familyFailed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = remember(context) { FeedPreferences(context.applicationContext) }
    var seenAt by remember(me.id) { mutableStateOf(prefs.seenAt(me.id)) }
    // Read only in « Voir comme » (récit 67).
    val readOnly = LocalViewAs.current.viewed != null
    // The publications sent in the background (12/12): none in « Voir comme », nor without Firebase.
    val sender = remember(container, readOnly) {
        container?.photoStorage?.takeIf { container !is ViewAsContainer && !readOnly }?.let { WorkManagerGazetteSender(context.applicationContext) }
    }
    val sends by remember(sender) { sender?.pending() ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(emptyList())
    val sendScope = rememberCoroutineScope()
    return FeedState(
        cards = cards,
        context = family?.let { FeedContext(me, it, today, readOnly) },
        unseen = cards?.let { unseenCount(it, seenAt, me.id) } ?: 0,
        canLoadMore = canLoadMore,
        social = remember(container, me, readOnly, viewModel) {
            viewModel.sharedThreads?.let { FeedSocialEnv(it, container?.gazetteCommentRepository, me, readOnly, container) }
        },
        onMore = viewModel::more,
        onRefresh = viewModel::refresh,
        refreshing = refreshing,
        refreshCount = refreshCount,
        sends = sends,
        onRetrySend = { id -> sender?.let { sendScope.launch { runCatching { it.retry(id) } } } },
        onAbandonSend = { id -> sender?.let { sendScope.launch { runCatching { it.abandon(id) } } } },
        failure = failure,
        familyFailed = familyFailed,
        onRetry = viewModel::retry,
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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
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
    if (context == null && state.familyFailed) {
        // The family could not be read (GAZ-04): say so, never a skeleton that waits forever.
        ErrorState(onRetry = { state.onRetry?.invoke() }, modifier = modifier, title = stringResource(R.string.feed_error_title))
        return
    }
    if (cards == null || context == null) {
        SkeletonFeed(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp))
        return
    }
    val todayLabel = stringResource(R.string.feed_day_today)
    val yesterdayLabel = stringResource(R.string.feed_day_yesterday)
    // The card opened by its counter of comments (brief §4), over the gazette; kept by its key.
    var detailKey by rememberSaveable(key = "gazette-detail") { mutableStateOf<String?>(null) }
    val detail = detailKey?.let { key -> cards.firstOrNull { it.key == key } }
    // The video or the story open, the whole screen: kept here and not in its tile, that may be out of
    // the screen once the phone is turned.
    var videoPath by rememberSaveable(key = "gazette-video") { mutableStateOf<String?>(null) }
    var storyKey by rememberSaveable(key = "gazette-story") { mutableStateOf<String?>(null) }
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
    val itemKeys = feedItemKeys(top != null, cards, state.canLoadMore, hasSends = state.sends.isNotEmpty(), failure = state.failure)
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
    // The card that grows into its detail (maquette « tablette et carte », partie 2).
    val reduced = rememberReducedMotion()
    val opening by rememberUpdatedState(detailKey != null)
    videoPath?.let { path -> VideoPlayerSheet(path, onClose = { videoPath = null }) }
    (storyKey?.let { key -> cards.firstOrNull { it.key == key } } as? StoryFeedCard)
        ?.Viewer(context, state.social, onClose = { storyKey = null })
    CompositionLocalProvider(
        LocalVideoOpener provides { videoPath = it },
        LocalStoryOpener provides { storyKey = it },
    ) {
    SharedTransitionLayout(modifier.fillMaxSize().nestedScroll(fab.connection)) {
    val shared = this
    Box(Modifier.fillMaxSize()) {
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
    // A tap on nothing in particular lets go of the focus: an empty comment field then closes (l'admin, 06/12).
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
        // Room under the last card for « ＋ Publier ».
        contentPadding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 4.dp, bottom = if (onPublish != null) FamiliaFabDefaults.ListBottomSpace else 24.dp),
        // 8 dp between two actualités of a day (PRODUIT-127); the day titles keep their 12 dp.
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        top?.let { item(key = FEED_TOP_KEY) { it() } }
        if (state.sends.isNotEmpty()) {
            item(key = FEED_SENDS_KEY) { FeedSends(state.sends, state.onRetrySend, state.onAbandonSend) }
        }
        if (cards.isEmpty() && state.failure != FeedFailure.None) {
            // Nothing came because the sources failed (GAZ-04): never « Rien de nouveau ».
            item(key = FEED_ERROR_KEY) {
                ErrorState(
                    onRetry = { state.onRetry?.invoke() },
                    inCard = true,
                    title = stringResource(R.string.feed_error_title),
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else if (state.failure != FeedFailure.None) {
            item(key = FEED_PARTIAL_KEY) { FeedPartialBand(onRetry = { state.onRetry?.invoke() }) }
        } else if (cards.isEmpty()) {
            item(key = FEED_EMPTY_KEY) {
                Text(
                    stringResource(R.string.feed_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (LocalFeedGlass.current) fr.familia.app.core.theme.PhotoSectionText else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
                onPublish?.let { FamButton(stringResource(R.string.feed_empty_publish), it, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary) }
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
                    if (openDetail != null && !reduced) {
                        GrowingCard(card.key, detailKey != card.key, shared, { opening }) { card.Content(context) }
                    } else {
                        card.Content(context)
                    }
                }
            }
        }
        if (state.canLoadMore) {
            item(key = FEED_MORE_KEY) {
                // A button of cream glass, dark brown text (prototype), readable on the photo.
                FamButton(stringResource(R.string.feed_more), onClick = state.onMore, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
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
    // The last detail shown, still drawn while it closes (detailKey is already null then).
    val kept = remember { arrayOfNulls<FeedCard>(1) }
    if (detail != null) kept[0] = detail
    val open = detail?.social != null && state.social != null
    AnimatedVisibility(open, enter = fadeIn(tween(CARD_OPEN_MILLIS)), exit = fadeOut(tween(CARD_CLOSE_MILLIS))) {
        // The gazette behind darkens by 8 % while the card grows.
        Box(Modifier.fillMaxSize().background(Fam.PhotoShade.copy(alpha = 0.08f)))
    }
    AnimatedVisibility(
        open,
        enter = if (reduced) detailEnter(true) else EnterTransition.None,
        exit = if (reduced) detailExit(true) else ExitTransition.None,
    ) {
        val card = detail ?: kept[0]
        val social = card?.social
        if (card != null && social != null && state.social != null) {
            val growing = if (reduced) null else FeedShared(shared, this, card.key) { opening }
            CompositionLocalProvider(LocalFeedShared provides growing) {
                FeedCardDetail(
                    card,
                    social,
                    context,
                    state.social,
                    onClose = { detailKey = null },
                    modifier = Modifier.feedSharedCard(growing, detail = true),
                    shown = open,
                )
            }
        }
    }
    }
    }
    }
}

/**
 * A card of the list that can grow into its detail: hidden while its detail is open, its place kept
 * so that the gazette does not move under the detail, and found again when it closes.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GrowingCard(
    key: String,
    visible: Boolean,
    scope: SharedTransitionScope,
    opening: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    var kept by remember { mutableIntStateOf(0) }
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (visible) Modifier.onSizeChanged { kept = it.height } else Modifier.height(with(density) { kept.toDp() })),
    ) {
        AnimatedVisibility(visible, enter = EnterTransition.None, exit = ExitTransition.None) {
            val growing = FeedShared(scope, this, key, opening)
            CompositionLocalProvider(LocalFeedShared provides growing) {
                Box(Modifier.feedSharedCard(growing, detail = false)) { content() }
            }
        }
    }
}

private const val FEED_TOP_KEY = "top"
private const val FEED_SENDS_KEY = "sends"
private const val FEED_EMPTY_KEY = "empty"
private const val FEED_ERROR_KEY = "error"
private const val FEED_PARTIAL_KEY = "partial"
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
internal fun feedItemKeys(
    hasTop: Boolean,
    cards: List<FeedCard>,
    canLoadMore: Boolean,
    hasSends: Boolean = false,
    failure: FeedFailure = FeedFailure.None,
): List<String> = buildList {
    if (hasTop) add(FEED_TOP_KEY)
    if (hasSends) add(FEED_SENDS_KEY)
    when {
        failure != FeedFailure.None && cards.isEmpty() -> add(FEED_ERROR_KEY)
        failure != FeedFailure.None -> add(FEED_PARTIAL_KEY)
        cards.isEmpty() -> add(FEED_EMPTY_KEY)
    }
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
