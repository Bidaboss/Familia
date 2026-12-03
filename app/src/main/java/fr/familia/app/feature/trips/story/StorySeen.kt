package fr.familia.app.feature.trips.story

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * « Anneau orange tant que non vue » (récit 142, règle 7): the stories this phone has opened, with
 * how many elements they held then. A story that grew since (someone completed it) is to see
 * again; one that shrank stays seen. Kept on this phone only, like « Ce jour-là » folded. The
 * button « Stories » of the page of a trip reads it too (pastille « à voir »).
 */
object StorySeen {
    private const val PREFS = "familia_story_seen"
    private val state = MutableStateFlow<Map<String, Int>?>(null)

    /** Every seen story, by key (« story:{tripId}:{day} »), with its size when seen. */
    fun observe(context: Context): StateFlow<Map<String, Int>?> {
        if (state.value == null) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            state.value = prefs.all.mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }.toMap()
        }
        return state
    }

    /** [key] seen with [size] elements. */
    fun mark(context: Context, key: String, size: Int) {
        val now = observe(context).value.orEmpty()
        if ((now[key] ?: -1) >= size) return
        state.value = now + (key to size)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(key, size) }
    }

    /** True once [key] was seen with at least [size] elements. */
    fun isSeen(seen: Map<String, Int>?, key: String, size: Int): Boolean = (seen?.get(key) ?: -1) >= size
}

/** Whether the story [key] of [size] elements is seen on this phone, live. */
@Composable
fun rememberStorySeen(key: String, size: Int): Boolean {
    val context = LocalContext.current
    val flow = remember(context) { StorySeen.observe(context) }
    val seen by flow.collectAsStateWithLifecycle()
    return StorySeen.isSeen(seen, key, size)
}
