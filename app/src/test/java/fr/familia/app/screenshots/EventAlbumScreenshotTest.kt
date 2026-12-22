package fr.familia.app.screenshots

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhotosSection
import fr.familia.app.core.album.PhotoActions
import fr.familia.app.core.album.previewAlbumPhotos
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.form.FormTileHeading
import fr.familia.app.feature.events.detail.EventDetailScreen
import fr.familia.app.feature.events.detail.EventSectionTile
import fr.familia.app.feature.events.detail.previewEventDetail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The album of an event (récit 41) inside the event, in light, dark and at 200 % font size. Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class EventAlbumScreenshotTest {

    // Nothing being sent: an endless progress bar keeps the capture waiting.
    private val event: @Composable () -> Unit = {
        Surface {
            EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}) {
                // The tile and the title of EventAlbumSection (PLA-109).
                EventSectionTile {
                    FormTileHeading(Icons.Outlined.PhotoLibrary, stringResource(R.string.event_album_title))
                    AlbumPhotosSection(previewAlbumPhotos(folder = "events/1", count = 4), PhotoActions(), "")
                }
            }
        }
    }

    @Test
    fun eventAlbumLight() = capture("evenement_album_clair", content = event)

    @Test
    @Config(qualifiers = "+night")
    fun eventAlbumDark() = capture("evenement_album_sombre", darkTheme = true, content = event)

    @Test
    @Config(fontScale = 2f)
    fun eventAlbumFontScale200() = capture("evenement_album_police_200", content = event)

    @Test
    @Config(fontScale = 1.3f)
    fun eventAlbumFontScale130() = capture("evenement_album_police_130", content = event)

    @get:Rule
    val compose = createComposeRule()

    /**
     * AUDIT-27 (PLA-22, 18/12): the section is under the fold of the event. Captured without scrolling,
     * these captures showed only the top of the event, the same for « À apporter » and the album: the
     * page is scrolled to the photos of the album (« Voir les 4 photos ») first.
     */
    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { FamiliaTheme(darkTheme = darkTheme) { content() } }
        compose.onAllNodesWithText("Voir les", substring = true).onFirst().performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}
