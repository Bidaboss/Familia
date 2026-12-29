package fr.familia.app.core.photo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** How soon the link of a photo is needed. */
enum class PhotoTurn {
    /** The photo just touched: before all the others. */
    Now,

    /** A photo of the screen not seen yet. */
    Normal,

    /** Nobody waits for it: a link already known asked again, or one asked ahead. */
    Later,
}

/**
 * Who asks its link to Storage first. Firebase answers 5 questions at a time, first come first
 * served (StorageTaskScheduler, COMMAND_POOL_SIZE): the photo touched in a grid waited behind the
 * thumbnails of the whole grid. Here the others take [slots] places at most, so a photo touched
 * ([PhotoTurn.Now]) always finds one free.
 */
class PhotoLinkGate(
    private val slots: Int = 4,
    /** A question to Firebase cannot be taken back: it keeps its place until the answer, even when its screen is gone. */
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val lock = Any()
    private var busy = 0
    private val normal = ArrayDeque<CompletableDeferred<Unit>>()
    private val later = ArrayDeque<CompletableDeferred<Unit>>()

    suspend fun <T> run(turn: PhotoTurn, ask: suspend () -> T): T {
        if (turn == PhotoTurn.Now) return ask()
        takePlace(if (turn == PhotoTurn.Normal) normal else later)
        return scope.async {
            try {
                ask()
            } finally {
                freePlace()
            }
        }.await()
    }

    private suspend fun takePlace(line: ArrayDeque<CompletableDeferred<Unit>>) {
        val waiter = synchronized(lock) {
            if (busy < slots) {
                busy++
                return
            }
            CompletableDeferred<Unit>().also { line.addLast(it) }
        }
        try {
            waiter.await()
        } catch (e: CancellationException) {
            // The place was given just as the screen left: it goes to the next one.
            if (!synchronized(lock) { line.remove(waiter) }) freePlace()
            throw e
        }
    }

    /** The place goes straight to the next in line, those of the screen first. */
    private fun freePlace() {
        synchronized(lock) {
            val next = normal.removeFirstOrNull() ?: later.removeFirstOrNull()
            if (next == null) busy--
            next
        }?.complete(Unit)
    }
}
