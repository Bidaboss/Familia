package fr.familia.app.feature.feed.publish

import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.grimace.DetectedFace
import fr.familia.app.core.grimace.FaceScan
import fr.familia.app.core.grimace.Grimace
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.grimace.GrimacePick
import fr.familia.app.core.grimace.GrimacePlace
import fr.familia.app.core.grimace.GrimaceStudio
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.model.GazettePost
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.goodnews.FakeUploader
import fr.familia.app.testing.MainDispatcherRule
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The grimaces in « Publier » (récit 160, PRD 160 bis): the original stays, the copy with grimaces
 * comes just after it, each can be taken away, the copies count in the 6 photos. Drawn faces only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GrimacesPublishTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakePosts : GazettePostRepository {
        val posts = MutableStateFlow(emptyList<GazettePost>())
        val published = mutableListOf<GazettePost>()
        private var next = 0
        override fun observeSince(since: Instant, limit: Int): Flow<List<GazettePost>> = posts
        override fun observePost(id: String): Flow<GazettePost?> = posts.map { list -> list.firstOrNull { it.id == id } }
        override fun newId(): String = "id${next++}"
        override suspend fun publish(post: GazettePost) { published += post }
        override suspend fun edit(id: String, text: String, mentionIds: List<String>, defi: String?) = Unit
        override suspend fun stopSharing(id: String, label: String) = Unit
        override suspend fun remove(id: String) = Unit
    }

    private class FakeStudio(private val faces: Int = 3) : GrimaceStudio {
        val scanned = mutableListOf<String>()
        val made = mutableListOf<Pair<String, GrimaceOutfit>>()
        val forgotten = mutableListOf<String>()
        private var next = 0
        override var openedOnce = false
        override fun markOpened() { openedOnce = true }
        override suspend fun scan(photo: String): FaceScan {
            scanned += photo
            return FaceScan(1280, 960, List(faces) { i -> DetectedFace(100f + 300f * i, 300f, 300f + 300f * i, 520f) })
        }
        override suspend fun makeCopy(photo: String, scan: FaceScan, outfit: GrimaceOutfit): String {
            made += photo to outfit
            return "file:///grimaces/copy${next++}.jpg"
        }
        override fun forget(copy: String) { forgotten += copy }
    }

    private fun editing(vm: PostEditViewModel) = vm.uiState.value as PostEditUiState.Editing

    private fun newPublication(studio: GrimaceStudio?, photos: List<String> = listOf("content://g/a", "content://g/b")) =
        PostEditViewModel(FakePosts(), FakeMembers(), FakeUploader(), "adult1", null, sharedPhotos = photos, grimaces = studio)

    @Test
    fun `the faces are looked for only once the member opens the editor`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        assertTrue(studio.scanned.isEmpty())
        assertTrue(editing(vm).grimacesHighlighted)
        vm.openGrimaces()
        advanceUntilIdle()
        assertEquals(listOf("content://g/a"), studio.scanned)
        assertEquals("content://g/a", editing(vm).grimaceEditor?.photo)
        assertFalse(editing(vm).grimacesHighlighted)
        assertTrue(studio.openedOnce)
    }

    @Test
    fun `Termine adds the copy just after its original, which stays`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        val s = editing(vm)
        assertNull(s.grimaceEditor)
        assertEquals(listOf("content://g/a", "file:///grimaces/copy0.jpg", "content://g/b"), s.form.photos)
        assertEquals(1, s.grimaceCopies)
        assertEquals(listOf("content://g/a", "content://g/b"), s.originalPhotos)
        assertTrue(studio.made.single().second.isTicked(Grimace.RED_NOSE, GrimaceTarget.Everyone, 3))
    }

    @Test
    fun `reopened from the copy, the same copy is changed, never a second one`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        vm.openGrimaces("content://g/a")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        vm.openGrimaces("file:///grimaces/copy0.jpg")
        assertEquals("content://g/a", editing(vm).grimaceEditor?.photo)
        // Found once: not looked for again.
        assertEquals(1, studio.scanned.size)
        vm.toggleGrimace(Grimace.MOUSTACHE)
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(listOf("content://g/a", "file:///grimaces/copy1.jpg", "content://g/b"), editing(vm).form.photos)
        assertEquals(listOf("file:///grimaces/copy0.jpg"), studio.forgotten)
    }

    @Test
    fun `Ne pas garder gives back what the photo wore when the editor opened`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        vm.openGrimaces("content://g/a")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        vm.openGrimaces("content://g/a")
        vm.toggleGrimace(Grimace.MOUSTACHE)
        vm.chooseGrimacePhoto("content://g/b")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.CAT_EARS)
        vm.dropGrimaces()
        advanceUntilIdle()
        val s = editing(vm)
        assertNull(s.grimaceEditor)
        assertEquals(setOf("content://g/a"), s.grimaces.outfits().keys)
        assertFalse(s.grimaces.getValue("content://g/a").outfit.isTicked(Grimace.MOUSTACHE, GrimaceTarget.Everyone, 3))
        assertEquals(listOf("content://g/a", "file:///grimaces/copy0.jpg", "content://g/b"), s.form.photos)
        assertEquals(1, studio.made.size)
    }

    @Test
    fun `nothing changed, nothing drawn again`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.CAT_EARS)
        vm.finishGrimaces()
        advanceUntilIdle()
        vm.openGrimaces()
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(1, studio.made.size)
    }

    @Test
    fun `everything removed then Termine takes the copy away`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        vm.openGrimaces()
        vm.clearGrimaces()
        assertNotNull(editing(vm).grimaceEditor?.undo)
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(listOf("content://g/a", "content://g/b"), editing(vm).form.photos)
        assertEquals(listOf("file:///grimaces/copy0.jpg"), studio.forgotten)
    }

    @Test
    fun `Annuler gives back what Tout enlever took`() = runTest {
        val vm = newPublication(FakeStudio())
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.PARTY_HAT)
        vm.clearGrimaces()
        assertTrue(editing(vm).grimaces.getValue("content://g/a").outfit.isEmpty)
        vm.undoClearGrimaces()
        assertFalse(editing(vm).grimaces.getValue("content://g/a").outfit.isEmpty)
        assertNull(editing(vm).grimaceEditor?.undo)
    }

    @Test
    fun `the cross of the copy takes the copy only, the cross of the original takes both`() = runTest {
        val studio = FakeStudio()
        val vm = newPublication(studio)
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.chooseGrimacePhoto("content://g/b")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.MOUSTACHE)
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(4, editing(vm).form.photos.size)
        vm.removePhoto("file:///grimaces/copy0.jpg")
        assertEquals(listOf("content://g/a", "content://g/b", "file:///grimaces/copy1.jpg"), editing(vm).form.photos)
        assertTrue(editing(vm).grimaces.getValue("content://g/a").outfit.isEmpty)
        vm.removePhoto("content://g/b")
        assertEquals(listOf("content://g/a"), editing(vm).form.photos)
        assertEquals(listOf("file:///grimaces/copy0.jpg", "file:///grimaces/copy1.jpg"), studio.forgotten)
    }

    @Test
    fun `the copies count in the 6 photos, without room the new copy waits`() = runTest {
        val photos = (1..4).map { "content://g/$it" }
        val studio = FakeStudio(faces = 1)
        val vm = newPublication(studio, photos)
        advanceUntilIdle()
        vm.openGrimaces("content://g/1")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.chooseGrimacePhoto("content://g/2")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(GazettePost.PHOTOS_MAX, editing(vm).form.photos.size)
        vm.openGrimaces("content://g/3")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        val s = editing(vm)
        assertTrue(copiesThatFit(s.form.photos, s.form.videos.size, s.grimaces).isEmpty())
        assertTrue(waitsForRoom("content://g/3", s.form.photos, s.form.videos.size, s.grimaces))
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(GazettePost.PHOTOS_MAX, editing(vm).form.photos.size)
        assertEquals(2, studio.made.size)
    }

    @Test
    fun `with 4 photos and 3 dressed, the 2 copies that fit are made, the third waits`() = runTest {
        val photos = (1..4).map { "content://g/$it" }
        val studio = FakeStudio(faces = 1)
        val vm = newPublication(studio, photos)
        advanceUntilIdle()
        vm.openGrimaces("content://g/1")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        for (photo in listOf("content://g/2", "content://g/3")) {
            vm.chooseGrimacePhoto(photo)
            advanceUntilIdle()
            vm.toggleGrimace(Grimace.RED_NOSE)
        }
        val s = editing(vm)
        assertEquals(setOf("content://g/1", "content://g/2"), copiesThatFit(s.form.photos, s.form.videos.size, s.grimaces))
        assertTrue(waitsForRoom("content://g/3", s.form.photos, s.form.videos.size, s.grimaces))
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(
            listOf("content://g/1", "file:///grimaces/copy0.jpg", "content://g/2", "file:///grimaces/copy1.jpg", "content://g/3", "content://g/4"),
            editing(vm).form.photos,
        )
        assertEquals(listOf("content://g/1", "content://g/2"), studio.made.map { it.first })
    }

    @Test
    fun `the original and its copy go as two ordinary photos`() = runTest {
        val posts = FakePosts()
        val uploader = FakeUploader()
        val vm = PostEditViewModel(posts, FakeMembers(), uploader, "adult1", null, sharedPhotos = listOf("content://g/a"), grimaces = FakeStudio())
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.STAR_GLASSES)
        vm.finishGrimaces()
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()
        assertEquals(PostEditUiState.Done, vm.uiState.value)
        assertEquals(2, posts.published.single().photoIds.size)
        assertEquals(2, uploader.sent.size)
    }

    @Test
    fun `without a studio there is no editor`() = runTest {
        val vm = newPublication(null)
        advanceUntilIdle()
        assertFalse(vm.canGrimace)
        vm.openGrimaces()
        assertNull(editing(vm).grimaceEditor)
    }

    @Test
    fun `a face chosen on the photo, then its grimaces taken away`() = runTest {
        val vm = newPublication(FakeStudio())
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.BUNNY_EARS)
        vm.chooseGrimaceTarget(GrimaceTarget.Face(1))
        vm.removeFaceGrimaces(1)
        val outfit = editing(vm).grimaces.getValue("content://g/a").outfit
        assertEquals(setOf(0, 2), outfit.dressedFaces)
    }

    @Test
    fun `without a face a grimace goes by hand in the middle, taken, then moved with the arrows`() = runTest {
        val vm = newPublication(FakeStudio(faces = 0))
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        val start = editing(vm).grimaces.getValue("content://g/a").outfit.free.getValue(Grimace.RED_NOSE)
        assertEquals(640f, start.centerX)
        assertEquals(480f, start.centerY)
        assertEquals(GrimacePick.Free(Grimace.RED_NOSE), editing(vm).grimaceEditor?.picked)
        vm.nudgeGrimace(1, 0, 0)
        vm.nudgeGrimace(0, -1, 1)
        val moved = editing(vm).grimaces.getValue("content://g/a").outfit.free.getValue(Grimace.RED_NOSE)
        val step = 1280 * PostEditViewModel.NUDGE
        assertEquals(640f + step, moved.centerX, 0.01f)
        assertEquals(480f - step, moved.centerY, 0.01f)
        assertEquals(start.size * PostEditViewModel.RESIZE, moved.size, 0.01f)
    }

    @Test
    fun `the grimace touched on a face is moved by a drag, then removed alone`() = runTest {
        val vm = newPublication(FakeStudio(faces = 2))
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.toggleGrimace(Grimace.CAT_EARS)
        val nose = GrimacePick.Worn(1, GrimacePlace.NOSE)
        vm.pickGrimace(nose)
        vm.adjustGrimace(20f, 0f, 1f)
        assertEquals(nose, editing(vm).grimaceEditor?.picked)
        vm.removePickedGrimace()
        val outfit = editing(vm).grimaces.getValue("content://g/a").outfit
        assertEquals(listOf(Grimace.CAT_EARS), outfit.grimacesOf(1))
        assertEquals(listOf(Grimace.RED_NOSE, Grimace.CAT_EARS), outfit.grimacesOf(0))
        assertNull(editing(vm).grimaceEditor?.picked)
    }

    @Test
    fun `by hand, a grimace goes on no face, for those left out beyond 6`() = runTest {
        val vm = newPublication(FakeStudio(faces = 2))
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.chooseGrimaceTarget(GrimaceTarget.ByHand)
        vm.toggleGrimace(Grimace.PARTY_HAT)
        val outfit = editing(vm).grimaces.getValue("content://g/a").outfit
        assertTrue(outfit.dressedFaces.isEmpty())
        assertTrue(Grimace.PARTY_HAT in outfit.free)
    }

    @Test
    fun `without the originals only the copy goes, and the original comes back with room`() = runTest {
        val posts = FakePosts()
        val uploader = FakeUploader()
        val studio = FakeStudio(faces = 1)
        val vm = PostEditViewModel(posts, FakeMembers(), uploader, "adult1", null, sharedPhotos = listOf("content://g/a", "content://g/b"), grimaces = studio)
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        assertTrue(editing(vm).keepOriginals)
        vm.keepOriginals(false)
        assertEquals(listOf("file:///grimaces/copy0.jpg", "content://g/b"), editing(vm).photosToSend)
        vm.keepOriginals(true)
        assertEquals(3, editing(vm).photosToSend.size)
        vm.keepOriginals(false)
        vm.save()
        advanceUntilIdle()
        assertEquals(PostEditUiState.Done, vm.uiState.value)
        assertEquals(2, posts.published.single().photoIds.size)
        assertEquals(listOf("file:///grimaces/copy0.jpg", "content://g/b"), uploader.sent.map { it.first })
    }

    @Test
    fun `without the originals every copy fits, and the originals cannot come back past 6`() = runTest {
        val photos = (1..4).map { "content://g/$it" }
        val vm = newPublication(FakeStudio(faces = 1), photos)
        advanceUntilIdle()
        vm.keepOriginals(false)
        vm.openGrimaces("content://g/1")
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        for (photo in listOf("content://g/2", "content://g/3")) {
            vm.chooseGrimacePhoto(photo)
            advanceUntilIdle()
            vm.toggleGrimace(Grimace.RED_NOSE)
        }
        vm.finishGrimaces()
        advanceUntilIdle()
        val s = editing(vm)
        assertEquals(4, s.photosToSend.size)
        assertEquals(7, s.form.photos.size)
        assertFalse(s.canKeepOriginals)
        vm.keepOriginals(true)
        assertFalse(editing(vm).keepOriginals)
    }

    @Test
    fun `a copy with grimaces stays in the gazette, out of the albums`() = runTest {
        val posts = FakePosts()
        val vm = PostEditViewModel(posts, FakeMembers(), FakeUploader(), "adult1", null, sharedPhotos = listOf("content://g/a", "content://g/b"), grimaces = FakeStudio())
        advanceUntilIdle()
        vm.openGrimaces()
        advanceUntilIdle()
        vm.toggleGrimace(Grimace.RED_NOSE)
        vm.finishGrimaces()
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()
        val post = posts.published.single()
        assertEquals(3, post.photoIds.size)
        assertEquals(listOf(post.photoIds[1]), post.gazetteOnly)
        // DEV-1: the copy names the file of its original, published in the same publication.
        assertEquals(mapOf(post.photoIds[1] to post.photoPath(post.photoIds[0])), post.grimaceOf)
    }

    @Test
    fun `from an album the editor opens at once, only the copy goes, and nothing goes back to an album`() = runTest {
        val posts = FakePosts()
        val uploader = FakeUploader()
        val studio = FakeStudio(faces = 1)
        val album = "file:///grimaces/album-1.jpg"
        val vm = PostEditViewModel(
            posts, FakeMembers(), uploader, "adult1", null, sharedPhotos = listOf(album), grimaces = studio, fromAlbum = true,
            albumPhotoPath = "events/e1/adult2/3.jpg",
        )
        advanceUntilIdle()
        assertEquals(album, editing(vm).grimaceEditor?.photo)
        assertEquals(listOf(album), studio.scanned)
        assertFalse(editing(vm).keepOriginals)
        vm.toggleGrimace(Grimace.PARTY_HAT)
        vm.finishGrimaces()
        advanceUntilIdle()
        assertEquals(listOf("file:///grimaces/copy0.jpg"), editing(vm).photosToSend)
        vm.save()
        advanceUntilIdle()
        val post = posts.published.single()
        assertEquals(1, post.photoIds.size)
        assertEquals(post.photoIds, post.gazetteOnly)
        // DEV-1: removed from its album, the photo takes its copy away.
        assertEquals(mapOf(post.photoIds[0] to "events/e1/adult2/3.jpg"), post.grimaceOf)
        assertEquals(listOf("file:///grimaces/copy0.jpg"), uploader.sent.map { it.first })
    }
}
