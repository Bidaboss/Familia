package fr.familia.app.feature.whoisit

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A mark is a place of the whole photo, whatever its shape on the screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
class FacePhotoTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `on a very tall photo a touch gives its place on the photo, not on the bands beside it`() {
        // Half as wide as high: shown whole in a frame of 3 by 4, with a band on each side.
        val file = folder.newFile("tall.png")
        file.outputStream().use { Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val placed = mutableListOf<WhoIsItFace>()
        val touched = mutableListOf<Int>()
        compose.setContent {
            FamiliaTheme {
                FacePhoto(
                    FacePhotoSource.Picked(file.toURI().toString()),
                    listOf(WhoIsItMark(WhoIsItFace(0.5, 0.5), "Mamie Jeanne")),
                    onMark = { touched += it },
                    modifier = Modifier.width(300.dp).testTag("photo"),
                    onPlace = { placed += it },
                )
            }
        }
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithContentDescription("Visage 1, Mamie Jeanne").assertExists() }.isSuccess }

        // The frame is 300 × 400 dp, the photo 200 × 400 in its middle: 100 dp from the left is a quarter of the photo.
        compose.onNodeWithTag("photo").performTouchInput { click(Offset(width / 3f, height * 0.25f)) }
        compose.waitForIdle()
        assertEquals(0.25, placed.single().x, 0.01)
        assertEquals(0.25, placed.single().y, 0.01)

        compose.onNodeWithContentDescription("Visage 1, Mamie Jeanne").performClick()
        assertEquals(listOf(0), touched)
        assertEquals(1, placed.size)
    }

    @Test
    fun `while the numbers are hidden a touch shows them again and places nothing`() {
        val file = folder.newFile("square.png")
        file.outputStream().use { Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val placed = mutableListOf<WhoIsItFace>()
        compose.setContent {
            FamiliaTheme {
                Column {
                    HideableFacePhoto(
                        FacePhotoSource.Picked(file.toURI().toString()),
                        listOf(WhoIsItMark(WhoIsItFace(0.5, 0.5), "Mamie Jeanne")),
                        onMark = {},
                        onPlace = { placed += it },
                    )
                }
            }
        }
        val mark = compose.onNodeWithContentDescription("Visage 1, Mamie Jeanne")
        compose.waitUntil(10_000) { runCatching { mark.assertExists() }.isSuccess }
        compose.onNodeWithText("Cacher les numéros").performClick()
        mark.assertDoesNotExist()
        compose.onNodeWithTag(FACE_PHOTO_TAG).performTouchInput { click(Offset(width * 0.2f, height * 0.2f)) }
        compose.mainClock.advanceTimeBy(1_000)
        mark.assertExists()
        assertEquals(emptyList<WhoIsItFace>(), placed)
    }

    @Test
    fun `hidden numbers never keep one from marking another photo, or this one without marks`() {
        fun photo(name: String) = folder.newFile(name).also { file ->
            file.outputStream().use { Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.toURI().toString()
        val (one, two) = photo("one.png") to photo("two.png")
        var source by mutableStateOf(one)
        var marks by mutableStateOf(listOf(WhoIsItMark(WhoIsItFace(0.5, 0.5), "Mamie Jeanne")))
        compose.setContent {
            FamiliaTheme {
                Column { HideableFacePhoto(FacePhotoSource.Picked(source), marks, onMark = {}, onPlace = { marks = marks + WhoIsItMark(it, "Papi Louis") }) }
            }
        }
        val named = compose.onNodeWithContentDescription("Visage 1, Papi Louis")
        fun hideThenMark(clear: () -> Unit) {
            compose.waitUntil(10_000) { runCatching { compose.onNodeWithContentDescription("Visage 1", substring = true).assertExists() }.isSuccess }
            compose.onNodeWithText("Cacher les numéros").performClick()
            clear()
            compose.waitForIdle()
            compose.waitUntil(10_000) {
                compose.onNodeWithTag(FACE_PHOTO_TAG).performTouchInput { click(Offset(width * 0.2f, height * 0.2f)) }
                compose.mainClock.advanceTimeBy(1_000)
                marks.isNotEmpty()
            }
            named.assertExists()
        }
        // The last mark is removed from the list, then another photo is chosen.
        hideThenMark { marks = emptyList() }
        hideThenMark { source = two; marks = emptyList() }
    }
}
