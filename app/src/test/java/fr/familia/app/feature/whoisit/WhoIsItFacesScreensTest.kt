package fr.familia.app.feature.whoisit

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.album.PhotoSource
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.albums.AlbumPhotoViewer
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screens 4 to 6 of the maquette of the 30/12: judge, read, and the names in the album. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi", application = Application::class)
class WhoIsItFacesScreensTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the author judges an answer and keeps a name, each said in words`() {
        val judged = mutableListOf<Any?>()
        val actions = WhoIsItActions(onJudge = { face, key, right -> judged.add(listOf(face, key, right)) }, onKeep = { face, key -> judged.add(listOf(face, key)) })
        compose.setContent { FamiliaTheme { WhoIsItPostScreen(previewWhoIsItJudged(revealed = false), actions, {}, {}) } }
        compose.onNodeWithContentDescription("Bonne réponse, Mamie Jeanne").performScrollTo().assertIsSelected()
        compose.onNodeWithContentDescription("Bonne réponse, La maman de Paul").performScrollTo().performClick()
        compose.onNodeWithText("Personne ne sait").performScrollTo().performClick()
        assertEquals(listOf<Any?>(listOf(0, "t:la maman de paul", true), listOf(3, null)), judged)
    }

    @Test
    fun `leaving asks first when something is not validated`() {
        var closed = 0
        compose.setContent { FamiliaTheme { WhoIsItPostScreen(previewWhoIsItJudged(revealed = false).copy(unsaved = true), WhoIsItActions(onCloseJudging = { closed++ }), {}, {}) } }
        compose.onNodeWithContentDescription("Retour").performClick()
        assertEquals(0, closed)
        compose.onNodeWithText("Partir").performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
    }

    @Test
    fun `once revealed a touch on someone opens what they said of each face`() {
        compose.setContent { FamiliaTheme { WhoIsItPostScreen(previewWhoIsItJudged(revealed = true), WhoIsItActions(), {}, {}) } }
        compose.onNodeWithText("Noé").performScrollTo().performClick()
        // Never judged by the author.
        compose.onNodeWithText("À valider").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/qui_est_ce_visages_reponses.png")
    }

    @Test
    fun `the numbers leave the photo to see it whole, at the button or at a touch on the photo`() {
        compose.setContent { FamiliaTheme { WhoIsItPostScreen(previewWhoIsItFaces(answered = false), WhoIsItActions(), {}, {}) } }
        val first = compose.onNodeWithContentDescription("Visage 2, sans nom")
        first.assertExists()
        compose.onNodeWithText("Cacher les numéros").performScrollTo().performClick()
        first.assertDoesNotExist()
        captureScreenRoboImage("build/outputs/roborazzi/qui_est_ce_visages_caches.png")
        compose.onNodeWithText("Voir les numéros").performClick()
        first.assertExists()
        // Beside the faces, on the photo itself.
        val photo = compose.onNodeWithTag(FACE_PHOTO_TAG)
        photo.performTouchInput { click(Offset(width * 0.05f, height * 0.05f)) }
        compose.mainClock.advanceTimeBy(1_000)
        first.assertDoesNotExist()
        photo.performTouchInput { click(Offset(width * 0.05f, height * 0.05f)) }
        compose.mainClock.advanceTimeBy(1_000)
        first.assertExists()
        captureScreenRoboImage("build/outputs/roborazzi/qui_est_ce_visages_montres.png")
    }

    @Test
    fun `hidden numbers come back while one names a face`() {
        var state by mutableStateOf(previewWhoIsItFaces(answered = false))
        compose.setContent { FamiliaTheme { WhoIsItPostScreen(state, WhoIsItActions(), {}, {}) } }
        compose.onNodeWithText("Cacher les numéros").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Visage 2, sans nom").assertDoesNotExist()
        state = state.copy(naming = 1)
        compose.onNodeWithContentDescription("Visage 2, sans nom").assertExists()
    }

    @Test
    fun `in the album the names show and hide on the photo`() {
        val photo = IndexedPhoto("whoisit~w1", "whoisit:all", "p.jpg", "t.jpg", "a", "Camille", null, "", PhotoSource.WhoIsIt, "whoIsIt/w1")
        val faces = previewWhoIsItJudged(revealed = true).run { post.faces.zip(faces) { face, review -> WhoIsItNamedFace(face, review.name) } }
        compose.setContent { FamiliaTheme { AlbumPhotoViewer(listOf(photo), 0, 1, onLoadMore = {}, onClose = {}, facesOf = { flowOf(faces) }) } }
        compose.onNodeWithContentDescription("Visage 2, Papi Louis").assertDoesNotExist()
        compose.onNodeWithText("Voir les noms").performClick()
        compose.onNodeWithText("Touche un visage").assertIsDisplayed()
        compose.onNodeWithContentDescription("Visage 2, Papi Louis").performClick()
        compose.onNodeWithText("Papi Louis").assertIsDisplayed()
        captureScreenRoboImage("build/outputs/roborazzi/qui_est_ce_visages_album.png")
        compose.onNodeWithText("Cacher les noms").performClick()
        compose.onNodeWithContentDescription("Visage 2, Papi Louis").assertDoesNotExist()
    }
}
