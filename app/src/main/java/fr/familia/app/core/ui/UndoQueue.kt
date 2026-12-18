package fr.familia.app.core.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How long « Annuler » stays offered: as long as the message at the bottom. */
const val UNDO_MILLIS = CONFIRMATION_MILLIS

/**
 * A gesture that takes something back (« Ne plus participer », « Retirer ma carte », « Ne plus
 * partager », audit du 18/12, AUDIT-24) keeps a single touch, but is sent only after [millis]: the
 * screen shows it done at once ([pending]) and the message at the bottom offers « Annuler ». Nothing
 * is sent if « Annuler » is touched in time, so nothing has to be rebuilt (a notebook status, a
 * heart on a card, a notification sent again). What still waits when the screen goes ([flush]) is
 * sent right away. [onFailure] is told when a send did not hold.
 */
class UndoQueue<K>(
    private val scope: CoroutineScope,
    private val millis: Long = UNDO_MILLIS,
    private val onFailure: () -> Unit = {},
    /** Where [flush] sends: it outlives the screen. */
    private val late: CoroutineScope = CoroutineScope(SupervisorJob()),
) {
    private val waiting = LinkedHashMap<K, Pair<Job, suspend () -> Unit>>()
    private val _pending = MutableStateFlow<Set<K>>(emptySet())

    /** The gestures shown done but not sent yet. */
    val pending: StateFlow<Set<K>> = _pending.asStateFlow()

    /** Shows [key] done and sends it in [millis], unless [undo] comes first. Twice the same: once. */
    fun start(key: K, send: suspend () -> Unit) {
        if (key in waiting) return
        _pending.update { it + key }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            delay(millis)
            if (take(key) != null) sendSafely(send)
        }
        waiting[key] = job to send
        job.start()
    }

    /** « Annuler »: true when [key] was still waiting, so nothing was sent. */
    fun undo(key: K): Boolean {
        val entry = take(key) ?: return false
        entry.first.cancel()
        return true
    }

    /** The screen goes: what still waits is sent now. */
    fun flush() {
        val left = waiting.keys.toList().mapNotNull { take(it) }
        left.forEach { (job, send) ->
            job.cancel()
            late.launch { sendSafely(send) }
        }
    }

    private fun take(key: K): Pair<Job, suspend () -> Unit>? {
        val entry = waiting.remove(key)
        _pending.update { it - key }
        return entry
    }

    private suspend fun sendSafely(send: suspend () -> Unit) {
        try {
            send()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailure()
        }
    }
}
