package fr.familia.app.core.photo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A send in the background as the tests see it: what was handed over, and a state they move. */
class FakePhotoSender(private val unreadable: Boolean = false) : BackgroundPhotoSender {
    val started = mutableListOf<Pair<List<PhotoToSend>, PhotoSendFinish>>()
    val states = MutableStateFlow<BackgroundSendState?>(null)
    val cancelled = mutableListOf<String>()

    /** Places of an album held by sends started before (the app was closed meanwhile). */
    val pending = MutableStateFlow<Set<Int>>(emptySet())

    override suspend fun start(photos: List<PhotoToSend>, finish: PhotoSendFinish): String {
        if (unreadable) throw UnreadablePhotoException("unreadable")
        started += photos to finish
        return "send${started.size}"
    }

    override fun state(sendId: String): Flow<BackgroundSendState?> = states

    override fun cancel(sendId: String) {
        cancelled += sendId
    }

    override fun pendingAlbumSlots(folder: String, memberId: String): Flow<Set<Int>> = pending
}
