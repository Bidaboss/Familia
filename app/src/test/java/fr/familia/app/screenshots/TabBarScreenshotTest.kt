package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.navigation.ALL_ROUND_RISE
import fr.familia.app.core.navigation.AllFamiliaRound
import fr.familia.app.core.navigation.FamiliaTabBar
import fr.familia.app.core.navigation.TopLevelDestination
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The real bar of the bottom with the round « Tout Familia » (audit design du 21/12, ACC-119): the
 * captures only had a stand-in of words. At 100, 130 and 200 %, on 320 dp, for a child (« Mes
 * envies », the longest name) and in Contraste fort. Fictional names.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h200dp-xxhdpi")
class TabBarScreenshotTest {

    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("c", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, listOf("a"), null)

    @Test
    fun bar100() = capture("barre_du_bas_100")

    @Test
    @Config(fontScale = 1.3f)
    fun bar130() = capture("barre_du_bas_police_130")

    @Test
    @Config(fontScale = 2f)
    fun bar200() = capture("barre_du_bas_police_200")

    @Test
    @Config(qualifiers = "w412dp-h200dp-420dpi", fontScale = 1.3f)
    fun barPixel130() = capture("barre_du_bas_412dp_police_130")

    @Test
    @Config(qualifiers = "w412dp-h200dp-420dpi", fontScale = 2f)
    fun barPixel200() = capture("barre_du_bas_412dp_police_200")

    @Test
    @Config(qualifiers = "w320dp-h200dp-xxhdpi")
    fun bar320() = capture("barre_du_bas_320dp")

    @Test
    @Config(qualifiers = "w320dp-h200dp-xxhdpi", fontScale = 2f)
    fun bar320Large() = capture("barre_du_bas_320dp_police_200")

    @Test
    fun child100() = capture("barre_du_bas_enfant_100", me = child, on = TopLevelDestination.Gifts)

    @Test
    @Config(fontScale = 1.3f)
    fun child130() = capture("barre_du_bas_enfant_police_130", me = child, on = TopLevelDestination.Gifts)

    @Test
    @Config(fontScale = 2f)
    fun child200() = capture("barre_du_bas_enfant_police_200", me = child, on = TopLevelDestination.Gifts)

    @Test
    fun contrast() = capture("barre_du_bas_contraste", theme = FamiliaThemeId.HighContrast)

    private fun capture(
        name: String,
        me: Member = adult,
        on: TopLevelDestination = TopLevelDestination.Home,
        theme: FamiliaThemeId = FamiliaThemeId.Classic,
    ) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false, theme = theme) {
                Box(Modifier.fillMaxWidth()) {
                    Column {
                        Spacer(Modifier.height(ALL_ROUND_RISE))
                        FamiliaTabBar(TopLevelDestination.TABS, me, selected = { it == on }, onTab = {})
                    }
                    AllFamiliaRound(onClick = {}, modifier = Modifier.align(Alignment.TopCenter))
                }
            }
        }
    }
}
