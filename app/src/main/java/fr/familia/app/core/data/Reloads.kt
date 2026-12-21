package fr.familia.app.core.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

/**
 * What a screen reads, that « Réessayer » can start again (AUDIT-37). A listener that failed is over:
 * Firestore never calls it again, so trying again means listening again.
 */
class Reloads {
    private val attempt = MutableStateFlow(0)

    fun again() = attempt.update { it + 1 }

    /** The states given by [load], from the start after each [again], with [loading] first. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> states(loading: T, load: () -> Flow<T>): Flow<T> =
        attempt.flatMapLatest { n -> load().onStart { if (n > 0) emit(loading) } }
}
