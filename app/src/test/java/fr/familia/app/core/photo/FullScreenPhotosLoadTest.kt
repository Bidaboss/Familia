package fr.familia.app.core.photo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import fr.familia.app.core.theme.FamiliaTheme
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The photo touched opens first; those on either side wait for it. */
@RunWith(RobolectricTestRunner::class)
class FullScreenPhotosLoadTest {
    @get:Rule
    val rule = createComposeRule()

    private val big = CopyOnWriteArrayList<Pair<String, PhotoTurn>>()

    /** [refused] cannot load, the others never answer. */
    private fun storage(refused: String? = null) = object : PhotoStorage {
        override suspend fun upload(path: String, jpeg: ByteArray) = Unit
        override suspend fun delete(path: String) = Unit
        override suspend fun downloadUrl(path: String): String = awaitCancellation()
        override suspend fun downloadUrl(path: String, turn: PhotoTurn): String {
            if (thumbnailOf(path) != null) big += path to turn
            if (path == refused) error("removed")
            awaitCancellation()
        }
    }

    private fun open(storage: PhotoStorage) = rule.setContent {
        FamiliaTheme {
            CompositionLocalProvider(LocalPhotoStorage provides storage) {
                FullScreenPhotos(listOf("a/1.jpg", "a/2.jpg", "a/3.jpg"), start = 1, onClose = {})
            }
        }
    }

    @Test
    fun `only the photo touched downloads at first, before the thumbnails`() {
        open(storage())
        rule.waitForIdle()
        assertEquals(listOf("a/2.jpg" to PhotoTurn.Now), big.toList())
    }

    @Test
    fun `a photo that cannot load does not hold the others`() {
        open(storage(refused = "a/2.jpg"))
        rule.waitForIdle()
        assertEquals(setOf("a/1.jpg", "a/2.jpg", "a/3.jpg"), big.map { it.first }.toSet())
    }

    @Test
    fun `a photo already shown stays while the next one comes`() {
        val turns = PhotoTurns()
        assertTrue(turns.mayLoad("1", current = "1"))
        assertFalse(turns.mayLoad("2", current = "1"))
        turns.settle("1")
        assertTrue(turns.mayLoad("2", current = "1"))
        // Swiped to 2, not there yet: 1 stays sharp, 3 waits.
        assertTrue(turns.mayLoad("1", current = "2"))
        assertFalse(turns.mayLoad("3", current = "2"))
    }
}
