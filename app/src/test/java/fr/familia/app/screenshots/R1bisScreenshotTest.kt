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
import fr.familia.app.feature.all.AllFamiliaScreen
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
 * The R1 bis presentation (spec DESIGN du 17/11): the Accueil in Classique with its « pépins », in the
 * two dark themes (Arcade, Cosmos), at 200 % font size and on a tablet, then Tout Familia. Fictional data.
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

    private val home: @Composable () -> Unit = {
        Surface { HomeR1bisScreen(state, HomeActions(), HomeR1bisActions(), allBadge = 2) }
    }

    private val all: @Composable () -> Unit = {
        Surface {
            AllFamiliaScreen(
                listOf(
                    AllModule(ModuleSpec.Planning) {},
                    AllModule(ModuleSpec.Polls, badge = 2) {},
                    AllModule(ModuleSpec.Gifts) {},
                    AllModule(ModuleSpec.Trips) {},
                    AllModule(ModuleSpec.Recipes) {},
                    AllModule(ModuleSpec.Challenges) {},
                    AllModule(ModuleSpec.Albums, badge = 3) {},
                    AllModule(ModuleSpec.Capsule) {},
                    AllModule(ModuleSpec.WhoIsIt) {},
                ),
                onBack = {},
            )
        }
    }

    @Test
    fun homeClassic() = capture("r1bis_accueil_classique", content = home)

    @Test
    fun homeLake() = capture("r1bis_accueil_lac", theme = FamiliaThemeId.Lake, content = home)

    @Test
    fun homeSunset() = capture("r1bis_accueil_coucher", theme = FamiliaThemeId.Sunset, content = home)

    /** Lac de montagne and Coucher de soleil at 130 %, with the two other fonts (récit 113, DESIGN-45 and 46). */
    @Test
    @Config(fontScale = 1.3f)
    fun homeLakeFontScale130() = capture("r1bis_accueil_lac_130", theme = FamiliaThemeId.Lake, titleFont = TitleFont.Elegant, bodyFont = BodyFont.Legible, content = home)

    @Test
    @Config(fontScale = 1.3f)
    fun homeSunsetFontScale130() = capture("r1bis_accueil_coucher_130", theme = FamiliaThemeId.Sunset, titleFont = TitleFont.Sober, bodyFont = BodyFont.Legible, content = home)

    /** AUDIT-1 (17/12): Classique at 130 %, « Tout le planning » goes under the title of the day. */
    @Test
    @Config(fontScale = 1.3f)
    fun homeClassicFontScale130() = capture("r1bis_accueil_classique_130", content = home)

    /** AUDIT-1 (17/12): a long title of the day (« Aujourd'hui, mercredi 30 septembre ») at 130 %. */
    @Test
    @Config(fontScale = 1.3f)
    fun homeLongDayFontScale130() = capture("r1bis_accueil_titre_long_130") {
        val long = LocalDate.of(2026, 9, 30)
        val shifted = state.copy(today = long, days = days.mapIndexed { i, day -> day.copy(date = long.plusDays(i.toLong())) })
        Surface { HomeR1bisScreen(shifted, HomeActions(), HomeR1bisActions(), allBadge = 2) }
    }

    @Test
    @Config(fontScale = 2f)
    fun homeFontScale200() = capture("r1bis_accueil_police_200", content = home)

    @Test
    @Config(qualifiers = "w960dp-h600dp-xhdpi")
    fun homeTablet() = capture("r1bis_accueil_tablette", content = home)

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

    @Test
    fun allFamilia() = capture("r1bis_tout_familia", content = all)

    /** The tiles of cream glass on the photo of the theme (refonte en tuiles, 01/12). */
    @Test
    fun allFamiliaLake() = capture("r1bis_tout_familia_lac", theme = FamiliaThemeId.Lake, content = all)

    /** From 130 %, one tile a line at full width. */
    @Test
    @Config(fontScale = 1.3f)
    fun allFamiliaFontScale130() = capture("r1bis_tout_familia_130", theme = FamiliaThemeId.Lake, content = all)

    @Test
    @Config(fontScale = 2f)
    fun allFamiliaFontScale200() = capture("r1bis_tout_familia_police_200", content = all)

    /** A tall phone (900 dp): the 5 lines of tiles share the height (spec du 05/12). */
    @Test
    @Config(qualifiers = "w360dp-h900dp-xxhdpi")
    fun allFamiliaTall() = capture("r1bis_tout_familia_grand", theme = FamiliaThemeId.Lake, content = all)

    /** A small phone (640 dp): no stretch, tiles of 76 dp and the screen scrolls. */
    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun allFamiliaSmall() = capture("r1bis_tout_familia_petit", theme = FamiliaThemeId.Lake, content = all)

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
