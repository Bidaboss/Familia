package fr.familia.app.core.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

/** The photos taken and the films left in the cache are removed after a week (lot « appli plus rapide »). */
class CacheSweepTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val now = 1_800_000_000_000L
    private val day = TimeUnit.DAYS.toMillis(1)

    private fun file(parent: File, name: String, ageDays: Double): File =
        File(parent, name).apply {
            parentFile?.mkdirs()
            writeText("x")
            setLastModified(now - (ageDays * day).toLong())
        }

    @Test
    fun `a file older than a week goes, a recent one stays`() {
        val photos = tmp.newFolder("photos")
        val old = file(photos, "taken-old.jpg", 8.0)
        val recent = file(photos, "taken-new.jpg", 6.0)

        val removed = CacheSweep.sweep(listOf(photos), now)

        assertEquals(1, removed)
        assertFalse(old.exists())
        assertTrue(recent.exists())
    }

    @Test
    fun `a file being written, changed a moment ago, stays`() {
        val films = tmp.newFolder("films")
        val current = file(films, "voyage-t1.mp4", 0.0)

        assertEquals(0, CacheSweep.sweep(listOf(films), now))
        assertTrue(current.exists())
    }

    @Test
    fun `the sub-folders of title cards are emptied, then removed when empty`() {
        val films = tmp.newFolder("films")
        val oldCards = File(films, "titres-t1")
        file(oldCards, "1.jpg", 10.0)
        file(oldCards, "2.jpg", 9.0)
        val keptCards = File(films, "jours-t2")
        file(keptCards, "1.jpg", 10.0)
        val fresh = file(keptCards, "2.jpg", 1.0)

        assertEquals(3, CacheSweep.sweep(listOf(films), now))
        assertFalse(oldCards.exists())
        assertTrue(fresh.exists())
        assertTrue(keptCards.exists())
        // The folder itself always stays: the app writes in it again.
        assertTrue(films.exists())
    }

    @Test
    fun `both folders are swept, a missing folder is no problem`() {
        val photos = tmp.newFolder("photos")
        val films = tmp.newFolder("films")
        file(photos, "camera.jpg", 30.0)
        file(films, "album-e1.mp4", 8.0)

        assertEquals(2, CacheSweep.sweep(listOf(photos, films, File(tmp.root, "absent")), now))
    }

    @Test
    fun `only a picture taken with the camera for the app is recognised`() {
        val pkg = "fr.familia.app"
        assertEquals("taken-abc123.jpg", CacheSweep.takenPhotoName("content://fr.familia.app.photos/photos/taken-abc123.jpg", pkg))
        // A photo of the gallery belongs to the member.
        assertNull(CacheSweep.takenPhotoName("content://media/external/images/media/42", pkg))
        // The profile photo of the editor is replaced by the next one, not removed here.
        assertNull(CacheSweep.takenPhotoName("content://fr.familia.app.photos/photos/camera.jpg", pkg))
        // Never a path that leaves the folder.
        assertNull(CacheSweep.takenPhotoName("content://fr.familia.app.photos/photos/../taken-a.jpg", pkg))
        assertNull(CacheSweep.takenPhotoName("content://other.app.photos/photos/taken-a.jpg", pkg))
    }

    @Test
    fun `a picture taken is removed once sent, nothing else`() {
        val photos = tmp.newFolder("photos")
        val taken = file(photos, "taken-abc.jpg", 0.0)
        val other = file(photos, "camera.jpg", 0.0)

        assertTrue(CacheSweep.forgetTakenPhoto("content://fr.familia.app.photos/photos/taken-abc.jpg", "fr.familia.app", photos))
        assertFalse(CacheSweep.forgetTakenPhoto("content://fr.familia.app.photos/photos/camera.jpg", "fr.familia.app", photos))
        assertFalse(taken.exists())
        assertTrue(other.exists())
    }
}
