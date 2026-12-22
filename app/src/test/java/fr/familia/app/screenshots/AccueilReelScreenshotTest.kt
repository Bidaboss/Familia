package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.navigation.AccountButton
import fr.familia.app.core.navigation.TabTopBar
import fr.familia.app.core.navigation.TopLevelDestination
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.LocalPhotoInk
import fr.familia.app.core.theme.accueilInk
import fr.familia.app.core.theme.themeBackground
import fr.familia.app.feature.defis.DefiDayLine
import fr.familia.app.feature.firststeps.FirstStep
import fr.familia.app.feature.firststeps.FirstStepLine
import fr.familia.app.feature.firststeps.FirstStepsCard
import fr.familia.app.feature.firststeps.firstStepsLine
import fr.familia.app.feature.feed.AlbumFeedCard
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedAlbum
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.WishesDay
import fr.familia.app.feature.feed.WishesFeedCard
import fr.familia.app.feature.home.DayItem
import fr.familia.app.feature.home.DayOpen
import fr.familia.app.feature.home.DayTone
import fr.familia.app.feature.home.HomeActions
import fr.familia.app.feature.home.HomeDay
import fr.familia.app.feature.home.HomeGazette
import fr.familia.app.feature.home.HomeR1bisActions
import fr.familia.app.feature.home.HomeR1bisScreen
import fr.familia.app.feature.home.HomeTodo
import fr.familia.app.feature.home.HomeUiState
import fr.familia.app.feature.home.MyDayBanner
import fr.familia.app.feature.home.travelLine
import fr.familia.app.feature.trips.now.NowTravelling
import fr.familia.app.feature.trips.now.TripDeparture
import fr.familia.app.feature.home.PhotoHomeHeader
import fr.familia.app.feature.yearago.MemoryAlbum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * AUDIT-27 (ACC-04, 18/12): the Accueil as members see it, not the old frise of the week. The header
 * (« Bonjour » on the photo), the banner « À la une », then the start of the gazette, built with the
 * same calls as HomeRoute: HomeR1bisScreen with its feed, HomeGazette and PhotoHomeHeader. In
 * « Contraste fort » (the only Accueil without a photo that a member can choose, ACC-105) and on the photo themes, at 100, 130 and 200 %, plus the banner unfolded.
 * Robolectric loads no photo: the photo themes show the gradient of their two colors, as on a phone
 * before the photo is there. Fictional family.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AccueilReelScreenshotTest {

    private val today = LocalDate.of(2026, 12, 4)
    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("b", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(adult, child))

    private val dinner = Event(
        "e1", "Repas de fête", today.plusDays(1), LocalTime.of(19, 30), "Chez Noé", null,
        EventTarget.ForFamily, "a", "Camille", createdAt = Instant.parse("2026-12-03T09:00:00Z"),
    )

    private val days = (0L until 7L).map { offset ->
        val date = today.plusDays(offset)
        HomeDay(
            date,
            when (offset) {
                0L -> listOf(DayItem(LocalTime.of(17, 30), "Judo de Noé", "Camille", "Judo", DayTone.Organise, DayOpen.Event("judo")))
                3L -> listOf(DayItem(null, "Lou", null, "Lou", DayTone.Party, DayOpen.Birthday("lou")))
                else -> emptyList()
            },
        )
    }

    private val state = HomeUiState.Ready(today = today, todos = listOf(HomeTodo.Answer(dinner)), days = days)

    private val defi = DefiDayLine("Défi du mois : Le mois de Noël", "3 / 9 · encore 27 jours")

    private fun feed(): FeedState {
        val album = FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Event, "e0", "Goûter d'automne"), "events/e0", today)
        val photos = (1..9).map { AlbumPhoto("events/e0", "a", "Camille", it, Instant.parse("2026-12-04T15:54:00Z")) }
        val wishes = WishesDay("l1", "b", today, listOf("Fusée en briques", "Toupie lumineuse", "Casque de vélo"), Instant.parse("2026-12-04T17:48:00Z"))
        return FeedState(
            cards = listOf(
                EventFeedCard(dinner, canAnswer = false, rsvps = null, comments = null),
                AlbumFeedCard(album, today, photos),
                WishesFeedCard(wishes),
            ),
            context = FeedContext(adult, family, today, false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(Threads, null, adult, false),
        )
    }

    private object Threads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(GazetteThread(reactions = mapOf("a" to "🎉"), commentCount = 1))
        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    /** The round of my photo at the top right, as the app draws it (the color of the member keeps a white initial at 4.5:1). */
    @Composable
    private fun Avatar() = AccountButton(adult) {}

    /** The Accueil of HomeRoute: on the photo of [theme] with its header, or under the title bar of « Contraste fort ». */
    @OptIn(ExperimentalMaterial3Api::class)
    private fun home(theme: FamiliaThemeId, open: Boolean = false, travel: Boolean = false): @Composable () -> Unit = {
        val onPhoto = theme.isPhoto
        val scroll = remember { PhotoScroll() }
        val header: (@Composable (summary: (@Composable () -> Unit)?) -> Unit)? = if (onPhoto) {
            { summary -> PhotoHomeHeader(firstName = adult.firstName, today = today, avatar = { Avatar() }, summary = summary) }
        } else {
            null
        }
        // As HomeNavigation and FamiliaApp: Manga without veil, its texts in ink.
        val ink = if (onPhoto) accueilInk() else null
        Box(if (onPhoto) Modifier.fillMaxSize() else Modifier.fillMaxSize().themeBackground()) {
            if (onPhoto) PhotoBackdrop(theme, scroll, veil = ink == null)
            CompositionLocalProvider(LocalPhotoInk provides ink) {
            Column {
            // Without a photo, the title bar of FamiliaApp says « Bonjour » and holds « ? » and my photo.
            if (!onPhoto) TabTopBar(TopLevelDestination.Home, adult, onAccount = {}, greeting = stringResource(R.string.home_r1_greeting, adult.firstName))
            HomeR1bisScreen(
                state, HomeActions(), HomeR1bisActions(),
                feed = { banner, pill -> HomeGazette(feed(), header, banner, onPublish = {}, pinned = pill) },
                myDayOpen = open,
                onOpenChallenge = {},
                defiLine = defi,
                travelLine = if (travel) travelLine(TripDeparture("t1", "Vacances d'hiver", "Clairval", tomorrow = true), null, {}, {}) else null,
                firstStepsLine = if (travel) firstStepsLine(steps, onStep = {}, onDismiss = {}) else null,
            )
            }
            }
        }
    }

    @Test
    fun highContrast() = capture("accueil_reel_contraste", FamiliaThemeId.HighContrast)

    @Test
    @Config(fontScale = 1.3f)
    fun highContrastFontScale130() = capture("accueil_reel_contraste_police_130", FamiliaThemeId.HighContrast)

    @Test
    @Config(fontScale = 2f)
    fun highContrastFontScale200() = capture("accueil_reel_contraste_police_200", FamiliaThemeId.HighContrast)

    /** The banner unfolded: the answer, then the next thing and the défi, then « Tout voir dans le Planning ». */
    @Test
    fun highContrastUnfolded() = capture("accueil_reel_contraste_deplie", FamiliaThemeId.HighContrast, open = true)

    @Test
    fun lake() = capture("accueil_reel_lac", FamiliaThemeId.Lake)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun lakeNarrow() = capture("accueil_reel_lac_320dp_police_130", FamiliaThemeId.Lake)

    @Test
    @Config(fontScale = 1.3f)
    fun lakeFontScale130() = capture("accueil_reel_lac_police_130", FamiliaThemeId.Lake)

    @Test
    @Config(fontScale = 2f)
    fun lakeFontScale200() = capture("accueil_reel_lac_police_200", FamiliaThemeId.Lake)

    @Test
    fun lakeUnfolded() = capture("accueil_reel_lac_deplie", FamiliaThemeId.Lake, open = true)

    @Test
    fun christmas() = capture("accueil_reel_noel", FamiliaThemeId.Christmas)

    @Test
    @Config(fontScale = 1.3f)
    fun christmasFontScale130() = capture("accueil_reel_noel_police_130", FamiliaThemeId.Christmas)

    @Test
    @Config(fontScale = 2f)
    fun christmasFontScale200() = capture("accueil_reel_noel_police_200", FamiliaThemeId.Christmas)

    /*
     * Thèmes spéciaux (DESIGN-3 du 20/12): the same Accueil, only the background, the colors, the title
     * font and the greeting change. Their picture is in the app, so it shows here too.
     */
    @Test
    fun fox() = capture("accueil_reel_s_renard", FamiliaThemeId.AnimalFox)

    @Test
    @Config(fontScale = 1.3f)
    fun foxFontScale130() = capture("accueil_reel_s_renard_police_130", FamiliaThemeId.AnimalFox)

    @Test
    @Config(fontScale = 2f)
    fun foxFontScale200() = capture("accueil_reel_s_renard_police_200", FamiliaThemeId.AnimalFox)

    @Test
    fun redPanda() = capture("accueil_reel_s_panda_roux", FamiliaThemeId.AnimalRedPanda)

    @Test
    fun otter() = capture("accueil_reel_s_loutre", FamiliaThemeId.AnimalOtter)

    @Test
    fun snowFox() = capture("accueil_reel_s_renard_neige", FamiliaThemeId.AnimalSnowFox)

    @Test
    fun pirate() = capture("accueil_reel_s_piraterie", FamiliaThemeId.Pirate)

    @Test
    @Config(fontScale = 1.3f)
    fun pirateFontScale130() = capture("accueil_reel_s_piraterie_police_130", FamiliaThemeId.Pirate)

    @Test
    @Config(fontScale = 2f)
    fun pirateFontScale200() = capture("accueil_reel_s_piraterie_police_200", FamiliaThemeId.Pirate)

    @Test
    fun dbz() = capture("accueil_reel_s_dbz", FamiliaThemeId.Dbz)

    @Test
    @Config(fontScale = 1.3f)
    fun dbzFontScale130() = capture("accueil_reel_s_dbz_police_130", FamiliaThemeId.Dbz)

    @Test
    @Config(fontScale = 2f)
    fun dbzFontScale200() = capture("accueil_reel_s_dbz_police_200", FamiliaThemeId.Dbz)

    @Test
    fun manga() = capture("accueil_reel_s_manga", FamiliaThemeId.Manga)

    @Test
    @Config(fontScale = 1.3f)
    fun mangaFontScale130() = capture("accueil_reel_s_manga_police_130", FamiliaThemeId.Manga)

    @Test
    @Config(fontScale = 2f)
    fun mangaFontScale200() = capture("accueil_reel_s_manga_police_200", FamiliaThemeId.Manga)

    @Test
    fun toothless() = capture("accueil_reel_s_krokmou", FamiliaThemeId.Toothless)

    @Test
    @Config(fontScale = 1.3f)
    fun toothlessFontScale130() = capture("accueil_reel_s_krokmou_police_130", FamiliaThemeId.Toothless)

    @Test
    @Config(fontScale = 2f)
    fun toothlessFontScale200() = capture("accueil_reel_s_krokmou_police_200", FamiliaThemeId.Toothless)

    @Test
    fun pirateUnfolded() = capture("accueil_reel_s_piraterie_deplie", FamiliaThemeId.Pirate, open = true)

    /*
     * AUDIT-28 (18/12): the departure of tomorrow and « Mes premiers pas » are lines of the banner,
     * after the event and before the défi, then the first steps last. Not answers: the red count stays 1.
     */
    private val steps = FirstStepsCard.Steps(
        listOf(FirstStepLine(FirstStep.Photo, done = true), FirstStepLine(FirstStep.Tastes, done = false), FirstStepLine(FirstStep.Reaction, done = false)),
    )

    @Test
    fun travelUnfolded() = capture("accueil_reel_bandeau_depart", FamiliaThemeId.HighContrast, open = true, travel = true)

    @Test
    @Config(fontScale = 1.3f)
    fun travelUnfoldedFontScale130() = capture("accueil_reel_bandeau_depart_police_130", FamiliaThemeId.HighContrast, open = true, travel = true)

    @Test
    @Config(fontScale = 2f)
    fun travelUnfoldedFontScale200() = capture("accueil_reel_bandeau_depart_police_200", FamiliaThemeId.HighContrast, open = true, travel = true)

    @Test
    fun travelUnfoldedLake() = capture("accueil_reel_bandeau_depart_lac", FamiliaThemeId.Lake, open = true, travel = true)

    /** The trip under way: « 🧳 En voyage : Corse · Jour 3 · Voir ». */
    @Test
    fun travellingLine() {
        captureRoboImage("build/outputs/roborazzi/accueil_reel_bandeau_en_voyage.png") {
            FamiliaTheme(darkTheme = false, seeds = true) {
                val line = travelLine(null, NowTravelling("t1", "Corse", listOf("Inès"), withMe = true, day = 3), {}, {})
                Box(Modifier.fillMaxSize().themeBackground()) {
                    MyDayBanner(emptyList(), listOfNotNull(line), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
                }
            }
        }
    }

    private fun capture(name: String, theme: FamiliaThemeId, open: Boolean = false, travel: Boolean = false) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false, theme = theme, seeds = true) { home(theme, open, travel)() }
        }
    }
}
