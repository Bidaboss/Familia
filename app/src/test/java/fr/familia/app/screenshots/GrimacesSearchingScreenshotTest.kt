package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.feature.feed.publish.GrimaceActions
import fr.familia.app.feature.feed.publish.GrimaceEditor
import fr.familia.app.feature.feed.publish.GrimaceEditorScreen
import fr.familia.app.feature.feed.publish.PhotoGrimaces
import fr.familia.app.feature.feed.publish.PostEditUiState
import fr.familia.app.feature.feed.publish.PostForm
import fr.familia.app.feature.feed.publish.SheetCream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The editor of the grimaces while it searches the faces (récit 160). Its waiting turns forever: captured
 * like the other screens (GrimacesScreenshotTest), the capture waited for it to stop, took 18 to 31 minutes
 * of the CI and filled the memory of its fork, which made the next test fail (OutOfMemoryError, 21/12).
 * Here the clock moves only when told to, as in ExportProgressScreenshotTest.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class GrimacesSearchingScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val actions = GrimaceActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private val photos = listOf("content://dessin/1", "content://dessin/2")

    @Test
    fun searching() {
        val state = PostEditUiState.Editing(
            PostForm(text = "Le goûter du dimanche !", photos = photos),
            null, me, emptyList(),
            grimaces = mapOf(photos[0] to PhotoGrimaces(scan = null, outfit = GrimaceOutfit())),
            grimaceEditor = GrimaceEditor(photos[0]),
        )
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize().background(SheetCream)) { PaperTheme { GrimaceEditorScreen(state, state.grimaceEditor!!, actions) } }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/grimaces_recherche.png")
    }
}
