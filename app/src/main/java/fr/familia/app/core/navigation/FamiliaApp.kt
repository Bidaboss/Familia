package fr.familia.app.core.navigation

import androidx.compose.ui.draw.alpha
import fr.familia.app.core.mention.LocalMentionFamily
import fr.familia.app.core.mention.LocalOpenMember
import fr.familia.app.core.power.LocalBatterySaving
import fr.familia.app.core.power.watchBatterySaving
import fr.familia.app.core.welcome.OliveMascot
import fr.familia.app.core.welcome.LocalMascotFruits
import fr.familia.app.core.welcome.welcomeFruits
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import fr.familia.app.core.data.OfflineDocuments
import fr.familia.app.core.data.VersionTarget
import fr.familia.app.core.data.reportEverywhere
import fr.familia.app.core.family.otherFamiliesOf
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import fr.familia.app.feature.families.rememberFamilySwitch
import fr.familia.app.feature.all.AllFamiliaSheet
import fr.familia.app.feature.all.AllFamiliaVeil
import androidx.compose.ui.unit.coerceAtLeast
import fr.familia.app.feature.all.AllModule
import fr.familia.app.feature.all.ModuleSpec
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.ui.platform.LocalDensity
import fr.familia.app.core.ui.ReadingColumn
import fr.familia.app.core.ui.TABLET_WIDTH_DP
import fr.familia.app.core.ui.FamiliaPicto
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.widthFor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import fr.familia.app.BuildConfig
import fr.familia.app.R
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.core.whatsnew.WhatsNewDestination
import fr.familia.app.core.crash.CrashCatcher
import fr.familia.app.core.crash.PendingCrashStore
import fr.familia.app.core.crash.crashScreenName
import fr.familia.app.core.crash.sendPendingCrashes
import fr.familia.app.feature.announcements.AnnouncementDestination
import fr.familia.app.feature.crashes.CrashesDestination
import fr.familia.app.core.whatsnew.WhatsNew
import fr.familia.app.core.whatsnew.WhatsNewHost
import fr.familia.app.core.whatsnew.WhatsNewRoute
import fr.familia.app.core.whatsnew.WhatsNewTarget
import fr.familia.app.feature.update.LocalUpdateOffer
import fr.familia.app.feature.update.updateChanges
import fr.familia.app.feature.update.updateRequired
import fr.familia.app.feature.update.UpdateRequiredScreen
import fr.familia.app.feature.update.UpdateReadyBanner
import fr.familia.app.feature.update.UpdateStep
import fr.familia.app.feature.update.UpdatePreferences
import fr.familia.app.feature.update.UpdateSheet
import fr.familia.app.feature.update.shouldShowUpdateSheet
import fr.familia.app.feature.update.availableUpdate
import fr.familia.app.feature.update.InAppUpdateDialogs
import fr.familia.app.feature.update.LocalInAppUpdater
import fr.familia.app.feature.update.rememberInAppUpdater
import fr.familia.app.feature.update.SilentUpdate
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.memberInitials
import fr.familia.app.core.model.UsageScreen
import fr.familia.app.core.usage.ReadMeter
import fr.familia.app.core.ui.LocalIsOwner
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.theme.LocalClayColors
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import fr.familia.app.core.ui.Confirmation
import fr.familia.app.core.ui.LocalSay
import fr.familia.app.core.ui.LocalSnackbarHost
import fr.familia.app.core.ui.showConfirmation
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import fr.familia.app.feature.capsules.CapsuleDetailDestination
import fr.familia.app.feature.capsules.CapsulesDestination
import fr.familia.app.feature.genealogy.GenealogyDestination
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.HelpRoute
import fr.familia.app.feature.feed.FeedOpenRequest
import fr.familia.app.feature.feed.FeedDetailOpen
import fr.familia.app.feature.feed.publish.LocalAddGrimaces
import fr.familia.app.feature.feed.publish.PostEditSheet
import fr.familia.app.core.grimace.AndroidGrimaceStudio
import fr.familia.app.feature.help.LocalOpenHelp
import fr.familia.app.feature.help.ScreenHelp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.wishesListId
import fr.familia.app.core.ui.LocalMemberInitials
import fr.familia.app.core.ui.LocalMemberPhotos
import fr.familia.app.core.ui.OfflineBanner
import fr.familia.app.core.ui.rememberMemberPhotos
import fr.familia.app.feature.planning.LocalOpenPlanningOn
import fr.familia.app.feature.settings.appearance.AppIconSwitcher
import fr.familia.app.feature.gifts.share.SharedWish
import fr.familia.app.feature.gifts.share.ShareEntry
import fr.familia.app.feature.gifts.share.ShareTargetSwitch
import fr.familia.app.feature.feedback.FeedbackFormDestination
import fr.familia.app.feature.feedback.FeedbackListDestination
import fr.familia.app.feature.feedback.MyFeedbackDestination
import fr.familia.app.core.model.FeedbackOrigin
import fr.familia.app.feature.albums.AlbumsDestination
import fr.familia.app.feature.settings.appearance.AppearanceScreen
import fr.familia.app.core.welcome.OpeningStyle
import fr.familia.app.core.welcome.WelcomeHost
import fr.familia.app.core.welcome.WelcomePreferences
import fr.familia.app.feature.settings.appearance.ThemePreferences
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.themeBackground
import fr.familia.app.core.theme.LocalPhotoHaze
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.LocalPhotoExtent
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.feature.home.PhotoHome
import fr.familia.app.feature.home.PhotoHomeHeader
import fr.familia.app.core.theme.LocalClayStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import fr.familia.app.feature.discover.Discover
import fr.familia.app.feature.discover.LocalDiscoverOrder
import fr.familia.app.feature.polls.canAskPoll
import fr.familia.app.core.share.shareApp
import fr.familia.app.feature.onboarding.OnboardingPreferences
import fr.familia.app.feature.onboarding.OnboardingRoute
import fr.familia.app.core.notifications.registerInEveryFamily
import fr.familia.app.feature.home.homeGraph
import fr.familia.app.feature.planning.planningGraph
import fr.familia.app.feature.polls.pollsGraph
import fr.familia.app.feature.joinme.joinMeGraph
import fr.familia.app.feature.events.eventsGraph
import fr.familia.app.feature.albums.albumsGraph
import fr.familia.app.feature.defis.defisGraph
import fr.familia.app.feature.recipes.recipesGraph
import fr.familia.app.feature.capsules.capsulesGraph
import fr.familia.app.feature.whoisit.whoIsItGraph
import fr.familia.app.feature.genealogy.genealogyGraph
import fr.familia.app.feature.goodnews.goodNewsGraph
import fr.familia.app.feature.members.membersGraph
import fr.familia.app.feature.members.admin.administrationGraph
import fr.familia.app.feature.feedback.feedbackGraph
import fr.familia.app.feature.settings.settingsGraph
import fr.familia.app.feature.gifts.giftsGraph
import fr.familia.app.feature.events.answerableMembers
import fr.familia.app.feature.month.MonthSlideshowDestination
import fr.familia.app.feature.month.slideshowMonthOf
import fr.familia.app.feature.recipes.RecipesDestination
import fr.familia.app.feature.trips.TripDetailDestination
import fr.familia.app.feature.trips.map.MapJournal
import fr.familia.app.feature.trips.tripsGraph
import fr.familia.app.feature.trips.TripsDestination
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import fr.familia.app.feature.whoisit.WhoIsItDestination
import fr.familia.app.feature.tales.TalesDestination
import fr.familia.app.feature.tales.talesGraph
import java.time.LocalDate


/** Root of the UI: bottom navigation bar plus the single NavHost of the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamiliaApp(
    container: AppContainer?,
    currentMember: Member,
    isOffline: Boolean = false,
    /** The event of a tapped notification, to open once. */
    openEventId: String? = null,
    onEventOpened: () -> Unit = {},
    /** The « coup de main » of a tapped notification, to open once. */
    openHelpRequestId: String? = null,
    onHelpRequestOpened: () -> Unit = {},
    /** The gift list of a tapped notification, to open once (V2). */
    openListId: String? = null,
    onListOpened: () -> Unit = {},
    /** The good news of a tapped notification, to open once. */
    openGoodNewsId: String? = null,
    onGoodNewsOpened: () -> Unit = {},
    /** The trip of a tapped « bien arrivé » notification, to open once (V3). */
    openTripId: String? = null,
    onTripOpened: () -> Unit = {},
    /** The question of the week of a tapped notification, to open once (récit 37). */
    openWeeklyQuestionId: String? = null,
    onWeeklyQuestionOpened: () -> Unit = {},
    openSouvenir: Boolean = false,
    onSouvenirOpened: () -> Unit = {},
    /** The poll of a tapped notification, to open. */
    openPollId: String? = null,
    onPollOpened: () -> Unit = {},
    /** Plusieurs familles (récit 145): a recipe of the family just opened, to open. */
    openRecipeId: String? = null,
    onRecipeOpened: () -> Unit = {},
    openJoinMe: Boolean = false,
    onJoinMeOpened: () -> Unit = {},
    /** The time capsule of a tapped notification, to open (récit 39). */
    openCapsuleId: String? = null,
    onCapsuleOpened: () -> Unit = {},
    /** « La semaine de la famille » of a tapped notification, to open (récit 36). */
    /** The Sunday (AAAA-MM-JJ) of the recap notice that was touched, or null. */
    openRecap: String? = null,
    onRecapOpened: () -> Unit = {},
    /** « Une idée ? Un souci ? » of a tapped notification: "list" (Retours) or "mine" (récit 6 sexies). */
    openFeedback: String? = null,
    onFeedbackOpened: () -> Unit = {},
    /** The summary of the new bons plans was touched: the gazette, where their cards are (Entraide is gone, récit 129 bis). */
    openGoodDeals: Boolean = false,
    onGoodDealsOpened: () -> Unit = {},
    /** A thing to lend whose ask, answer or reminder was touched (récit 51). */
    openLendItemId: String? = null,
    onLendItemOpened: () -> Unit = {},
    /** A message of the admin principal whose notification was touched (récit 69). */
    openAnnouncementId: String? = null,
    onAnnouncementOpened: () -> Unit = {},
    /** A comment or a mention of the gazette was touched: the Accueil, on the gazette (its card opens there). */
    openGazette: Boolean = false,
    onGazetteOpened: () -> Unit = {},
    /** A link shared from another app, to add to « Mes envies » once (récit 8 bis). */
    sharedWish: SharedWish? = null,
    onSharedWishOpened: () -> Unit = {},
    /** Photos shared from the gallery or another app (récit 146): « Publier » opens with them, once. */
    sharedPhotos: List<String>? = null,
    /** A video shared from the gallery (AUDIT-4): « Publier » opens with it, once, like [sharedPhotos]. */
    sharedVideos: List<String>? = null,
    onSharedPhotosOpened: () -> Unit = {},
    /** The member of a shared birthday link (récit 31): their page opens once. */
    openMemberId: String? = null,
    onMemberOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    // Each time the app opens, this phone is (re)registered for the notifications of this member, in
    // each of their families (F9, 21/12); never in « Voir comme », where the phone stays the admin's.
    val viewingAs = LocalViewAs.current.viewed != null
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(currentMember.id, viewingAs) {
        if (viewingAs) return@LaunchedEffect
        // The documents of the trips soon or under way, copied on Wi-Fi to open without network (récit 137).
        if (container != null) OfflineDocuments.schedule(appContext, currentMember.id)
        // Offline or no Play services: the next opening tries again (each family by itself).
        if (container != null) registerInEveryFamily(container, currentMember)
    }
    // First launch on this phone: the tutorial comes first, and asks for the notifications on its
    // last screen (spec « tuto et aide », récit 25).
    val context = LocalContext.current
    val onboarding = remember(context) { OnboardingPreferences(context.applicationContext) }
    val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
    var chosenTheme by remember { mutableStateOf(themePrefs.theme) }
    var highContrast by remember { mutableStateOf(themePrefs.highContrast) }
    var photoExtent by remember { mutableStateOf(themePrefs.photoExtent) }
    var chosenTitleFont by remember { mutableStateOf(themePrefs.titleFont) }
    var chosenBodyFont by remember { mutableStateOf(themePrefs.bodyFont) }
    val iconSwitcher = remember(context) { AppIconSwitcher(context.applicationContext) }
    var showOnboarding by rememberSaveable { mutableStateOf(!onboarding.seen) }
    // The welcome plays at each opening while « Longue » is chosen in Apparence, the default
    // (l'admin, 17/11), before the tutorial and before « Quoi de neuf ? »; never in « Voir comme ».
    val welcome = remember(context) { WelcomePreferences(context.applicationContext) }
    var openingStyle by remember { mutableStateOf(welcome.style) }
    // Never again on a restart for another family: only a real opening plays it (retour d'essai, 07/12).
    var showWelcome by rememberSaveable {
        mutableStateOf(fr.familia.app.core.family.playsWelcome(welcome.style == OpeningStyle.Long, fr.familia.app.core.family.FamilyRestartStart.consume()))
    }
    if (showWelcome && !viewingAs) {
        val welcomeFamily = remember(container) { container?.memberRepository?.observeFamily() }
        // The profile photos already on the phone go in the fruits; the others keep their letters.
        val welcomePhotos by rememberMemberPhotos(container?.memberPhotoRepository)
        WelcomeHost(
            family = welcomeFamily,
            me = currentMember,
            onPlayed = { welcome.seen = true },
            onDone = { showWelcome = false },
            photos = welcomePhotos,
        )
        return
    }
    // « Quoi de neuf ? » stays away on a new install: the tutorial shows everything (récit 6 septies).
    val freshInstall = rememberSaveable { !onboarding.seen }
    if (showOnboarding) {
        // The 4th screen mentions answering for one's children only to those who have some.
        val familyFlow = remember(container) { container?.memberRepository?.observeFamily() ?: flowOf(null) }
        val family by familyFlow.collectAsStateWithLifecycle(initialValue = null)
        val answersForChildren = family?.let { answerableMembers(currentMember, it).size > 1 } ?: false
        OnboardingRoute(
            answersForChildren = answersForChildren,
            gifts = true,
            // Its page already tells « ＋ Publier », then « 📊 Sondage » (récit 129 bis).
            helpRequests = true,
            // Switched on for the family, not just seen by the admin principal: only then is time counted.
            usage = true,
        ) {
            onboarding.markSeen()
            showOnboarding = false
        }
        return
    }
    LaunchedEffect(openEventId) {
        if (openEventId != null) {
            navController.navigate(EventDetailDestination(openEventId))
            onEventOpened()
        }
    }

    // Lot 10: a newer version in config/app is offered above the tabs. The check runs each time the
    // app comes back on screen, even if it stayed open in the background: collection stops in the
    // background and starts again, with a fresh read, when the app is shown. "Plus tard" lasts
    // until then.
    val configs = remember(container) {
        container?.appConfigRepository?.observeAppConfig()
            ?.catch { /* Offline or no config yet: nothing to offer, every flag off. */ }
            ?: flowOf(null)
    }
    val appConfig by configs.collectAsStateWithLifecycle(initialValue = null)
    val update = appConfig?.let { availableUpdate(it, BuildConfig.VERSION_CODE, BuildConfig.FAMILY_RELEASE) }
    val updater = rememberInAppUpdater()
    // Mise à jour silencieuse (CADRAGE-1, 20/12): Android 12+, permission given, on Wi-Fi (mobile data
    // after 3 days without Wi-Fi). The APK
    // downloads without a word and installs a few minutes after the member left the app.
    val silentRefused by remember(appContext) { SilentUpdate.refusedVersion(appContext) }.collectAsState()
    val silentUpdate = SilentUpdate.applies(appContext, update, silentRefused)
    // Decided once per version: downloading silently now (Wi-Fi, or mobile data after 3 days without
    // Wi-Fi), nothing is announced; otherwise the pop-up, as before.
    val silentNow = remember(update?.versionCode, silentUpdate) {
        silentUpdate && update != null && SilentUpdate.mayDownload(appContext, update.versionCode)
    }
    LaunchedEffect(appContext) { withContext(Dispatchers.IO) { SilentUpdate.cleanUp(appContext) } }
    // REG-101: the app restarted by itself after a silent update; the member is told why.
    LaunchedEffect(appContext) {
        if (withContext(Dispatchers.IO) { SilentUpdate.justUpdated(appContext) }) {
            // The message area of the app comes with the tabs, just after this.
            withTimeoutOrNull(30_000L) { while (!AppMessages.ready) delay(300L) }
            AppMessages.say(
                appContext.getString(R.string.silent_update_done),
                appContext.getString(R.string.silent_update_whats_new),
            ) { navController.navigate(WhatsNewDestination) { launchSingleTop = true } }
        }
    }
    LaunchedEffect(silentUpdate, update?.versionCode) {
        if (silentUpdate && update != null) updater.prepareSilently(update) else updater.leaveSilent()
    }
    LifecycleStartEffect(silentUpdate, update?.versionCode) {
        // Back in the app: nothing installs under the member's fingers; on Wi-Fi now, the download starts.
        SilentUpdate.cancelInstall(appContext)
        if (silentUpdate && update != null) updater.prepareSilently(update)
        onStopOrDispose {
            val ready = updater.step as? UpdateStep.Downloaded
            if (silentUpdate && updater.silent && ready != null) {
                SilentUpdate.scheduleInstall(appContext, ready.file, ready.update.versionCode)
            }
        }
    }
    // The family is read live, for the dialog of an update.
    val liveFamilyFlow = remember(container) {
        container?.memberRepository?.observeFamily()?.catch { emit(Family(emptyList(), emptyList())) } ?: flowOf(null)
    }
    val liveFamily by liveFamilyFlow.collectAsStateWithLifecycle(initialValue = null)
    // While the update downloads, the family turns around the tree (DESIGN, 18/11).
    InAppUpdateDialogs(updater, update, liveFamily, currentMember, container?.memberPhotoRepository)
    // Maquette mise-a-jour v2 (D): only when the admin ticked « Mise à jour obligatoire » at the
    // publication, a version below the minimum shows nothing else. Never without that minimum.
    if (updateRequired(appConfig, BuildConfig.VERSION_CODE)) {
        val required = appConfig
        UpdateRequiredScreen(
            installedVersionName = BuildConfig.VERSION_NAME,
            minVersionName = required?.minVersionName?.takeIf { it.isNotBlank() } ?: required?.minVersionCode.toString(),
            onUpdate = { update?.let(updater::start) },
        )
        return
    }
    // The owner of the family (admin principal), for what only they may do.
    val isOwner = liveFamily?.ownerId?.let { it == currentMember.id } == true
    WhatsNewHost(
        appConfig, currentMember, BuildConfig.VERSION_CODE.toLong(), freshInstall,
        owner = liveFamily?.let { isOwner }, onOpen = navController::openWhatsNew,
    )

    // « Partager » to Familia (récits 8 bis and 50): « Ajouter à mes envies » in the share menu
    // while someone is signed in, and a shared link opens a new wish.
    val shareSwitch = remember(context) { ShareTargetSwitch(context.applicationContext) }
    LaunchedEffect(shareSwitch) { shareSwitch.set(ShareEntry.AddToWishes) }
    LaunchedEffect(sharedWish) {
        if (sharedWish != null) {
            navController.navigate(
                GiftItemEditDestination(
                    wishesListId(currentMember.id),
                    sharedUrl = sharedWish.url,
                    sharedTitle = sharedWish.title,
                    fromShare = true,
                ),
            )
            onSharedWishOpened()
        }
    }

    // The Accueil (récit 29) is the first tab and the start screen.
    val startTab = TopLevelDestination.START

    // The Planning is a page since DESIGN-55 (récit 82): the bar holds the others, « Tout Familia » at its center.
    val tabs = TopLevelDestination.TABS
    // A list or a trip of a tapped notification.
    LaunchedEffect(openListId) {
        if (openListId != null) {
            navController.navigate(GiftListDestination(openListId))
            onListOpened()
        }
    }
    LaunchedEffect(openTripId) {
        if (openTripId != null) {
            val guest = fr.familia.app.feature.trips.guest.guestTripOf(openTripId)
            val trace = fr.familia.app.feature.trips.trace.traceLinkOf(openTripId)
            when {
                guest != null -> navController.navigate(guest)
                // Récit 151: « Voir le tracé » opens the trip, then « Mon tracé » over it (Retour goes to the trip).
                trace != null -> {
                    navController.navigate(TripDetailDestination(trace.tripId))
                    navController.navigate(trace) { launchSingleTop = true }
                }
                else -> navController.navigate(TripDetailDestination(openTripId))
            }
            onTripOpened()
        }
    }
    // Entraide is gone (30/11): an old notice of a coup de main opens the Accueil.
    LaunchedEffect(openHelpRequestId) {
        if (openHelpRequestId != null) {
            navController.navigateToTab(TopLevelDestination.Home)
            onHelpRequestOpened()
        }
    }
    // Same for a good news (PRD, récit 32).
    LaunchedEffect(openGoodNewsId) {
        if (openGoodNewsId != null) {
            navController.navigate(GoodNewsDetailDestination(openGoodNewsId))
            onGoodNewsOpened()
        }
    }
    // And for the question of the week (récit 37).
    LaunchedEffect(openSouvenir) {
        if (openSouvenir) {
            navController.navigate(MemberProfileDestination(currentMember.id))
            onSouvenirOpened()
        }
    }
    // The question of the week is gone (l'admin, 30/11): an old notice opens the Accueil.
    LaunchedEffect(openWeeklyQuestionId) {
        if (openWeeklyQuestionId != null) {
            navController.navigateToTab(TopLevelDestination.Home)
            onWeeklyQuestionOpened()
        }
    }

    // And for a poll (récits 2 bis et 2 ter).
    LaunchedEffect(openMemberId) {
        if (openMemberId != null) {
            navController.navigate(MemberProfileDestination(openMemberId))
            onMemberOpened()
        }
    }
    LaunchedEffect(openPollId) {
        if (openPollId != null) {
            navController.navigate(PollDetailDestination(openPollId))
            onPollOpened()
        }
    }
    LaunchedEffect(openRecipeId) {
        if (openRecipeId != null) {
            navController.navigate(fr.familia.app.feature.recipes.RecipeDetailDestination(openRecipeId))
            onRecipeOpened()
        }
    }

    // And for a « Rejoignez-moi » (récit 33): its card is on the Accueil.
    LaunchedEffect(openJoinMe) {
        if (openJoinMe) {
            navController.navigateToTab(TopLevelDestination.Home)
            onJoinMeOpened()
        }
    }

    // And for a time capsule that opened today (récit 39).
    LaunchedEffect(openCapsuleId) {
        if (openCapsuleId != null) {
            navController.navigate(CapsuleDetailDestination(openCapsuleId))
            onCapsuleOpened()
        }
    }

    // And for « La semaine de la famille » (récit 36). The notice of the last Sunday of the month,
    // with the slideshow on, opens the slideshow of that month instead (récit 42), whenever touched.
    LaunchedEffect(openRecap) {
        if (openRecap != null) {
            val month = slideshowMonthOf(openRecap)
            if (month != null) {
                navController.navigate(MonthSlideshowDestination(month.year, month.monthValue)) { launchSingleTop = true }
            } else {
                navController.navigate(RecapDestination) { launchSingleTop = true }
            }
            onRecapOpened()
        }
    }

    // And for an idea or a problem: Retours for the admin principal, « Mes demandes » for its author.
    // « Plantages » (récit 6 sexies, rév. 220): the screen on display goes with a crash report, by
    // the name of its destination only (never an id), and the crashes kept on the phone leave now.
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { CrashCatcher.screen = crashScreenName(it.destination.route) }
    }
    // The journal of the map of a trip (retour du 01/12) goes to « Plantages » for the admin only.
    SideEffect { MapJournal.enabled = currentMember.isAdmin }
    // « Versions de l'appli » (l'admin, 20/12): the family's app tells which version it runs, once a
    // launch, in every family of the member (lead test, 20/12). A test APK never does, it is not the
    // family's app.
    LaunchedEffect(container, currentMember.id) {
        if (!BuildConfig.FAMILY_RELEASE) return@LaunchedEffect
        val versions = container?.appVersionRepository ?: return@LaunchedEffect
        val elsewhere = otherFamiliesOf(container, currentMember)?.second.orEmpty()
            .mapNotNull { other -> other.container.appVersionRepository?.let { VersionTarget(it, other.meId) } }
        reportEverywhere(
            listOf(VersionTarget(versions, currentMember.id)) + elsewhere,
            BuildConfig.VERSION_CODE.toLong(),
            BuildConfig.VERSION_NAME,
        )
    }
    LaunchedEffect(container, currentMember.id) {
        val crashes = container?.crashRepository ?: return@LaunchedEffect
        val store = PendingCrashStore(context.applicationContext)
        sendPendingCrashes(store.all(), currentMember.id, crashes, store::remove)
    }
    LaunchedEffect(openFeedback) {
        when (openFeedback) {
            "list" -> navController.navigate(FeedbackListDestination) { launchSingleTop = true }
            "mine" -> navController.navigate(MyFeedbackDestination) { launchSingleTop = true }
            "crashes" -> navController.navigate(CrashesDestination) { launchSingleTop = true }
        }
        if (openFeedback != null) onFeedbackOpened()
    }
    // The bons plans of the day (récit 45): their cards in the gazette, Entraide being gone (récit 129 bis).
    LaunchedEffect(openGoodDeals) {
        if (openGoodDeals) {
            navController.navigateToTab(TopLevelDestination.Home)
            FeedOpenRequest.ask()
            onGoodDealsOpened()
        }
    }

    // On se prête is gone with Entraide (30/11): an old notice opens the Accueil.
    LaunchedEffect(openLendItemId) {
        if (openLendItemId != null) {
            navController.navigateToTab(TopLevelDestination.Home)
            onLendItemOpened()
        }
    }


    // Annonces de l'admin (récit 69): the whole message.
    LaunchedEffect(openAnnouncementId) {
        if (openAnnouncementId != null) {
            navController.navigate(AnnouncementDestination(openAnnouncementId)) { launchSingleTop = true }
            onAnnouncementOpened()
        }
    }

    // La gazette (PR 7 du brief): the Accueil, « Ma journée » closed; the card opens in the gazette.
    LaunchedEffect(openGazette) {
        if (openGazette) {
            navController.navigateToTab(TopLevelDestination.Home)
            FeedOpenRequest.ask()
            onGazetteOpened()
        }
    }

    // Maquette mise-a-jour v2 (17/12): the pop-up comes once per version, and once more 7 days later;
    // after « Plus tard » only the yellow dot of my photo and the first line of my account remain.
    val updateContext = LocalContext.current
    val updatePrefs = remember(updateContext) { UpdatePreferences(updateContext) }
    var updateSheetSeen by remember(updatePrefs) { mutableStateOf(updatePrefs.sheetSeen) }
    var updateFirstShownAt by remember(updatePrefs) { mutableStateOf(updatePrefs.sheetFirstShownAt) }
    var updateReminded by remember(updatePrefs) { mutableStateOf(updatePrefs.sheetReminded) }
    // Read once per opening: the reminder never comes in the middle of a visit.
    val openedAt = rememberSaveable { System.currentTimeMillis() }


    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // The bar only shows on the tabs, not on screens opened from them.
    val onTab = TopLevelDestination.entries.any { currentDestination.isOn(it) }
    // A publication of the gazette open in its detail takes the whole screen, without the bar (26/11).
    val detailOpen by FeedDetailOpen.shown.collectAsStateWithLifecycle()
    val onPlanningPage = currentDestination.isOn(TopLevelDestination.Planning)
    // The day asked by LocalOpenPlanningOn, until the Planning has shown it.
    var planningStart by rememberSaveable { mutableStateOf<Long?>(null) }

    // Profile photos (PRD, récit 3 bis): read once here, shown by every avatar of the app.
    val photos by rememberMemberPhotos(container?.memberPhotoRepository)

    // « C'est enregistré », at the bottom, once a form closes (audit DESIGN du 14/11).
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val confirm: (Confirmation) -> Unit = { confirmation ->
        scope.launch { snackbar.showConfirmation(context.getString(confirmation.textRes)) }
    }
    // The messages of the screens, in the same place (audit design: no Toast).
    val say: (String) -> Unit = remember(snackbar, scope) { { message -> scope.launch { snackbar.showConfirmation(message) } } }
    // The same area for the messages asked outside composition (sharing, calendar, « Voir comme »).
    fr.familia.app.core.ui.AppMessages.Register(snackbar)

    // Relevé des lectures Firestore by screen (AUDIT-13), sent with the time spent.
    LaunchedEffect(currentDestination?.route) { ReadMeter.show(currentDestination?.route) }

    // Time spent in the app (PRD, récit 1 nonies): counted on this phone, then sent once a day.
    val usageTracker = container?.usageTracker
    if (usageTracker != null) {
        val usageScreen = UsageScreen.forRoute(currentDestination?.route)
        LifecycleStartEffect(usageTracker, currentMember.id) {
            usageTracker.start(currentMember.id)
            onStopOrDispose { usageTracker.stop() }
        }
        LaunchedEffect(usageTracker, usageScreen) { usageTracker.show(usageScreen) }
    }

    // The theme chosen on this phone. « Selon la saison » is read again each day the app comes back (récit 113, règle 16).
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleStartEffect(Unit) {
        today = LocalDate.now()
        onStopOrDispose { }
    }
    val shownTheme = if (highContrast) FamiliaThemeId.HighContrast else chosenTheme.on(today)
    FamiliaTheme(
        theme = shownTheme,
        seeds = true,
        titleFont = chosenTitleFont,
        bodyFont = chosenBodyFont,
    ) {
    CompositionLocalProvider(
        LocalOpenHelp provides { navController.navigate(HelpDestination) { launchSingleTop = true } },
        LocalMemberPhotos provides photos,
        LocalMemberInitials provides remember(liveFamily?.members) {
            memberInitials(liveFamily?.members.orEmpty())
        },
        // The fruits of the olive tree mascot (DESIGN-58): the family, my household first.
        LocalMascotFruits provides remember(liveFamily, currentMember) {
            liveFamily?.let { welcomeFruits(it, currentMember) }.orEmpty()
        },
        LocalIsOwner provides isOwner,
        // « Économie de batterie » (récit 112, règle 46): one receiver for the whole app.
        LocalBatterySaving provides watchBatterySaving(),
        // « @Prénom » in the texts and comments (l'admin, 19/11).
        LocalMentionFamily provides liveFamily,
        LocalOpenMember provides { id -> navController.navigate(MemberProfileDestination(id)) },
        LocalOpenPlanningOn provides { day ->
            planningStart = day.toEpochDay()
            navController.navigateToTab(TopLevelDestination.Planning)
        },
        LocalDiscoverOrder provides remember(appConfig?.discoverOrder) { Discover.order(appConfig?.discoverOrder.orEmpty()) },
        LocalInAppUpdater provides updater,
        LocalUpdateOffer provides update,
        LocalSnackbarHost provides snackbar,
        LocalSay provides say,
        LocalPhotoStorage provides container?.photoStorage,
        fr.familia.app.core.family.LocalFamilyPhotos provides remember(container) { fr.familia.app.core.family.familyPhotosOf(container) },
        LocalPhotoExtent provides photoExtent,
        // One blur for the screens on the photo (Accueil, Cadeaux): PhotoBackdrop feeds it, photoCard shows it.
        LocalPhotoHaze provides remember { dev.chrisbanes.haze.HazeState() },
        // Lancer une photo au téléphone d'à côté (PRODUIT-10): never while « Voir comme ».
        fr.familia.app.feature.photothrow.LocalPhotoThrow provides fr.familia.app.feature.photothrow.rememberPhotoThrow(
            familyId = container?.openFamilyId,
            self = currentMember,
            family = liveFamily,
            enabled = container != null && !viewingAs,
        ),
    ) {
        // A photo thrown by the family nearby lands over whatever is open (écran E).
        fr.familia.app.feature.photothrow.PhotoCatcher()
        // Pinned: the title bar stays, and takes the surface color once the content scrolls under it
        // (audit DESIGN n°4), so the theme's pattern no longer mixes with the title.
        val topBarScroll = TopAppBarDefaults.pinnedScrollBehavior()
        // The sheet of my photo (DESIGN-12): my profile and the settings that were under Famille.
        var accountOpen by rememberSaveable { mutableStateOf(false) }
        // Tout Familia is a sheet over the tab (feuille v2, DESIGN-1 du 19/12), opened by the round of the bar.
        var allOpen by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(onTab, detailOpen) { if (!onTab || detailOpen) allOpen = false }
        // Plusieurs familles (récit 145): the tree of the Accueil opens the other family (null for one family).
        val familySwitch = rememberFamilySwitch(container, currentMember)
        // A tablet of 7 inches or more, in portrait (600 dp) or landscape: the rail instead of the bar.
        val useRail = LocalConfiguration.current.screenWidthDp >= TABLET_WIDTH_DP
        // « ＋ Publier » and « Modifier le texte » open a sheet over the gazette (prototype, retour du
        // 26/11), never a page: the id of the publication, or PostSheetNew.
        var postSheet by rememberSaveable { mutableStateOf<String?>(null) }
        // « Publier dans Familia » from the share menu of the phone (récit 146): a new publication
        // with the photos already in, over what was open.
        var sheetPhotos by rememberSaveable { mutableStateOf(emptyList<String>()) }
        var sheetVideos by rememberSaveable { mutableStateOf(emptyList<String>()) }
        // « Ajouter des grimaces » on a photo of an album (l'admin, 20/12): its local copy in sheetPhotos.
        var sheetFromAlbum by rememberSaveable { mutableStateOf(false) }
        var sheetAlbumPath by rememberSaveable { mutableStateOf<String?>(null) }
        val grimacesContext = LocalContext.current.applicationContext
        val photoUnreadable = stringResource(R.string.album_grimaces_unreadable)
        val addGrimaces: ((String) -> Unit)? = if (viewingAs || container?.photoStorage == null) {
            null
        } else {
            { path ->
                scope.launch {
                    val jpeg = runCatching { container?.photoStorage?.bytes(path) }.getOrNull()
                    val local = jpeg?.let { AndroidGrimaceStudio.keepAlbumPhoto(grimacesContext, it) }
                    if (local == null) {
                        snackbar.showSnackbar(photoUnreadable)
                    } else {
                        sheetPhotos = listOf(local)
                        sheetVideos = emptyList()
                        sheetFromAlbum = true
                        sheetAlbumPath = path
                        postSheet = PostSheetNew
                    }
                }
            }
        }
        LaunchedEffect(sharedPhotos, sharedVideos) {
            if (sharedPhotos != null || sharedVideos != null) {
                sheetPhotos = sharedPhotos.orEmpty()
                sheetVideos = sharedVideos.orEmpty()
                postSheet = PostSheetNew
                onSharedPhotosOpened()
            }
        }
        postSheet?.let { which ->
            PostEditSheet(
                container = container,
                currentMember = currentMember,
                postId = which.takeIf { it != PostSheetNew && it != PostSheetDefi && it != PostSheetTale },
                onClose = {
                    postSheet = null
                    sheetPhotos = emptyList()
                    sheetVideos = emptyList()
                    sheetFromAlbum = false
                    sheetAlbumPath = null
                },
                // « Partager … » of the défi of the month (récit 35 ter): its chip on from the start.
                withDefi = which == PostSheetDefi,
                // « L'histoire sans fin » (récit 158): opened on the story, from its tile or Ma journée.
                withTale = which == PostSheetTale,
                // « 📊 Faire un sondage » (l'admin, 30/11): drawn in the sheet itself since the v1 of 05/12.
                canPoll = canAskPoll(currentMember),
                sharedPhotos = sheetPhotos,
                sharedVideos = sheetVideos,
                fromAlbum = sheetFromAlbum,
                albumPhotoPath = sheetAlbumPath,
            )
        }
        if (accountOpen) {
            val shareContext = LocalContext.current
            val inViewAs = LocalViewAs.current.viewed != null
            AccountSheet(
                container = container,
                member = currentMember,
                actions = AccountActions(
                    onOpenProfile = ({ navController.navigate(MemberProfileDestination(currentMember.id)) }),
                    onOpenAppearance = ({ navController.navigate(AppearanceDestination) }),
                    onOpenNotifications = { navController.navigate(NotificationSettingsDestination) },
                    onOpenHelp = { navController.navigate(HelpDestination) { launchSingleTop = true } },
                    onOpenWhatsNew = { navController.navigate(WhatsNewDestination) { launchSingleTop = true } },
                    // Nothing leaves the app while the admin looks through a member's eyes.
                    onOpenFeedback = if (inViewAs) null else ({ navController.navigate(FeedbackFormDestination(FeedbackOrigin.Family.key)) }),
                    onShareApp = if (inViewAs) null else ({ owner -> shareApp(shareContext, owner) }),
                    onOpenChildrenUsage = ({ navController.navigate(UsageDestination) }),
                    onOpenAdministration = { navController.navigate(AdministrationDestination) },
                    onOpenCalendarFeed = if (!inViewAs) ({ navController.navigate(CalendarFeedDestination) }) else null,
                ),
                onDismiss = { accountOpen = false },
            )
        }
        // Récit 113: with a photo theme, the Accueil lies on its photo, under the status bar too, and
        // draws its own header in place of the title bar (règles 2, 3, 9 à 11).
        val photoTheme = LocalPhotoTheme.current?.takeIf { currentDestination.isOn(TopLevelDestination.Home) }
        val photoScroll = remember { PhotoScroll() }
        // The 8 photos into the cache once a photo shows, on Wi-Fi only (prefetchThemePhotos).
        val appContext = LocalContext.current.applicationContext
        LaunchedEffect(photoTheme != null) { if (photoTheme != null) fr.familia.app.core.theme.prefetchThemePhotos(appContext) }
        // Cadeaux, Famille and the Planning lie on the whole photo, their tiles in frosted glass (brief
        // Cadeaux et Surprise §0, fiche C1; brief Famille-recettes F1; Planning v2 du 29/11).
        val giftsPhoto = LocalPhotoTheme.current?.takeIf {
            currentDestination.isOn(TopLevelDestination.Gifts) || currentDestination.isOn(TopLevelDestination.Members) || onPlanningPage
        }
        val giftsScroll = remember { PhotoScroll() }
        // Each tab starts with its photo at the top.
        val onMembers = currentDestination.isOn(TopLevelDestination.Members)
        LaunchedEffect(onMembers, onPlanningPage) { giftsScroll.reset() }
        Box(if (photoTheme != null) Modifier.fillMaxSize() else Modifier.fillMaxSize().themeBackground()) {
        // Manga: its light paper has no veil on the Accueil, whose texts are then in ink (accueilInk).
        if (photoTheme != null) PhotoBackdrop(photoTheme, photoScroll, veil = fr.familia.app.core.theme.accueilInk() == null)
        if (giftsPhoto != null) PhotoBackdrop(giftsPhoto, giftsScroll)
        Scaffold(
            // The theme's background and its pattern show behind the tabs, the photo behind the Accueil and Cadeaux.
            modifier = Modifier
                .nestedScroll(topBarScroll.nestedScrollConnection)
                .then(if (giftsPhoto != null) Modifier.nestedScroll(giftsScroll.connection) else Modifier),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                // The tabs get a title bar, with the « ? » of their screen (spec « tuto et aide », récit 26).
                val tab = TopLevelDestination.entries.firstOrNull { currentDestination.isOn(it) }
                // The Voyages list draws its own sky-colored bar.
                if (tab != null && tab != TopLevelDestination.Trips && photoTheme == null) Box {
                    TabTopBar(
                        tab, currentMember,
                        scrollBehavior = topBarScroll,
                        onPhoto = giftsPhoto != null,
                        onAccount = { accountOpen = true },
                        greeting = if (tab == TopLevelDestination.Home) stringResource(R.string.home_r1_greeting, currentMember.firstName) else null,
                        // The Planning is a page (récit 82): the round « Retour » goes back to the Accueil.
                        onBack = if (TopLevelDestination.isPage(tab)) ({ if (!navController.popBackStack()) navController.navigateToTab(TopLevelDestination.Home) }) else null,
                    )
                    // The veil of Tout Familia covers the title bar too.
                    AllFamiliaVeil(allOpen, onClose = { allOpen = false }, modifier = Modifier.matchParentSize())
                }
            },
            bottomBar = {
                // The round rises ALL_ROUND_RISE above the bar (récit 82). That rise belongs to the bar's
                // height: the screens then stop above it, so the round never hides the end of a list, and
                // its top half is touchable too (note C de #431).
                if (onTab && !useRail && !detailOpen) Box {
                Column {
                Spacer(Modifier.height(ALL_ROUND_RISE))
                CompactNavigationBar {
                    tabs.forEachIndexed { index, destination ->
                        // « Tout Familia » takes the center: 2 tabs on each side (DESIGN-55, variante A).
                        if (index == tabs.size / 2) Box(Modifier.weight(1f))
                        // The Planning opens as a page of the Accueil, which stays lit.
                        val selected = currentDestination.isOn(destination) || (destination == TopLevelDestination.Home && onPlanningPage)
                        NavigationBarItem(
                            selected = selected,
                            // A tab touched while Tout Familia is open closes it and opens the tab.
                            onClick = {
                                allOpen = false
                                navController.navigateToTab(destination)
                            },
                            // R1 bis: the tab on shows in a yellow pill, its icon dark on it.
                            colors = NavigationBarItemDefaults.colors(indicatorColor = LocalClayStyle.current.tabPill, selectedIconColor = Color(0xFF1B1B1B)),
                            // The label below already names the tab: the picto is decorative.
                            icon = { TabPicto(destination) },
                            label = { TabLabel(stringResource(destination.labelFor(currentMember))) },
                        )
                    }
                }
                }
                AllFamiliaRound(
                    onClick = { allOpen = !allOpen },
                    modifier = Modifier.align(Alignment.TopCenter),
                    open = allOpen,
                )
                }
            },
        ) { innerPadding ->
            // Consumed here, so the inner screens with their own Scaffold do not add the system bars again.
            // R1 bis on a tablet (§5): the tabs go to a rail on the left (the gazette has « ＋ Publier », brief §3).
            Box(Modifier.fillMaxSize()) {
            Row(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
            if (onTab && useRail && !detailOpen) {
                NavigationRail(
                    modifier = Modifier.width(88.dp),
                ) {
                    tabs.forEach { destination ->
                        val selected = currentDestination.isOn(destination) || (destination == TopLevelDestination.Home && onPlanningPage)
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                allOpen = false
                                navController.navigateToTab(destination)
                            },
                            colors = NavigationRailItemDefaults.colors(indicatorColor = LocalClayStyle.current.tabPill, selectedIconColor = Color(0xFF1B1B1B)),
                            // The label below already names the tab: the emoji is decorative.
                            icon = { TabEmoji(destination) },
                            label = { TabLabel(stringResource(destination.labelFor(currentMember))) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    AllFamiliaRound(onClick = { allOpen = !allOpen }, open = allOpen)
                }
            }
            Column(Modifier.weight(1f)) {
                AnimatedVisibility(visible = isOffline) { OfflineBanner() }
                // A double tap opens one screen, not two (démo du 21).
                // On a tablet, the tabs hold in the reading column (DESIGN-4), the photo or the theme on
                // the sides; the Voyages tab keeps its sky on the whole width.
                ReadingColumn(
                    Modifier.weight(1f),
                    enabled = onTab && useRail && !currentDestination.isOn(TopLevelDestination.Trips),
                ) {
                CompositionLocalProvider(LocalAddGrimaces provides addGrimaces) {
                NavHost(
                    navController = navController,
                    startDestination = startTab.route,
                    modifier = Modifier.fillMaxSize(),
                    // A page that lies on its own photo (a member's page, a list of envies) opens and closes at
                    // once: during a fade the screen left behind showed on the cream, without its photo nor
                    // its bars, for a moment (retour de l'admin, 25/11 : « un autre écran avant la fiche », Famille et Cadeaux).
                    enterTransition = { if (touchesPhotoPage()) EnterTransition.None else fadeIn(tween(NAV_FADE_MS)) },
                    exitTransition = { if (touchesPhotoPage()) ExitTransition.None else fadeOut(tween(NAV_FADE_MS)) },
                ) {
                    // The screens of each module, in their own file (AUDIT-12).
                    homeGraph(
                        navController, container, currentMember,
                        photo = {
                            photoTheme?.let { theme ->
                                PhotoHome(theme, photoScroll) { summary ->
                                    PhotoHomeHeader(
                                        firstName = currentMember.firstName,
                                        today = today,
                                        avatar = { AccountButton(currentMember) { accountOpen = true } },
                                        summary = summary,
                                        familySwitch = familySwitch,
                                    )
                                }
                            }
                        },
                        onPublishPost = { postSheet = PostSheetNew },
                        onEditPost = { id -> postSheet = id },
                        onJoinChallenge = { postSheet = PostSheetDefi },
                        onWriteTale = { postSheet = PostSheetTale },
                    )
                    planningGraph(navController, container, currentMember, planningStart = { planningStart }, onPlanningStartShown = { planningStart = null })
                    pollsGraph(navController, container, currentMember)
                    joinMeGraph(navController, container, currentMember)
                    eventsGraph(navController, container, currentMember, viewingAs = viewingAs, confirm = confirm)
                    albumsGraph(navController, container, currentMember)
                    defisGraph(navController, container, onShare = { postSheet = PostSheetDefi })
                    recipesGraph(navController, container, currentMember)
                    capsulesGraph(navController, container, currentMember)
                    whoIsItGraph(navController, container, currentMember)
                    talesGraph(navController, container, currentMember, onWriteTale = { postSheet = PostSheetTale })
                    genealogyGraph(navController, container, currentMember)
                    goodNewsGraph(navController, container, currentMember)
                    membersGraph(
                        navController, container, currentMember,
                        confirm = confirm,
                        onMemberRemoved = { name -> scope.launch { snackbar.showConfirmation(context.getString(R.string.profile_removed, name)) } },
                    )
                    administrationGraph(navController, container, currentMember)
                    feedbackGraph(navController, container, currentMember)
                    settingsGraph(navController, container, currentMember)
                    // --- Listes et cadeaux (V2) ---
                    giftsGraph(navController, container, currentMember)
                    // Trips (V3): no tab (carte DESIGN-4), they open from the planning.
                    tripsGraph(navController, container, currentMember, viewingAs = viewingAs, onAccount = { accountOpen = true })
                    // The screens of the app itself, tied to its state (Tout Familia, Quoi de neuf, the tutorial, the theme).
                    composable<WhatsNewDestination> {
                        WhatsNewRoute(
                            container = container,
                            currentMember = currentMember,
                            installedVersion = BuildConfig.VERSION_CODE.toLong(),
                            owner = isOwner,
                            onOpen = navController::openWhatsNew,
                            onBack = { navController.popBackStack() },
                            onCheckUpdates = { navController.navigate(UpdateCheckDestination) },
                        )
                    }
                    composable<HelpDestination> {
                        HelpRoute(
                            container = container,
                            currentMember = currentMember,
                            onReplayOnboarding = { showOnboarding = true },
                            onBack = { navController.popBackStack() },
                            onOpenFeedback = { navController.navigate(FeedbackFormDestination(FeedbackOrigin.Help.key)) },
                            onOpenWhatsNew = { navController.navigate(WhatsNewDestination) { launchSingleTop = true } },
                        )
                    }
                    composable<AppearanceDestination> {
                        var chosenIcon by remember { mutableStateOf(iconSwitcher.current) }
                        AppearanceScreen(
                            current = chosenTheme,
                            onChoose = { theme ->
                                chosenTheme = theme
                                themePrefs.theme = theme
                            },
                            today = today,
                            highContrast = highContrast,
                            onHighContrast = { on ->
                                highContrast = on
                                themePrefs.highContrast = on
                            },
                            photoExtent = photoExtent,
                            onChoosePhotoExtent = { extent ->
                                photoExtent = extent
                                themePrefs.photoExtent = extent
                            },
                            titleFont = chosenTitleFont,
                            onChooseTitleFont = { font ->
                                chosenTitleFont = font
                                themePrefs.titleFont = font
                            },
                            bodyFont = chosenBodyFont,
                            onChooseBodyFont = { font ->
                                chosenBodyFont = font
                                themePrefs.bodyFont = font
                            },
                            onBack = { navController.popBackStack() },
                            icon = chosenIcon,
                            onChooseIcon = { icon ->
                                chosenIcon = icon
                                iconSwitcher.choose(icon)
                            },
                            opening = openingStyle,
                            onChooseOpening = { style ->
                                openingStyle = style
                                welcome.style = style
                            },
                        )
                    }
                }
                }
                // The pop-up of a new version, only at the opening of a tab, never over a form.
                val sheetUpdate = update?.takeIf {
                    // Silent way: no pop-up before; « C'est à jour » and its news come after (Quoi de neuf).
                    !silentNow && !updater.silent &&
                        onTab && shouldShowUpdateSheet(it, updateSheetSeen, updateFirstShownAt, updateReminded, openedAt)
                }
                if (sheetUpdate != null) {
                    val seen = {
                        updatePrefs.noteShown(sheetUpdate.versionName, openedAt)
                        updateSheetSeen = updatePrefs.sheetSeen
                        updateFirstShownAt = updatePrefs.sheetFirstShownAt
                        updateReminded = updatePrefs.sheetReminded
                    }
                    val changes = remember(appConfig, currentMember.profile) {
                        updateChanges(
                            appConfig?.whatsNew.orEmpty(),
                            BuildConfig.VERSION_CODE.toLong(),
                            appConfig?.latestVersionCode,
                            WhatsNew.isChild(currentMember.profile),
                        )
                    }
                    UpdateSheet(
                        versionName = sheetUpdate.versionName,
                        changes = changes,
                        onUpdate = { seen(); updater.start(sheetUpdate) },
                        onLater = seen,
                    )
                }
                // Downloaded while the member went on in the app (maquette mise-a-jour v2, C bis): just above the tabs.
                if (onTab && updater.step is UpdateStep.Downloaded && !updater.silent) {
                    UpdateReadyBanner(
                        onInstall = updater::installDownloaded,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    )
                }
                TapGuardWhileNavigating(navController)
                }
            }
            }
            // Tout Familia over the tab, stopping at the bar; the round rising above the bar hides the end of
            // the sheet, which it leaves empty (feuille v2, 19/12).
            val barShown = onTab && !useRail && !detailOpen
            val barSpace = innerPadding.calculateBottomPadding()
            AllFamiliaSheet(
                open = allOpen,
                modules = allModules(navController),
                onClose = { allOpen = false },
                barSpace = if (barShown) (barSpace - ALL_ROUND_RISE).coerceAtLeast(0.dp) else barSpace,
                underRound = if (barShown) ALL_ROUND_RISE else 0.dp,
            )
            }
        }
        }
    }
    }
}

/** 26 sp instead of the 22 sp of titleLarge. */
private const val TAB_TITLE_SCALE = 26f / 22f

/** Title bar of a tab, with its « ? » where the spec has one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabTopBar(
    tab: TopLevelDestination,
    member: Member,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    /** My photo, last at the right, opens the sheet of my account and the settings (DESIGN-12). */
    onAccount: (() -> Unit)? = null,
    /** « Bonjour Camille » in place of the tab name, on the R1 bis Accueil. */
    greeting: String? = null,
    /** The round « Retour » of a tab opened as a page: the Planning (récit 82). */
    onBack: (() -> Unit)? = null,
    /** The tab lies on the banner of its photo (règle 20): its title is white until the content scrolls under it. */
    onPhoto: Boolean = false,
) {
    // On a photo the bar stays see-through while scrolling (the cream flat used to hide the photo):
    // a light dark fade under it keeps the white title readable.
    val overPhoto = onPhoto
    TopAppBar(
        scrollBehavior = scrollBehavior,
        modifier = if (onPhoto) {
            Modifier.drawBehind {
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent)))
            }
        } else {
            Modifier
        },
        navigationIcon = {
            if (onBack != null) {
                Surface(shape = CircleShape, color = LocalClayColors.current.card, shadowElevation = 2.dp, modifier = Modifier.padding(start = 4.dp)) {
                    BackButton(onClick = onBack)
                }
            }
        },
        // Transparent at rest, so the theme's pattern shows behind the title; the surface color once
        // the content scrolls under it (still see-through on a photo).
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = if (onPhoto) Color.Transparent else MaterialTheme.colorScheme.surface,
            titleContentColor = if (overPhoto) Color.White else FamiliaClay.style.titleColor ?: MaterialTheme.colorScheme.onSurface,
        ),
        title = {
            // 26 sp for the titles of the 5 tabs (DESIGN-11), scaled like titleLarge for a wide font.
            val base = MaterialTheme.typography.titleLarge
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The olive tree mascot before « Bonjour Camille » (DESIGN-58): colored fruits, decorative.
                if (greeting != null) {
                    OliveMascot(56.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    greeting ?: stringResource(tab.labelFor(member)),
                    style = base.copy(
                        fontSize = base.fontSize * TAB_TITLE_SCALE,
                        lineHeight = base.lineHeight * TAB_TITLE_SCALE,
                        shadow = if (overPhoto) PhotoTitleShadow else null,
                    ),
                )
            }
        },
        actions = {
            when (tab) {
                TopLevelDestination.Planning -> HelpButton(ScreenHelp.Planning)
                TopLevelDestination.Home -> HelpButton(ScreenHelp.Home)
                TopLevelDestination.Members -> HelpButton(ScreenHelp.Family)
                TopLevelDestination.Trips -> HelpButton(ScreenHelp.Trips)
                TopLevelDestination.Gifts -> HelpButton(ScreenHelp.Gifts)
            }
            onAccount?.let { AccountButton(member, onClick = it) }
        },
    )
}

/**
 * A tab name always on one line and always whole: with a large font setting, a wide theme font or a
 * narrow phone, « Planning » used to break into « Plannin / g » and « Cadeaux » ended in « Cadea… ».
 * The text shrinks a little until it fits, never under 14 sp (AUDIT-25, TRA-02); past that, the tab
 * keeps its picto alone and TalkBack still says the whole name (audit design 19/12, AUDIT-1).
 */
@Composable
private fun TabLabel(text: String) {
    val base = MaterialTheme.typography.labelMedium
    var size by remember(text, base) { mutableStateOf(base.fontSize) }
    var hidden by remember(text, base) { mutableStateOf(false) }
    Text(
        text = text,
        style = base.copy(fontSize = size),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = if (hidden) Modifier.alpha(0f) else Modifier,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow) {
                if (size.value > MIN_TAB_LABEL_SP) size = maxOf(size.value * 0.9f, MIN_TAB_LABEL_SP).sp else hidden = true
            }
        },
    )
}

/** The smallest text of the app (FamSize.Note), also on the bottom bar. */
private const val MIN_TAB_LABEL_SP = 14f

/** The picto of a tab in the rail of a tablet (récit 120): an emoji in color, 24 sp, or the double one of Cadeaux and Voyages. */
@Composable
private fun TabEmoji(destination: TopLevelDestination) {
    ModuleEmoji(destination.emoji, size = if (destination.double) 20.sp else 24.sp, double = destination.double)
}

/**
 * The picto of a tab of the bottom bar: an image of the app, the same on every phone, a little bigger
 * than the emoji was (TAB_PICTO_HEIGHT, rectificatif de l'admin 29/11). It still takes the place of an
 * icon of 24 dp, so the pill, the label and the round « Tout Familia » stay exactly where they were.
 */
@Composable
private fun TabPicto(destination: TopLevelDestination) {
    val picto = Picto.of(destination.emoji) ?: return TabEmoji(destination)
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        FamiliaPicto(
            picto,
            TAB_PICTO_HEIGHT,
            Modifier.requiredSize(picto.widthFor(TAB_PICTO_HEIGHT, destination.double), TAB_PICTO_HEIGHT),
            double = destination.double,
        )
    }
}

private val TAB_PICTO_HEIGHT = 32.dp

/**
 * The bottom bar of Material, shorter (retouche de l'admin 29/11, « moins d'espace blanc sous les
 * pictos »): 64 dp instead of 80, the labels right under the pictos, and under them only 8 dp when the
 * phone is swiped (gesture navigation lets the app be touched there). With the 3 buttons of Android,
 * the bar stays above them ([WindowInsets.tappableElement]).
 */
@Composable
private fun CompactNavigationBar(content: @Composable RowScope.() -> Unit) {
    val density = LocalDensity.current
    val buttons = with(density) { WindowInsets.tappableElement.getBottom(density).toDp() }
    Surface(color = NavigationBarDefaults.containerColor, tonalElevation = NavigationBarDefaults.Elevation) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .padding(bottom = maxOf(buttons, 8.dp))
                .height(64.dp)
                .selectableGroup(),
            // No gap between the tabs: each takes a fifth of the width, so « Cadeaux » keeps its whole
            // word at 14 sp on 360 dp (audit design 19/12, AUDIT-1); the 64 dp pills stay apart.
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}


/**
 * The modules of « Tout Familia » (récit 120). Comptes stays out for the 21 (DESIGN); Entraide, Bons
 * plans and On se prête are gone (récit 129 bis): a coup de main is asked by sondage.
 */
private fun allModules(navController: NavHostController): List<AllModule> = buildList {
    // Récit 120: one screen, in the order of ModuleSpec. Gone from the menu: La gazette (the Accueil),
    // Actualités, Souvenirs (it only opened my own page); « Qui est-ce ? » stays in « Se souvenir ».
    fun module(spec: ModuleSpec, badge: Int = 0, open: () -> Unit) {
        this.add(AllModule(spec, badge, open))
    }
    module(ModuleSpec.Planning) {
        navController.leaveAllFamiliaFor(TopLevelDestination.Planning)
    }
    module(ModuleSpec.Polls) {
        navController.navigate(PollsDestination) { launchSingleTop = true }
    }
    module(ModuleSpec.Gifts) {
        navController.leaveAllFamiliaFor(TopLevelDestination.Gifts)
    }
    module(ModuleSpec.Trips) {
        navController.leaveAllFamiliaFor(TopLevelDestination.Trips)
    }
    module(ModuleSpec.Recipes) {
        navController.navigate(RecipesDestination()) { launchSingleTop = true }
    }
    module(ModuleSpec.Challenges) {
        navController.navigate(ChallengesDestination) { launchSingleTop = true }
    }
    module(ModuleSpec.Albums) {
        navController.navigate(AlbumsDestination) { launchSingleTop = true }
    }
    // No « Arbre » here any more: the tree lives in Famille > Arbre (brief Famille-recettes, règle 15 bis).
    module(ModuleSpec.Capsule) {
        navController.navigate(CapsulesDestination) { launchSingleTop = true }
    }
    module(ModuleSpec.WhoIsIt) {
        navController.navigate(WhoIsItDestination) { launchSingleTop = true }
    }
    module(ModuleSpec.Tales) {
        navController.navigate(TalesDestination) { launchSingleTop = true }
    }
}

private fun NavDestination?.isOn(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.route::class) } == true

/** « Essayer » on a card of « Quoi de neuf ? ». */
private fun NavHostController.openWhatsNew(target: WhatsNewTarget) {
    when (target) {
        WhatsNewTarget.Home -> navigateToTab(TopLevelDestination.Home)
        WhatsNewTarget.Planning -> navigateToTab(TopLevelDestination.Planning)
        WhatsNewTarget.Gifts -> navigateToTab(TopLevelDestination.Gifts)
        // Entraide is gone (récit 129 bis): a coup de main is a sondage.
        WhatsNewTarget.HelpRequests -> navigate(PollsDestination) { launchSingleTop = true }
        WhatsNewTarget.Members -> navigateToTab(TopLevelDestination.Members)
        WhatsNewTarget.Recipes -> navigate(RecipesDestination())
        WhatsNewTarget.Trips -> navigate(TripsDestination) { launchSingleTop = true }
        WhatsNewTarget.Polls -> navigate(PollsDestination) { launchSingleTop = true }
        WhatsNewTarget.Capsules -> navigate(CapsulesDestination) { launchSingleTop = true }
        WhatsNewTarget.Genealogy -> navigate(GenealogyDestination) { launchSingleTop = true }
        // The question of the week is gone (l'admin, 30/11).
        WhatsNewTarget.WeeklyQuestion -> navigateToTab(TopLevelDestination.Home)
        WhatsNewTarget.GoodNews -> navigate(GoodNewsFeedDestination) { launchSingleTop = true }
        WhatsNewTarget.JoinMe -> navigate(JoinMeDestination) { launchSingleTop = true }
        WhatsNewTarget.Appearance -> navigate(AppearanceDestination) { launchSingleTop = true }
        WhatsNewTarget.WhoIsIt -> navigate(WhoIsItDestination) { launchSingleTop = true }
    }
}

/** From Tout Familia to a tab: the sheet is already closed (feuille v2), the tab opens as from the bar. */
private fun NavHostController.leaveAllFamiliaFor(destination: TopLevelDestination) {
    navigateToTab(destination)
}

internal fun NavHostController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        // Keep one copy of each tab and remember where the user was in it.
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** The fade of Navigation Compose between two screens, kept everywhere but around a member's page. */
private const val NAV_FADE_MS = 700

/** True when a page drawing its own photo opens or closes: it then shows at once, with no fade. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.touchesPhotoPage(): Boolean =
    initialState.destination.isPhotoPage() || targetState.destination.isPhotoPage()

/** The pages that draw their own photo, over the tabs that lie on the photo of the app. */
internal fun NavDestination.isPhotoPage(): Boolean =
    hasRoute<MemberProfileDestination>() || hasRoute<GiftListDestination>()

/** The sheet of a new publication (an id is never empty). */
private const val PostSheetNew = ""

/** A new publication for the défi of the month: not an id (ids are letters and digits only). */
private const val PostSheetDefi = "#defi"

/** The sheet opened on « L'histoire sans fin » (récit 158). */
private const val PostSheetTale = "#tale"
