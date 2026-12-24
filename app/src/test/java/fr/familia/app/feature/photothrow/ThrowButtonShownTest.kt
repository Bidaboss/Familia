package fr.familia.app.feature.photothrow

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.FullScreenPhotos
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.albums.AlbumPhotoViewer
import fr.familia.app.feature.events.TestFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Lancer une photo, écran A: 5 real touches on a photo shown big bring « ✨ Lancer ». */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThrowButtonShownTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun toss(members: List<Member> = TestFamily.family.members) =
        PhotoThrow("abc", TestFamily.adult, members, PhotoThrowLink.of(context), ThrowPreferences(context))

    private fun touch(times: Int) = compose.onNode(isDialog()).performTouchInput {
        repeat(times) {
            click(Offset(width / 2f, height / 2f))
            advanceEventTime(150)
        }
    }

    @Test
    fun `on a photo of the gazette`() {
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalPhotoThrow provides toss()) { FullScreenPhotos(listOf("a.jpg"), 0, onClose = {}) }
            }
        }
        touch(5)
        compose.onNodeWithText("Lancer", substring = true).assertIsDisplayed()
    }

    @Test
    fun `on a photo of an album`() {
        val photo = IndexedPhoto("p1", "custom:a1", "p1.jpg", "p1-thumb.jpg", "m1", "Camille", null, "")
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalPhotoThrow provides toss()) {
                    AlbumPhotoViewer(listOf(photo), 0, 1, onLoadMore = {}, onClose = {})
                }
            }
        }
        touch(5)
        compose.onNodeWithText("Lancer", substring = true).assertIsDisplayed()
    }

    @Test
    fun `it stays when the family is read again meanwhile`() {
        var current by mutableStateOf(toss())
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalPhotoThrow provides current) { FullScreenPhotos(listOf("a.jpg"), 0, onClose = {}) }
            }
        }
        touch(3)
        current = toss(TestFamily.family.members.drop(1))
        compose.waitForIdle()
        touch(2)
        compose.onNodeWithText("Lancer", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a photo of another family is thrown in that family only, with one answer per phone`() {
        val here = toss()
        val there = here.elsewhere("f2", TestFamily.adult.copy(id = "there1"), emptyList())
        assertEquals(ThrowProtocol.familyMark("f2"), there.mark)
        assertEquals("there1", there.self.id)
        assertNull(there.member(TestFamily.adult.id))
        there.turnCatching(true)
        assertTrue(here.catching)
    }
}
