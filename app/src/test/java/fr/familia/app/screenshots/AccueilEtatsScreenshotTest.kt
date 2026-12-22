package fr.familia.app.screenshots

import fr.familia.app.feature.families.FamilyOpenedMessage
import fr.familia.app.feature.families.FamilySwitch
import fr.familia.app.core.family.FamilyCard
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieCompositionFactory
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.R
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.LocalPhotoInk
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.accueilInk
import fr.familia.app.core.whatsnew.ShownCard
import fr.familia.app.core.whatsnew.WhatsNewCard
import fr.familia.app.core.whatsnew.WhatsNewRelease
import fr.familia.app.core.whatsnew.WhatsNewSheetColor
import fr.familia.app.core.whatsnew.WhatsNewSheetContent
import fr.familia.app.feature.defis.DefiDayLine
import fr.familia.app.feature.defis.tree.DefiAnimal
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.firststeps.FirstStepsCard
import fr.familia.app.feature.firststeps.FirstStepLine
import fr.familia.app.feature.firststeps.FirstStep
import fr.familia.app.feature.firststeps.firstStepsLine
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
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.home.MyDayPill
import fr.familia.app.feature.home.PhotoHomeHeader
import fr.familia.app.feature.home.travelLine
import fr.familia.app.feature.onboarding.OnboardingScreen
import fr.familia.app.feature.onboarding.onboardingPages
import fr.familia.app.feature.secrets.RainKind
import fr.familia.app.feature.secrets.SecretFrame
import fr.familia.app.feature.secrets.SecretShow
import fr.familia.app.feature.trips.now.NowTravelling
import fr.familia.app.feature.update.UpdateReadyBanner
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * The Accueil in the states AccueilReelScreenshotTest leaves out (audit design du 21/12, « Captures
 * manquantes » de l'Accueil): a small phone, a tablet, the banner unfolded on the special themes, the
 * trip under way and « Bravo » on a photo, the pill once scrolled, the surprises over the real
 * Accueil, the pages of the tuto and the news of the 20/12. Fictional family.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AccueilEtatsScreenshotTest {

    private val today = LocalDate.of(2026, 12, 4)
    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("b", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(adult, child))
    private val dinner = Event(
        "e1", "Repas de fête", today.plusDays(1), LocalTime.of(19, 30), "Chez Noé", null,
        EventTarget.ForFamily, "a", "Camille", createdAt = Instant.parse("2026-12-03T09:00:00Z"),
    )
    private val days = (0L until 7L).map { offset ->
        HomeDay(
            today.plusDays(offset),
            if (offset == 0L) listOf(DayItem(LocalTime.of(17, 30), "Judo de Noé", "Camille", "Judo", DayTone.Organise, DayOpen.Event("judo"))) else emptyList(),
        )
    }
    private val state = HomeUiState.Ready(today = today, todos = listOf(HomeTodo.Answer(dinner)), days = days)
    private val feed = FeedState(
        cards = listOf(EventFeedCard(dinner, canAnswer = false, rsvps = null, comments = null)),
        context = FeedContext(adult, family, today, false),
        unseen = 0,
        canLoadMore = false,
        onMore = {},
        onSeen = {},
    )

    /** The Accueil on the photo of a theme, as HomeRoute builds it. */
    @Composable
    private fun Home(theme: FamiliaThemeId, open: Boolean = false, travel: MyDayLine? = null, first: MyDayLine? = null, families: FamilySwitch? = null) {
        val scroll = remember { PhotoScroll() }
        val ink = accueilInk()
        Box(Modifier.fillMaxSize()) {
            PhotoBackdrop(theme, scroll, veil = ink == null)
            CompositionLocalProvider(LocalPhotoInk provides ink) {
                HomeR1bisScreen(
                    state, HomeActions(), HomeR1bisActions(),
                    feed = { banner, pill ->
                        HomeGazette(
                            feed,
                            { summary -> PhotoHomeHeader(firstName = adult.firstName, today = today, avatar = { Avatar() }, summary = summary, familySwitch = families) },
                            banner, onPublish = {}, pinned = pill,
                        )
                    },
                    myDayOpen = open,
                    onOpenChallenge = {},
                    defiLine = DefiDayLine("Défi du mois : Le mois de Noël", "3 / 9 · encore 27 jours"),
                    travelLine = travel,
                    firstStepsLine = first,
                )
            }
            families?.let { FamilyOpenedMessage(it, Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 84.dp)) }
        }
    }

    @Composable
    private fun Avatar() {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFE8875A)), contentAlignment = Alignment.Center) {
            Text("C", color = Color.White)
        }
    }

    private fun home(name: String, theme: FamiliaThemeId, looks: List<Look>, open: Boolean = false) =
        captureLooks(name, looks = looks, theme = theme) { Home(theme, open) }

    // Several families (AUDIT-39, FAM-28).
    private val martin = FamilyCard("racine", "Famille Martin", 3)
    private val bernard = FamilyCard("f2", "Famille Bernard", 9)
    private val petit = FamilyCard("f3", "Famille Petit", 6)

    @Test
    fun twoFamilies() = captureLooks("accueil_deux_familles") {
        Home(FamiliaThemeId.Alps, families = FamilySwitch(martin, listOf(martin, bernard)) {})
    }

    @Test
    fun twoFamiliesFirstTime() = captureLooks("accueil_deux_familles_premiere_fois") {
        Home(FamiliaThemeId.Alps, families = FamilySwitch(martin, listOf(martin, bernard), firstTime = true) {})
    }

    @Test
    fun threeFamiliesFirstTime() = captureLooks("accueil_trois_familles_premiere_fois") {
        Home(FamiliaThemeId.Alps, families = FamilySwitch(bernard, listOf(martin, bernard, petit), firstTime = true) {})
    }

    @Test
    fun familyOpened() = captureLooks("accueil_famille_ouverte") {
        Home(FamiliaThemeId.Alps, families = FamilySwitch(bernard, listOf(martin, bernard), left = martin) {})
    }

    @Test
    fun smallPhone() = home("accueil_etat_petit_ecran", FamiliaThemeId.Alps, listOf(Look.Narrow))

    @Test
    @Config(qualifiers = "w840dp-h1100dp-xhdpi")
    fun tablet() = captureRoboImage("build/outputs/roborazzi/accueil_etat_tablette.png") {
        FamiliaTheme(theme = FamiliaThemeId.Alps, seeds = true) { Home(FamiliaThemeId.Alps) }
    }

    @Test
    fun largeTextOnTheAnimals() {
        val large = listOf(Look.Text130, Look.Text200)
        home("accueil_etat_loutre", FamiliaThemeId.AnimalOtter, large)
        home("accueil_etat_panda_roux", FamiliaThemeId.AnimalRedPanda, large)
    }

    @Test
    fun bannerUnfolded() = listOf(
        "manga" to FamiliaThemeId.Manga,
        "dbz" to FamiliaThemeId.Dbz,
        "krokmou" to FamiliaThemeId.Toothless,
        "noel" to FamiliaThemeId.Christmas,
    ).forEach { (name, theme) -> home("accueil_etat_${name}_deplie", theme, listOf(Look.Normal), open = true) }

    @Test
    fun travelling() = captureLooks("accueil_etat_en_voyage", theme = FamiliaThemeId.Alps) {
        Home(FamiliaThemeId.Alps, open = true, travel = travelLine(null, NowTravelling("t1", "Corse", listOf("Inès"), withMe = true, day = 3), {}, {}))
    }

    @Test
    fun firstStepsToDo() = captureLooks("accueil_etat_premiers_pas", theme = FamiliaThemeId.Alps) {
        val lines = listOf(FirstStepLine(FirstStep.Photo, done = true), FirstStepLine(FirstStep.Tastes, done = false), FirstStepLine(FirstStep.Reaction, done = false))
        Home(FamiliaThemeId.Alps, open = true, first = firstStepsLine(FirstStepsCard.Steps(lines), onStep = {}, onDismiss = {}))
    }

    @Test
    fun firstStepsDone() = captureLooks("accueil_etat_premiers_pas_bravo", theme = FamiliaThemeId.Alps) {
        Home(FamiliaThemeId.Alps, open = true, first = firstStepsLine(FirstStepsCard.Bravo, onStep = {}, onDismiss = {}))
    }

    /** « À la une · 1 à répondre », stuck at the top once the banner is out of the screen. */
    @Test
    fun pillOnThePhoto() = captureLooks("accueil_etat_pastille", height = 160, theme = FamiliaThemeId.Alps) {
        Box(Modifier.fillMaxSize()) {
            PhotoBackdrop(FamiliaThemeId.Alps, remember { PhotoScroll() }, veil = true)
            MyDayPill(1, onClick = {}, Modifier.align(Alignment.Center))
        }
    }

    /** The surprises where they play: do they hide « À la une » or « ＋ Publier »? */
    @Test
    fun surprisesOverTheAccueil() {
        fun over(name: String, show: SecretShow, progress: Float) = captureLooks(name, looks = listOf(Look.Normal), theme = FamiliaThemeId.Alps) {
            val context = LocalContext.current
            val santa = remember { LottieCompositionFactory.fromRawResSync(context, R.raw.secret_santa_unicorn).value }
            Box(Modifier.fillMaxSize()) {
                Home(FamiliaThemeId.Alps)
                SecretFrame(show, progress, still = false, logo = Offset(140f, 300f), santa = santa)
            }
        }
        over("accueil_etat_surprise_neige", SecretShow.Rain(RainKind.Snow, DefiAnimal.PENGUIN, 7), 0.45f)
        over("accueil_etat_surprise_pere_noel", SecretShow.Santa, 0.5f)
        over("accueil_etat_surprise_fleurs", SecretShow.Bloom(3), 0.65f)
        over("accueil_etat_surprise_tournis", SecretShow.Dizzy, 0.3f)
    }

    /** « Installer », just above the tabs, with « ＋ Publier » behind (ACC-08). */
    @Test
    fun updateReadyBanner() = captureLooks("accueil_etat_bandeau_installer", theme = FamiliaThemeId.Alps) {
        Box(Modifier.fillMaxSize()) {
            Home(FamiliaThemeId.Alps)
            UpdateReadyBanner(onInstall = {}, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }

    @Test
    fun onboarding() {
        fun page(index: Int, looks: List<Look>) = captureLooks("tuto_page_${index + 1}", looks = looks) {
            Surface { OnboardingScreen(onboardingPages(true), index, notificationsAllowed = false, {}, {}, {}, {}) }
        }
        page(0, listOf(Look.Text200, Look.Narrow))
        listOf(1, 2, 4).filter { it < onboardingPages(true).size }.forEach { page(it, listOf(Look.Normal, Look.Text200)) }
    }

    /** The cards of docs/whats-new/2026-12-20.json, with their real length. */
    @Test
    fun news() {
        val release = WhatsNewRelease(
            "2026-12-20", 300, "1.300",
            listOf(
                WhatsNewCard("histoire-sans-fin", "L'histoire sans fin", "Chacun écrit une phrase, personne ne voit le début, et au bout de sept jours la famille découvre l'histoire entière."),
                WhatsNewCard("grimaces-photos", "Des grimaces sur les photos", "Avant de publier, ajoute un nez de clown, une moustache ou des oreilles de chat : ta photo d'origine est gardée."),
                WhatsNewCard("themes-speciaux", "De nouveaux thèmes pour l'appli", "Dragon Ball, manga, animaux et dragon sympa : choisis ton thème dans les réglages d'apparence.", open = "appearance"),
            ),
        )
        captureLooks("quoi_de_neuf_2012") {
            Surface(color = WhatsNewSheetColor) {
                WhatsNewSheetContent(release.cards.map { ShownCard(it, release) }, child = false, onGo = {}, onLater = {}, onTry = {})
            }
        }
    }
}
