package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.BodyFont
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.TitleFont
import fr.familia.app.feature.all.AllFamiliaSheet
import fr.familia.app.core.navigation.ALL_ROUND_RISE
import fr.familia.app.core.navigation.AllFamiliaRound
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.themeBackground
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import fr.familia.app.feature.all.AllModule
import fr.familia.app.feature.all.ModuleSpec
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.home.DayItem
import fr.familia.app.feature.home.DayOpen
import fr.familia.app.feature.home.DayTone
import fr.familia.app.feature.home.HomeActions
import fr.familia.app.feature.home.HomeDay
import fr.familia.app.feature.home.HomeR1bisActions
import fr.familia.app.feature.home.HomeR1bisScreen
import fr.familia.app.feature.home.HomeTodo
import fr.familia.app.feature.home.HomeUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/**
 * The banner « Ma journée » at the top of the gazette (piste B, 29/11), then Tout Familia. The whole
 * Accueil is in AccueilReelScreenshotTest; the old frise of R1 bis is gone (AUDIT-27, 18/12). Tout
 * Familia is a sheet since the feuille v2 (19/12).
 * Fictional data.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class R1bisScreenshotTest {

    private val today = LocalDate.of(2026, 11, 17)
    private val judo = TestFamily.event("judo", TestFamily.adult, date = today.plusDays(1)).copy(title = "Judo de Noé", time = LocalTime.of(17, 30))

    private val days = (0L until 7L).map { offset ->
        val date = today.plusDays(offset)
        HomeDay(
            date,
            when (offset) {
                0L -> listOf(DayItem(LocalTime.of(19, 0), "Quiz en famille", "Camille", "Quiz", DayTone.Organise, DayOpen.Event("quiz")))
                1L -> listOf(
                    DayItem(LocalTime.of(17, 30), "Judo de Noé", "Inès", "Judo", DayTone.Organise, DayOpen.Event("judo")),
                    DayItem(LocalTime.of(18, 0), "Porter les courses", "Sam", "Courses", DayTone.Organise, DayOpen.Event("courses")),
                )
                4L -> listOf(DayItem(null, "Anniversaire de Lou", null, "Lou", DayTone.Party, DayOpen.Birthday("lou")))
                else -> emptyList()
            },
        )
    }
    private val state = HomeUiState.Ready(today = today, todos = listOf(HomeTodo.Answer(judo)), days = days)

    private val modules = listOf(
        AllModule(ModuleSpec.Planning) {},
        AllModule(ModuleSpec.Polls, badge = 2) {},
        AllModule(ModuleSpec.Gifts) {},
        AllModule(ModuleSpec.Trips) {},
        AllModule(ModuleSpec.Recipes) {},
        AllModule(ModuleSpec.Challenges) {},
        AllModule(ModuleSpec.Albums, badge = 3) {},
        AllModule(ModuleSpec.Capsule) {},
        AllModule(ModuleSpec.WhoIsIt) {},
        // 4th round of « Se souvenir » (L'histoire sans fin, maquette T).
        AllModule(ModuleSpec.Tales) {},
    )

    /**
     * Tout Familia as a sheet over the gazette (feuille v2, 19/12): the sheet stops at the bar, the
     * round shows its ✕ above. The bar here is a stand-in with the 4 tabs of the app.
     */
    private fun all(open: Boolean = true, search: String? = null): @Composable () -> Unit = {
        val photo = LocalPhotoTheme.current
        Box(Modifier.fillMaxSize().then(if (photo == null) Modifier.themeBackground() else Modifier)) {
            if (photo != null) PhotoBackdrop(photo, remember { PhotoScroll() })
            Column(Modifier.padding(16.dp)) {
                Text("La gazette", style = MaterialTheme.typography.headlineSmall)
                Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(96.dp)) {
                    Text("Aujourd’hui", modifier = Modifier.padding(16.dp))
                }
            }
            AllFamiliaSheet(open = open, modules = modules, onClose = {}, barSpace = BAR, underRound = ALL_ROUND_RISE, startSearch = search)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Column {
                    Spacer(Modifier.height(ALL_ROUND_RISE))
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().height(BAR)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            listOf("Accueil", "Cadeaux", "", "Voyages", "Famille").forEach { tab ->
                                Text(tab, textAlign = TextAlign.Center, softWrap = false, maxLines = 1, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                AllFamiliaRound(news = if (open) 0 else 5, onClick = {}, open = open, modifier = Modifier.align(Alignment.TopCenter))
            }
        }
    }

    /** La gazette is the Accueil (récit 115): the banner « Ma journée » at its top (piste B, 29/11). */
    private fun gazette(open: Boolean, pinned: Boolean = false): @Composable () -> Unit = {
        Surface {
            HomeR1bisScreen(
                state, HomeActions(), HomeR1bisActions(),
                feed = { banner, pill ->
                    Column(Modifier.padding(16.dp)) {
                        if (pinned) pill?.invoke {} else banner()
                        Text("La gazette de la famille")
                    }
                },
                myDayOpen = open,
                onOpenChallenge = {},
            )
        }
    }

    @Test
    fun gazetteHome() = capture("gazette_ma_journee_repliee", content = gazette(open = false))

    @Test
    fun gazetteMyDay() = capture("gazette_ma_journee_depliee", content = gazette(open = true))

    @Test
    fun gazetteMyDayOnPhoto() = capture("gazette_ma_journee_depliee_lac", theme = FamiliaThemeId.Lake, content = gazette(open = true))

    /** The pill at the top while the gazette scrolls down, something waiting. */
    @Test
    fun gazettePill() = capture("gazette_ma_journee_pastille", content = gazette(open = false, pinned = true))

    @Test
    @Config(fontScale = 2f)
    fun gazetteMyDayFontScale200() = capture("gazette_ma_journee_depliee_police_200", content = gazette(open = true))

    @Test
    @Config(fontScale = 2f)
    fun gazetteHomeFontScale200() = capture("gazette_ma_journee_repliee_police_200", content = gazette(open = false))

    @Test
    @Config(fontScale = 1.3f)
    fun gazetteMyDayFontScale130() = capture("gazette_ma_journee_depliee_police_130", content = gazette(open = true))

    /** At rest: the round and its badge, the sheet closed. */
    @Test
    fun allFamiliaClosed() = capture("r1bis_tout_familia_fermee", theme = FamiliaThemeId.Lake, content = all(open = false))

    @Test
    fun allFamilia() = capture("r1bis_tout_familia", content = all())

    /** The cream sheet on the photo of the theme. */
    @Test
    fun allFamiliaLake() = capture("r1bis_tout_familia_lac", theme = FamiliaThemeId.Lake, content = all())

    /** Contraste fort: the surface and ink of the theme, the panels bordered. */
    @Test
    fun allFamiliaContrast() = capture("r1bis_tout_familia_contraste", theme = FamiliaThemeId.HighContrast, content = all())

    /** « ca »: Cadeaux and Capsule, the group S'organiser gone. */
    @Test
    fun allFamiliaSearch() = capture("r1bis_tout_familia_recherche_ca", content = all(search = "ca"))

    /** From 130 %: the whole height, 3 columns, larger rounds, the list scrolls. */
    @Test
    @Config(fontScale = 1.3f)
    fun allFamiliaFontScale130() = capture("r1bis_tout_familia_130", content = all())

    @Test
    @Config(fontScale = 1.3f)
    fun allFamiliaFontScale130Lake() = capture("r1bis_tout_familia_130_lac", theme = FamiliaThemeId.Lake, content = all())

    /** At 200 %: one line per module, the badge on the right. */
    @Test
    @Config(fontScale = 2f)
    fun allFamiliaFontScale200() = capture("r1bis_tout_familia_police_200", content = all())

    @Test
    @Config(fontScale = 2f)
    fun allFamiliaFontScale200Lake() = capture("r1bis_tout_familia_police_200_lac", theme = FamiliaThemeId.Lake, content = all())

    /** A small phone (360 × 740): everything holds without scrolling. */
    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun allFamiliaSmall() = capture("r1bis_tout_familia_petit", theme = FamiliaThemeId.Lake, content = all())

    /** A tablet: the sheet keeps 640 dp, centered. */
    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun allFamiliaTablet() = capture("r1bis_tout_familia_tablette", content = all())

    private companion object {
        /** The bar under the sheet: 64 dp of tabs and 8 of margin. */
        val BAR = 72.dp
    }

    private fun capture(
        name: String,
        theme: FamiliaThemeId = FamiliaThemeId.Classic,
        titleFont: TitleFont = TitleFont.Round,
        bodyFont: BodyFont = BodyFont.Normal,
        content: @Composable () -> Unit,
    ) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false, theme = theme, seeds = true, titleFont = titleFont, bodyFont = bodyFont) { content() }
        }
    }
}
