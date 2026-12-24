package fr.familia.app.core.crash

import android.os.Looper
import androidx.compose.runtime.snapshots.Snapshot

/**
 * The last places that changed a Compose state away from the main thread (24/12). Compose may refuse a
 * composition because a state changed outside of it at the same moment (« Recomposer.applyAndCheck »),
 * and its trace never says which one: « Plantages » then adds these places. Lines of code only, never
 * the value written. Costs one comparison for each write of the main thread.
 */
internal class BackgroundWrites(private val now: () -> Long = System::currentTimeMillis) {

    private class Write(val at: Long, val place: String)

    private val last = ArrayDeque<Write>()

    /** Notes a write by the current thread, found in [stack]; the same place again only moves to now. */
    fun note(stack: Array<StackTraceElement>) {
        val frames = stack.filterNot { frame -> PLUMBING.any(frame.className::startsWith) }.take(FRAMES)
        val place = frames.joinToString(" < ") { "${it.className}.${it.methodName}:${it.lineNumber}" }
        synchronized(last) {
            last.removeAll { it.place == place }
            last.addFirst(Write(now(), place))
            while (last.size > KEPT) last.removeLast()
        }
    }

    /** The places, the latest first, with how long ago. */
    fun recent(): List<String> = synchronized(last) { last.map { "${now() - it.at} ms avant : ${it.place}" } }

    fun install() {
        val main = Looper.getMainLooper().thread
        Snapshot.registerGlobalWriteObserver { if (Thread.currentThread() !== main) note(Throwable().stackTrace) }
    }

    private companion object {
        const val KEPT = 5
        const val FRAMES = 4

        /** The writing itself, the same for every state. */
        val PLUMBING = listOf("androidx.compose.runtime.", "fr.familia.app.core.crash.")
    }
}
