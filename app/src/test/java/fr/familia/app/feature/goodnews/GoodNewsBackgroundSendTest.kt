package fr.familia.app.feature.goodnews

import fr.familia.app.core.photo.BackgroundSendFailure
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.FakePhotoSender
import fr.familia.app.core.photo.PhotoSendFinish
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.goodnews.edit.GoodNewsEditUiState
import fr.familia.app.feature.goodnews.edit.GoodNewsEditViewModel
import fr.familia.app.feature.goodnews.edit.PublishFailure
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** AUDIT-8: the photos and the good news go to the background; the bar follows the work. */
@OptIn(ExperimentalCoroutinesApi::class)
class GoodNewsBackgroundSendTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeGoodNews()

    private fun editor(sender: FakePhotoSender) =
        GoodNewsEditViewModel(repo, FakeMembers(), { _, _, _ -> error("the screen sends nothing itself") }, "adult1", null, flowOf(true), background = sender).apply {
            setText("Le repas")
            addPhotos(listOf("content://a", "content://b"))
        }

    private val GoodNewsEditViewModel.editing get() = uiState.value as GoodNewsEditUiState.Editing

    @Test
    fun `the photos and the good news are handed over, the bar follows, then it is done`() = runTest {
        val sender = FakePhotoSender()
        val vm = editor(sender)
        vm.save()

        val (photos, finish) = sender.started.single()
        val news = (finish as PhotoSendFinish.NewGoodNews).news
        assertEquals(listOf("content://a", "content://b"), photos.map { it.source })
        assertEquals(news.photoIds.map { news.photoPath(it) }, photos.map { it.photoPath })
        assertTrue(repo.published.isEmpty())

        sender.states.value = BackgroundSendState.Sending(0.6f)
        assertEquals(2, vm.editing.sendingPhoto)
        assertEquals(0.6f, vm.editing.progress!!, 0.001f)

        sender.states.value = BackgroundSendState.Done
        assertEquals(GoodNewsEditUiState.Done, vm.uiState.value)
    }

    @Test
    fun `a failed send is tried again with the same ids, and cancelling stops the work`() = runTest {
        val sender = FakePhotoSender()
        val vm = editor(sender)
        vm.save()
        sender.states.value = BackgroundSendState.Failed(BackgroundSendFailure.Failed)
        assertEquals(PublishFailure.Failed, vm.editing.failure)

        sender.states.value = null
        vm.save()
        assertEquals(2, sender.started.size)
        val (first, second) = sender.started.map { (it.second as PhotoSendFinish.NewGoodNews).news }
        assertEquals(first.id, second.id)
        assertEquals(first.photoIds, second.photoIds)

        sender.states.value = BackgroundSendState.Sending(0.2f)
        vm.cancelSending()
        assertEquals(listOf("send2"), sender.cancelled)
        assertNull(vm.editing.sendingPhoto)
    }

    @Test
    fun `a photo the phone cannot read says so`() = runTest {
        val vm = editor(FakePhotoSender(unreadable = true))
        vm.save()
        assertEquals(PublishFailure.PhotoUnreadable, vm.editing.failure)
        assertNull(vm.editing.sendingPhoto)
    }
}
