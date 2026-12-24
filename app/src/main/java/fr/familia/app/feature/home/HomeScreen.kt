package fr.familia.app.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripArrival
import fr.familia.app.core.model.isToConfirm
import fr.familia.app.core.power.LocalBatterySaving
import fr.familia.app.core.text.frenchAt
import fr.familia.app.core.text.startingUpper
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.LocalSay
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.custody.CustodyChooserHost
import fr.familia.app.feature.custody.custodySource
import fr.familia.app.feature.custody.rememberCustody
import fr.familia.app.feature.discover.DiscoverModule
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedNavigation
import fr.familia.app.feature.feed.FeedOpenRequest
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.LocalFeedGlass
import fr.familia.app.feature.feed.LocalFeedNavigation
import fr.familia.app.feature.feed.rememberFeedState
import fr.familia.app.feature.firststeps.rememberFirstStepsLine
import fr.familia.app.feature.joinme.JoinMeHomeContent
import fr.familia.app.feature.joinme.rememberJoinMeHome
import fr.familia.app.feature.secrets.BouncingAnimals
import fr.familia.app.feature.secrets.ListenForShake
import fr.familia.app.feature.secrets.LocalSecretStage
import fr.familia.app.feature.secrets.SecretShow
import fr.familia.app.feature.secrets.SecretStage
import fr.familia.app.feature.secrets.SecretStageLayer
import fr.familia.app.feature.secrets.ShakeGate
import fr.familia.app.feature.secrets.ShakeOutcome
import fr.familia.app.feature.secrets.ShakeShowChoice
import fr.familia.app.feature.secrets.rainKind
import fr.familia.app.feature.secrets.rememberShakeOn
import fr.familia.app.feature.secrets.secretSongHold
import fr.familia.app.feature.tales.rememberTaleDayLine
import fr.familia.app.feature.trips.now.rememberNowTravelling
import fr.familia.app.feature.trips.now.rememberTripDeparture
import fr.familia.app.feature.yearago.MemoryAlbum
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map


/** Where each row of the home screen leads. Null: the row is not a link (its module is off). */
class HomeActions(
    val onOpenEvent: (String) -> Unit = {},
    /** An event of another family of mine (AUDIT-3): the app opens that family, then the event. */
    val onOpenEventIn: (familyId: String, eventId: String) -> Unit = { _, _ -> },
    val onOpenPlanning: () -> Unit = {},
    val onOpenWishes: ((memberId: String) -> Unit)? = null,
    val onOpenList: (String) -> Unit = {},
    val onOpenTrip: (String) -> Unit = {},
    /** « Valise » of the card of the day before a trip (récit 109). */
    val onOpenPacking: (String) -> Unit = {},
    val onOpenWord: (String, String) -> Unit = { _, _ -> },
    /** A photo of « Il y a N ans »: its album, opened on it (récit 36). */
    val onOpenAlbumPhoto: (MemoryAlbum, String) -> Unit = { _, _ -> },
    val onNewTrip: () -> Unit = {},
    /** « Tous les voyages »: set while the trips module is on; the card then always shows. */
    val onOpenTrips: (() -> Unit)? = null,
    val onOpenPoll: (String) -> Unit = {},
    /** « Modifier le sondage » from the « ⋯ » of its tile in the gazette (l'admin, 17/12). */
    val onModifyPoll: (String) -> Unit = {},
    /** « Tous les sondages » and « Nouveau sondage » of the block Sondages (BUG-1). */
    val onOpenPolls: () -> Unit = {},
    val onNewPoll: () -> Unit = {},
    /** A surprise of mine on its day, « C'est offert ? » (récit 113 with Cadeaux): set while surprises are on. */
    val onOpenSurprise: ((String) -> Unit)? = null,
    /** The Cadeaux tab, for several surprises to confirm at once. */
    val onOpenGifts: () -> Unit = {},
)

/** Connects the Accueil tab to its ViewModel; each module feeds its card only while it shows. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun HomeRoute(
    container: AppContainer?,
    currentMember: Member,
    actions: HomeActions,
    onOpenGoodNewsFeed: () -> Unit = {},
    onOpenGoodNews: (String) -> Unit = {},
    /** « Publier dans la gazette » (récit 117). */
    onPublishPost: () -> Unit = {},
    onEditPost: (String) -> Unit = {},
    onOpenWhoIsIt: (String) -> Unit = {},
    onOpenMonth: (YearMonth) -> Unit = {},
    onJoinMe: () -> Unit = {},
    /** A Bonne nouvelle linked to the challenge of a foyer (récit 35 bis). */
    onJoinChallenge: () -> Unit = {},
    /** « L'histoire sans fin » (récit 158): Publier turned into the story (tile, Ma journée). */
    onWriteTale: () -> Unit = {},
    /** Opens the module of « À découvrir » (AVIS-19). */
    onOpenDiscover: (DiscoverModule) -> Unit = {},
    /** Opens the recipe of the chip « Nouvelle recette ». */
    onOpenRecipe: (String) -> Unit = {},
    /** « Défis » (R1 bis), opened from the card of the challenge of the month. */
    onOpenChallenges: () -> Unit = {},
    /** « Notre année en famille », from 26/12 to 10/01: opens the year. */
    onOpenYear: (Int) -> Unit = {},
    /** My profile, where « Goûts et passions » is filled (« Mes premiers pas », récit 61). */
    onOpenMyProfile: () -> Unit = {},
    /** A member's page, from a card of the fil (« Lui souhaiter », récit 67). */
    onOpenMember: (String) -> Unit = {},
    /** An opened capsule, from its card of the fil (récit 71). */
    onOpenCapsule: (String) -> Unit = {},
    /** The Accueil on the photo of the theme (récit 113): its header and its scroll; null: as before. */
    photo: PhotoHome? = null,
) {
    val viewModel: HomeViewModel = viewModel(
        key = "home",
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    members = container?.memberRepository,
                    events = container?.eventRepository,
                    currentMemberId = currentMember.id,
                    rsvps = container?.rsvpRepository,
                    trips = container?.tripRepository,
                    polls = container?.pollRepository,
                    bring = container?.bringRepository,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Plusieurs familles (AUDIT-3): « Ma journée » also shows what waits in my other families.
    LaunchedEffect(container, currentMember.email) {
        viewModel.setOtherFamilies(loadHomeFamilies(container, currentMember))
    }
    val today = familyToday()
    val answerFailed by viewModel.answerFailed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val say = LocalSay.current
    LaunchedEffect(answerFailed) {
        if (answerFailed) {
            say(context.getString(R.string.home_r1_answer_failed))
            viewModel.answerFailureShown()
        }
    }
    // Le défi du mois (récit 35 ter): its line in « Ma journée » all the month; the old gauge is gone.
    val defiLine = fr.familia.app.feature.defis.rememberDefiDayLine(container, today)
    val hasChallenge = defiLine != null
    // « Rejoignez-moi » (récit 33): lost with the old Accueil (#397), back at the top (l'admin, 20/11).
    val joinMe = rememberJoinMeHome(container, currentMember)?.takeIf { it.hasShares }
    // No coups de main of Entraide any more (l'admin, 30/11): their data is gone, nothing is read.
    val shownState = state
    // La gazette is for everyone, with no switch (l'admin, 25/11): the old newsFeed switch goes in lot 2.
    val feed = rememberFeedState(container, currentMember)
    // The banner « Ma journée » (piste B, 29/11): folded by default, as the member left it until the
    // next day.
    val bannerPrefs = remember(context) { MyDayBannerPreferences(context.applicationContext) }
    var myDayOpen by remember(today) { mutableStateOf(bannerPrefs.isOpen(today)) }
    val setMyDay: (Boolean) -> Unit = { open ->
        myDayOpen = open
        bannerPrefs.setOpen(open, today)
    }
    // « La gazette » of Tout Familia brings the gazette back (récit 71).
    val feedAsked by FeedOpenRequest.asked.collectAsState()
    LaunchedEffect(feedAsked) {
        if (feedAsked) FeedOpenRequest.consume()
    }
    // A « rejoins-moi » unfolds the banner, where its places are (l'admin, 20/11): the member asked for it.
    val todayAsked by TodayOpenRequest.asked.collectAsState()
    LaunchedEffect(todayAsked) {
        if (todayAsked) {
            setMyDay(true)
            TodayOpenRequest.consume()
        }
    }
    val feedNavigation = remember(actions) {
        FeedNavigation(
            onOpenEvent = actions.onOpenEvent,
            onOpenMember = onOpenMember,
            onOpenGoodNews = onOpenGoodNews,
            onOpenPoll = actions.onOpenPoll,
            onModifyPoll = actions.onModifyPoll,
            onOpenTrip = actions.onOpenTrip,
            onOpenWord = actions.onOpenWord,
            onOpenRecipe = onOpenRecipe,
            onOpenAlbumPhoto = actions.onOpenAlbumPhoto,
            onOpenCapsule = onOpenCapsule,
            onOpenYear = onOpenYear,
            onOpenGiftList = actions.onOpenList,
            onEditPost = onEditPost,
            onOpenWhoIsIt = onOpenWhoIsIt,
            onShareDefi = onJoinChallenge,
            onOpenDefi = onOpenChallenges,
            onWriteTale = onWriteTale,
        )
    }
    // Secousse surprise and the secrets (récit 159 ter): one stage for the Accueil, the shake listened to
    // only while it is in front, the setting on and the battery not saving, never in « Voir comme ».
    val stage = remember { SecretStage() }
    val birthdayToday = (state as? HomeUiState.Ready)?.birthdays?.any { it.date == today } == true
    val shakeGate = remember { ShakeGate() }
    // What a shake plays, chosen by the admin principal (Administration › Surprises cachées).
    val shakeConfig = remember(container) { container?.appConfigRepository?.observeAppConfig()?.map { it.shakeShow }?.catch { emit(null) } ?: flowOf(null) }
    val shakeChoice = ShakeShowChoice.fromKey(shakeConfig.collectAsStateWithLifecycle(initialValue = null).value)
    // Read once in the background, so Santa Claus is ready before the first shake.
    if (shakeChoice == ShakeShowChoice.Santa) rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.secret_santa_unicorn))
    val tick = rememberTick()
    ListenForShake(enabled = rememberShakeOn() && !LocalBatterySaving.current && LocalViewAs.current.viewed == null) { now ->
        when (shakeGate.onShake(now)) {
            ShakeOutcome.Surprise -> {
                val show = when (shakeChoice) {
                    ShakeShowChoice.Santa -> SecretShow.Santa
                    ShakeShowChoice.Season -> SecretShow.Rain(rainKind(today, birthdayToday), BouncingAnimals.random(), now.toInt())
                }
                stage.replace(show)
                tick()
            }
            ShakeOutcome.Dizzy -> stage.replace(SecretShow.Dizzy)
            ShakeOutcome.Nothing -> Unit
        }
    }
    // La chanson cachée: a finger held 4 s on the 👋 of « Bonjour » plays the admin's song.
    val songHold = Modifier.secretSongHold(enabled = LocalViewAs.current.viewed == null, hand = { stage.hand?.zone(it) })
    Box(songHold.then(if (photo != null) Modifier.nestedScroll(photo.scroll.connection) else Modifier)) {
    CompositionLocalProvider(LocalSecretStage provides stage) {
    // My surprises, for « À répondre » on the photo: the one of the day waits for « C'est offert ».
    // « Je ne participe pas » is final: a surprise I left never asks me to confirm it (only the ones of
    // the day are checked, one small listener each).
    val mySurprisesFlow = remember(container, currentMember.id, actions.onOpenSurprise != null) {
        val repository = container?.surpriseRepository?.takeIf { actions.onOpenSurprise != null }
        repository?.observeMine(currentMember.id)?.let { mineFlow -> combine(mineFlow, currentDayFlow()) { mine, today -> mine to today } }?.flatMapLatest { (mine, today) ->
            val due = mine.filter { it.isToConfirm(today) }
            if (due.isEmpty()) {
                flowOf(mine)
            } else {
                combine(
                    due.map { surprise ->
                        repository.observeMemberRows(surprise.id)
                            .map { rows -> surprise.id.takeIf { rows.any { it.memberId == currentMember.id && it.declined } } }
                            // A refused read of one surprise (left, rules being published) leaves it shown.
                            .catch { emit(null) }
                    },
                ) { left -> mine.filter { it.id !in left.filterNotNull() } }
            }
        }?.catch { emit(emptyList()) } ?: flowOf(emptyList())
    }
    val mySurprises by mySurprisesFlow.collectAsState(initial = emptyList())
    // « Surprise de X : n idées à noter » (audit Cadeaux, point 8): before the day, the proposals I
    // have not rated yet, with the first name of the beneficiary.
    val toRateFlow = remember(container, currentMember.id, actions.onOpenSurprise != null) {
        val repository = container?.surpriseRepository?.takeIf { actions.onOpenSurprise != null }
        val family = container?.memberRepository?.observeFamily()
        if (repository == null || family == null) {
            flowOf(emptyList())
        } else {
            // The day moves on at midnight even with the Accueil open: a surprise of the day leaves « à noter ».
            currentDayFlow().flatMapLatest { today ->
                combine(
                    fr.familia.app.feature.gifts.surprise.observeSurprisesToRate(repository, container?.giftRepository, currentMember.id, today),
                    family,
                ) { rates, fam ->
                    rates.map { rate -> PhotoSurpriseToRate(rate.surpriseId, fam.members.firstOrNull { it.id == rate.beneficiaryId }?.firstName.orEmpty(), rate.count) }
                }
            }.catch { emit(emptyList()) }
        }
    }
    val surprisesToRate by toRateFlow.collectAsState(initial = emptyList())
    // « Je suis à… » (récit 135): a line of « Ma journée » for the member of the calendar of custody.
    val custody = rememberCustody(container)
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    val custodyLine = custody.config?.takeIf { it.memberId == currentMember.id && LocalViewAs.current.viewed == null }?.let {
        val where = custody.placeOn(today)
        MyDayLine(
            key = "custody",
            emoji = "📍",
            title = where?.let { w -> frenchAt(custody.nameOf(w.place)).startingUpper() } ?: stringResource(R.string.custody_unknown),
            detail = where?.let { w -> custodySource(w) },
            action = stringResource(R.string.custody_change),
            onAction = { choosingPlace = true },
        )
    }
    CustodyChooserHost(container, custody, choosingPlace, onClose = { choosingPlace = false })
    HomeR1bisScreen(
        custodyLine = custodyLine,
        mySurprises = mySurprises,
        surprisesToRate = surprisesToRate,
        myDayOpen = myDayOpen,
        onMyDay = setMyDay,
        // A touch on the line opens the page Défis (récit 35 ter).
        onOpenChallenge = if (hasChallenge) onOpenChallenges else null,
        defiLine = defiLine,
        feed = feed.let { f ->
            { banner, pill ->
                CompositionLocalProvider(LocalFeedNavigation provides feedNavigation) {
                    // « ＋ Publier » floats over the gazette (brief §3, récit 117); never in « Voir comme ».
                    val publish: (() -> Unit)? = if (f.context?.readOnly == false) onPublishPost else null
                    HomeGazette(f, photo?.header, banner, onPublish = publish, pinned = pill)
                }
            }
        },
        state = shownState,
        joinMe = joinMe?.let { shares ->
            {
                ClayCard(Modifier.fillMaxWidth()) {
                    ClayCardTitle(stringResource(R.string.joinme_title))
                    JoinMeHomeContent(shares.state, shares.stopFailed, shares.onStop)
                }
            }
        },
        // AUDIT-28 (18/12): « Mes premiers pas », the departure and the trip under way are lines of the
        // banner « À la une »; the gazette never showed their old cards. « Bilan de l'année » is gone:
        // the tile « Notre année » of the gazette tells the year (#998).
        taleLine = rememberTaleDayLine(container, currentMember, onWrite = onWriteTale),
        firstStepsLine = rememberFirstStepsLine(container, currentMember, onOpenTastes = onOpenMyProfile, onOpenGoodNews = onOpenGoodNewsFeed),
        travelLine = travelLine(
            rememberTripDeparture(container, currentMember),
            rememberNowTravelling(container, currentMember),
            onPacking = actions.onOpenPacking,
            onOpenTrip = actions.onOpenTrip,
        ),
        actions = actions,
        r1 = HomeR1bisActions(
            onAnswer = { id, status -> viewModel.answer(id, status) },
            onAnswerIn = { familyId, id, status -> viewModel.answer(id, status, familyId) },
        ),
    )
    }
    SecretStageLayer(stage, Modifier.matchParentSize())
    }
}

/**
 * The gazette under « Ma journée », with the photo (« Bonjour », the date, then the banner, prototype
 * v225, no title over the gazette) or without. One single call of [FeedList] either way: the photo
 * leaves the Accueil while a page drawing its own photo opens (a wish list, a member's page) and comes
 * back with it, and two calls were two gazettes, the second one starting at the top (retour du 01/12
 * sur une carte Envies).
 */
@Composable
internal fun HomeGazette(
    feed: FeedState,
    photoHeader: (@Composable (summary: (@Composable () -> Unit)?) -> Unit)?,
    banner: @Composable () -> Unit,
    onPublish: (() -> Unit)?,
    pinned: (@Composable (onTop: () -> Unit) -> Unit)?,
) {
    val top: @Composable () -> Unit = if (photoHeader != null) ({ photoHeader(banner) }) else banner
    // Secret 3 (récit 159 ter): the gazette pulled on past its very end, once everything is read,
    // wakes nobody: an animal asleep snores « Tu as tout lu ».
    val stage = LocalSecretStage.current
    val allRead = feed.cards != null && !feed.canLoadMore
    val pullPx = with(LocalDensity.current) { SNORE_PULL.toPx() }
    val pastEnd = remember(stage, allRead, pullPx) { if (stage != null && allRead) PastEndPull(pullPx) { stage.play(SecretShow.Snore) } else null }
    CompositionLocalProvider(LocalFeedGlass provides (photoHeader != null)) {
        Box(if (pastEnd != null) Modifier.nestedScroll(pastEnd) else Modifier) {
            FeedList(feed, top = top, onPublish = onPublish, pinned = pinned)
        }
    }
}

/** How far the gazette is pulled past its end, in one gesture, for the animal asleep. */
private val SNORE_PULL = 140.dp

/**
 * Adds up what a drag could not scroll at the bottom of the gazette (the list is at its end) and
 * calls [onReached] once past [thresholdPx]; nothing is taken from the scroll, the stretch stays.
 */
private class PastEndPull(private val thresholdPx: Float, private val onReached: () -> Unit) : NestedScrollConnection {
    private var pulled = 0f

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y >= 0f) return Offset.Zero
        pulled -= available.y
        if (pulled >= thresholdPx) {
            pulled = Float.NEGATIVE_INFINITY
            onReached()
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        pulled = 0f
        return Velocity.Zero
    }
}

/** The Accueil on the photo of [theme] (récit 113): [header] at its top, [scroll] for the photo to glide. */
class PhotoHome(
    val theme: FamiliaThemeId,
    val scroll: PhotoScroll,
    /** The greeting; with the gazette, given the banner « Ma journée » to show under it. */
    val header: @Composable (summary: (@Composable () -> Unit)?) -> Unit,
)

/**
 * Asks the Accueil to unfold the banner « Ma journée »: the notification « rejoins-moi »
 * (MainActivity), whose places are in it. Kept until the Accueil reads it.
 */
object TodayOpenRequest {
    private val state = kotlinx.coroutines.flow.MutableStateFlow(false)
    val asked: kotlinx.coroutines.flow.StateFlow<Boolean> = state

    fun ask() {
        state.value = true
    }

    fun consume() {
        state.value = false
    }
}

/** Fictional home screen for previews and screenshots. */
internal fun previewHome(): HomeUiState.Ready {
    val today = LocalDate.of(2026, 11, 21)
    fun member(id: String, name: String, birth: LocalDate?, profile: MemberProfile = MemberProfile.Adult) =
        Member(id, name, null, birth, "h1", profile, false, emptyList(), null)
    val camille = member("a", "Camille", LocalDate.of(1990, 11, 28))
    val noe = member("b", "Noé", LocalDate.of(2016, 12, 3), MemberProfile.ChildWithApp)
    fun event(id: String, title: String, date: LocalDate, time: LocalTime?, place: String? = null) =
        Event(id, title, date, time, place, null, EventTarget.ForFamily, "a", "Camille")
    val dinner = event("e1", "Repas chez Inès", today.plusDays(1), LocalTime.of(12, 30), "Clairval")
    val trip = Trip("t1", "Vacances à la mer", today.minusDays(2), today.plusDays(4), listOf("a", "b"), emptyList(), "a", "Camille")
    return HomeUiState.Ready(
        today = today,
        todos = listOf(
            HomeTodo.Answer(dinner),
        ),
        week = listOf(dinner, event("e2", "Goûter du mercredi", today.plusDays(4), null)),
        birthdays = listOf(Birthday(camille, LocalDate.of(2026, 11, 28), 36), Birthday(noe, LocalDate.of(2026, 12, 3), 10)),
        trips = listOf(HomeTrip(trip, "Camille et Noé", ongoing = true, TripArrival(Instant.parse("2026-11-19T15:10:00Z"), "a", "Camille"))),
        canCreateTrip = true,
    )
}

@FamiliaPreviews
@Composable
private fun HomeScreenPreview() {
    FamiliaTheme { Surface { HomeR1bisScreen(previewHome(), HomeActions(onOpenWishes = {}), HomeR1bisActions(), feed = { banner, _ -> banner() }) } }
}
