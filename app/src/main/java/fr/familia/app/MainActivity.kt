package fr.familia.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.family.EXTRA_FAMILY_RESTART
import fr.familia.app.core.family.FamilyRestartStart
import fr.familia.app.core.family.OpenFamily
import fr.familia.app.core.family.mustSwitchFor
import fr.familia.app.core.family.restartOnFamily
import fr.familia.app.core.navigation.FamiliaApp
import fr.familia.app.core.notifications.FamiliaMessagingService
import fr.familia.app.core.splash.holdStartScreen
import fr.familia.app.core.welcome.OpeningStyle
import fr.familia.app.core.welcome.WelcomePreferences
import fr.familia.app.core.photo.LocalOnline
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.viewas.ViewAsHost
import fr.familia.app.feature.gifts.LinkImages
import fr.familia.app.feature.gifts.LocalLinkImages
import fr.familia.app.feature.gifts.share.SharedWish
import fr.familia.app.feature.gifts.share.sharedWish
import fr.familia.app.feature.feed.publish.sharedPhotos
import fr.familia.app.feature.feed.publish.sharedVideos
import fr.familia.app.feature.auth.SessionRoute
import fr.familia.app.feature.feed.GazetteThreadRequest
import fr.familia.app.feature.home.TodayOpenRequest

class MainActivity : ComponentActivity() {

    /** The event of a tapped notification, opened once the member is signed in. */
    private val openEventId = mutableStateOf<String?>(null)

    /** The gift list of a tapped notification (V2). */
    private val openListId = mutableStateOf<String?>(null)

    /** The « coup de main » of a tapped notification, opened the same way. */
    private val openHelpRequestId = mutableStateOf<String?>(null)

    /** The good news of a tapped notification. */
    private val openGoodNewsId = mutableStateOf<String?>(null)
    /** The trip of a tapped « bien arrivé » notification (V3). */
    private val openTripId = mutableStateOf<String?>(null)

    /** The question of the week of a tapped notification (récit 37). */
    private val openWeeklyQuestionId = mutableStateOf<String?>(null)

    /** A « Nouveau souvenir » was tapped: one's own page opens (récit 34). */
    private val openSouvenir = mutableStateOf(false)

    /** The poll of a tapped notification (récits 2 bis et 2 ter). */
    private val openPollId = mutableStateOf<String?>(null)
    private val openRecipeId = mutableStateOf<String?>(null)

    /** A « Rejoignez-moi » was tapped: the Accueil shows it (récit 33). */
    private val openJoinMe = mutableStateOf(false)
    /** The birthday of a shared link: the member's page opens (récit 31). */
    private val openMemberId = mutableStateOf<String?>(null)
    /** The time capsule of a tapped notification (récit 39). */
    private val openCapsuleId = mutableStateOf<String?>(null)
    private val openRecap = mutableStateOf<String?>(null)
    /** « Une idée ? Un souci ? » (récit 6 sexies): "list" opens Retours, "mine" « Mes demandes ». */
    private val openFeedback = mutableStateOf<String?>(null)
    /** The summary of the new bons plans (récit 45). */
    private val openGoodDeals = mutableStateOf(false)
    /** A thing to lend whose ask, answer or reminder was touched (récit 51). */
    private val openLendItemId = mutableStateOf<String?>(null)
    /** A message of the admin principal whose notification was touched (récit 69). */
    private val openAnnouncementId = mutableStateOf<String?>(null)
    private val openGazette = mutableStateOf(false)

    /** A link shared from another app, for « Mes envies » (récit 8 bis). */
    private val sharedWish = mutableStateOf<SharedWish?>(null)

    /** Récit 146: photos shared from another app, waiting for the member to be signed in. */
    private val sharedPhotos = mutableStateOf<List<String>?>(null)
    private val sharedVideos = mutableStateOf<List<String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app stays light whatever the dark mode of the phone (AUDIT-1): dark icons on the bars.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(LIGHT_SCRIM, DARK_SCRIM),
        )
        // The tree of the start screen is held only for the short opening: the long one, the
        // welcome, follows at once, and « Aucune » opens as soon as the app is ready (17/11).
        // A restart on another family (a trip or an event of the other family touched) is no opening:
        // neither the tree nor the welcome plays again (retour d'essai, 07/12).
        val familyRestart = savedInstanceState == null && intent.getBooleanExtra(EXTRA_FAMILY_RESTART, false)
        if (familyRestart) FamilyRestartStart.mark()
        if (!familyRestart && WelcomePreferences(this).style == OpeningStyle.Short) holdStartScreen(restored = savedInstanceState != null)
        // One door for every link (audit): the same in onCreate and onNewIntent.
        if (savedInstanceState == null) open(intent)
        val app = application as FamiliaApplication
        val container = app.container
        // REG-101: a mark of a form left before Android stopped the app is dropped; a restored form marks itself again.
        UnsavedWork.screensOpened()
        // The pictures of the wishes' links, read once while the app lives.
        val linkImages = LinkImages(container.linkPreviewRepository)
        setContent {
            val isOnline by app.networkMonitor.isOnline.collectAsStateWithLifecycle(initialValue = true)
            val eventToOpen by openEventId
            val listToOpen by openListId
            val helpRequestToOpen by openHelpRequestId
            val goodNewsToOpen by openGoodNewsId
            val tripToOpen by openTripId
            val weeklyToOpen by openWeeklyQuestionId
            val souvenirToOpen by openSouvenir
            val pollToOpen by openPollId
            val recipeToOpen by openRecipeId
            val joinMeToOpen by openJoinMe
            val capsuleToOpen by openCapsuleId
            val recapToOpen by openRecap
            val feedbackToOpen by openFeedback
            val goodDealsToOpen by openGoodDeals
            val lendItemToOpen by openLendItemId
            val announcementToOpen by openAnnouncementId
            val gazetteToOpen by openGazette
            val wishToAdd by sharedWish
            val photosToPublish by sharedPhotos
            val videosToPublish by sharedVideos
            val memberToOpen by openMemberId
            FamiliaTheme {
                CompositionLocalProvider(LocalOnline provides isOnline, LocalLinkImages provides linkImages) {
                    SessionRoute(container = container) { member ->
                        // « Voir comme »: the admin principal may look at the app as another member.
                        ViewAsHost(container, member) { shownContainer, shownMember ->
                            FamiliaApp(
                                shownContainer,
                                shownMember,
                                isOffline = !isOnline,
                                openEventId = eventToOpen,
                                onEventOpened = { openEventId.value = null },
                                openListId = listToOpen,
                                onListOpened = { openListId.value = null },
                                openHelpRequestId = helpRequestToOpen,
                                onHelpRequestOpened = { openHelpRequestId.value = null },
                                openGoodNewsId = goodNewsToOpen,
                                onGoodNewsOpened = { openGoodNewsId.value = null },
                                openTripId = tripToOpen,
                                onTripOpened = { openTripId.value = null },
                                openWeeklyQuestionId = weeklyToOpen,
                                onWeeklyQuestionOpened = { openWeeklyQuestionId.value = null },
                                openSouvenir = souvenirToOpen,
                                onSouvenirOpened = { openSouvenir.value = false },
                                openPollId = pollToOpen,
                                onPollOpened = { openPollId.value = null },
                                openRecipeId = recipeToOpen,
                                onRecipeOpened = { openRecipeId.value = null },
                                openJoinMe = joinMeToOpen,
                                onJoinMeOpened = { openJoinMe.value = false },
                                openCapsuleId = capsuleToOpen,
                                onCapsuleOpened = { openCapsuleId.value = null },
                                openRecap = recapToOpen,
                                onRecapOpened = { openRecap.value = null },
                                openFeedback = feedbackToOpen,
                                onFeedbackOpened = { openFeedback.value = null },
                                openGoodDeals = goodDealsToOpen,
                                onGoodDealsOpened = { openGoodDeals.value = false },
                                openLendItemId = lendItemToOpen,
                                onLendItemOpened = { openLendItemId.value = null },
                                openAnnouncementId = announcementToOpen,
                                onAnnouncementOpened = { openAnnouncementId.value = null },
                                openGazette = gazetteToOpen,
                                onGazetteOpened = { openGazette.value = false },
                                sharedWish = wishToAdd,
                                onSharedWishOpened = { sharedWish.value = null },
                                sharedPhotos = photosToPublish,
                                sharedVideos = videosToPublish,
                                onSharedPhotosOpened = {
                                    sharedPhotos.value = null
                                    sharedVideos.value = null
                                },
                                openMemberId = memberToOpen,
                                onMemberOpened = { openMemberId.value = null },
                            )
                        }
                    }
                }
            }
        }
    }

    /** The app was already open (singleTop) when a notification was tapped. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    /** Each door of [intent] (see [deepLinks]) is opened once the member is signed in. */
    private fun open(intent: Intent) {
        // Plusieurs familles (récit 145): a notice of another family than the open one opens it first.
        val links = intent.deepLinks()
        if (links.isNotEmpty()) {
            val notice = intent.getStringExtra(FamiliaMessagingService.EXTRA_FAMILY_ID)
            val opened = OpenFamily.of(this)
            if (mustSwitchFor(notice, opened.familyId)) {
                opened.open(notice)
                restartOnFamily(this, intent.extras)
                return
            }
        }
        links.forEach { link ->
            when (link) {
                is DeepLink.Event -> openEventId.value = link.id
                is DeepLink.GiftList -> openListId.value = link.id
                is DeepLink.HelpRequest -> openHelpRequestId.value = link.id
                is DeepLink.GoodNews -> openGoodNewsId.value = link.id
                is DeepLink.Trip -> openTripId.value = link.traceDay?.let { fr.familia.app.feature.trips.trace.traceLink(link.id, it) }
                    ?: link.stepId?.let { fr.familia.app.feature.trips.step.stepLink(link.id, it) }
                    ?: link.id
                is DeepLink.GuestTrip -> openTripId.value = fr.familia.app.feature.trips.guest.guestTripLink(link.familyId, link.id)
                is DeepLink.WeeklyQuestion -> openWeeklyQuestionId.value = link.id
                DeepLink.Souvenir -> openSouvenir.value = true
                is DeepLink.Poll -> openPollId.value = link.id
                is DeepLink.Recipe -> openRecipeId.value = link.id
                DeepLink.JoinMe -> {
                    openJoinMe.value = true
                    TodayOpenRequest.ask()
                }
                is DeepLink.Capsule -> openCapsuleId.value = link.id
                is DeepLink.Recap -> openRecap.value = link.week
                is DeepLink.Member -> openMemberId.value = link.id
                is DeepLink.Feedback -> openFeedback.value = link.key
                DeepLink.GoodDeals -> openGoodDeals.value = true
                is DeepLink.LendItem -> openLendItemId.value = link.id
                is DeepLink.Announcement -> openAnnouncementId.value = link.id
                is DeepLink.GazetteThread -> {
                    GazetteThreadRequest.ask(link.id)
                    openGazette.value = true
                }
            }
        }
        intent.sharedWish()?.let { sharedWish.value = it }
        intent.sharedPhotos(packageName)?.let { sharedPhotos.value = it }
        intent.sharedVideos(packageName)?.let { sharedVideos.value = it }
    }
}

/** The scrims Android puts behind a 3-button navigation bar (the defaults of enableEdgeToEdge). */
private val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
