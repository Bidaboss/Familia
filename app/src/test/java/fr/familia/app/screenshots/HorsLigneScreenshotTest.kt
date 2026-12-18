package fr.familia.app.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.navigation.FamiliaApp
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.welcome.OpeningStyle
import fr.familia.app.core.welcome.WelcomePreferences
import fr.familia.app.feature.onboarding.OnboardingPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * AUDIT-27 (REG-48, 18/12): the offline band over the Accueil and its tabs, at 100 and 200 %. Before,
 * the capture showed the tutorial (« 1 sur 6 »): the tutorial and the welcome are marked seen on this
 * phone. Without Firebase the Accueil keeps loading and its waiting shapes move forever, so the clock
 * moves only when told to and the capture is taken after one second, as on a phone (see
 * ExportProgressScreenshotTest).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class HorsLigneScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val member = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, true, emptyList(), null)

    @Test
    fun offlineLight() = capture("hors_ligne_clair")

    @Test
    @Config(fontScale = 2f)
    fun offlineFontScale200() = capture("hors_ligne_police_200")

    private fun capture(name: String) {
        val context = RuntimeEnvironment.getApplication()
        OnboardingPreferences(context).markSeen()
        WelcomePreferences(context).style = OpeningStyle.None
        compose.mainClock.autoAdvance = false
        compose.setContent { FamiliaTheme { FamiliaApp(container = null, currentMember = member, isOffline = true) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}
