package fr.familia.app.core.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn

/**
 * One live source for the whole app instead of one per screen (AUDIT-13): the first screen that
 * collects it starts the Firestore listener, the others share it, and it stops [lingerMillis] after
 * the last one left, so going from screen to screen never listens again.
 *
 * An error reaches every collector as before (their own `catch` decides what to show), and never the
 * [scope]. While someone still collects, the source is tried again after [retryMillis], doubled each
 * time up to 5 minutes; an error is never replayed to a screen that opens later. Nothing is
 * replayed once the source has stopped: the next screen waits for the first answer, from the
 * phone's cache, as before.
 */
fun <T> Flow<T>.sharedWhileUsed(
    scope: CoroutineScope,
    lingerMillis: Long = LINGER_MILLIS,
    retryMillis: Long = 10_000,
): Flow<T> {
    // null: waiting for the source again after an error. It replaces the error in the replay, so a
    // screen that opens during the wait waits for the next answer instead of getting an old error.
    val shared: Flow<Result<T>?> = map<T, Result<T>?> { Result.success(it) }
        .retryWhen { cause, attempt ->
            if (cause is CancellationException) return@retryWhen false
            emit(Result.failure(cause))
            emit(null)
            delay(minOf(retryMillis shl attempt.coerceAtMost(5).toInt(), 300_000L))
            true
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(lingerMillis, replayExpirationMillis = 0), replay = 1)
    return shared.filterNotNull().map { it.getOrThrow() }
}

/** Long enough to go from one screen to the next, short enough to stop soon after the app is left. */
const val LINGER_MILLIS = 60_000L
