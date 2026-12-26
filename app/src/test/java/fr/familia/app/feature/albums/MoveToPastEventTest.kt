package fr.familia.app.feature.albums

import androidx.compose.material3.Surface
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.frenchDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** « Déplacer 1 photo » towards a past event without any photo (retour du 26/12). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class MoveToPastEventTest {

    @get:Rule
    val compose = createComposeRule()

    private val month = YearMonth.of(2026, 12)

    private fun album(key: String, title: String, day: Int, photos: Int) =
        IndexedAlbum(key, AlbumKind.ofKey(key)!!, key.substringAfter(':'), title, month.atDay(day), month, photos)

    @Test
    fun `a past event without photos is offered, found by a search, and takes the photo`() {
        val moments = album("moments:2026-12", "", 1, 50)
        val photo = IndexedPhoto("p1", moments.key, "p1.jpg", "p1-thumb.jpg", "a", "Camille", null, "")
        val moves = mutableListOf<Pair<MoveChoice, String>>()
        var opened = 0
        val targets = listOf(
            album("events:noel", "Réveillon en famille", 24, 0),
            album("custom:a1", "Marché de Noël", 21, 31),
            album("events:gouter", "Goûter d’anniversaire", 20, 6),
            album("events:judo2", "Judo", 16, 0),
            album("events:judo1", "Judo", 9, 0),
        )
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                Surface {
                    AlbumGridScreen(
                        AlbumGridUiState(loading = false, album = moments, photos = listOf(photo)), {}, {}, onOpenRef = null, onAdd = null,
                        actions = AlbumGridActions(
                            rights = { AlbumPhotoRights(move = true, remove = true) },
                            targets = targets,
                            onChooseTarget = { opened++ },
                            today = LocalDate.of(2026, 12, 26),
                            onMove = { _, choice, title -> moves += choice to title },
                        ),
                        initialSelection = listOf("p1"),
                    )
                }
            }
        }
        assertEquals(0, opened)
        compose.onNodeWithText("Déplacer vers un autre album", substring = true).performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/album-deplacer-evenement-passe.png")
        compose.onNodeWithText("Événements passés sans photos").assertExists()
        compose.onNodeWithText("${frenchDate(LocalDate.of(2026, 12, 24), "d MMMM")} · aucune photo", substring = true).assertExists()

        compose.onNodeWithText("Chercher un album…").performTextInput("judo")
        compose.waitForIdle()
        compose.onNodeWithText("Événements passés sans photos").assertDoesNotExist()
        assertEquals(2, compose.onAllNodesWithText("aucune photo", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithText("${frenchDate(LocalDate.of(2026, 12, 9), "d MMMM")} · aucune photo", substring = true).performClick()
        compose.onNodeWithText("Déplacer").performClick()
        compose.waitForIdle()
        assertEquals(listOf<Pair<MoveChoice, String>>(MoveChoice.To(targets.last()) to "Judo"), moves)
    }
}
