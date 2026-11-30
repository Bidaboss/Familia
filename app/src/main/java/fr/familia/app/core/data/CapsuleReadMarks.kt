package fr.familia.app.core.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The capsules one has already opened from their envelope (récit 132): « À lire » until then. Kept
 * on the phone only: no data of the server says that a recipient opened it, and the récit adds none
 * (accord du 30/11). A capsule opened on one phone is still « à lire » on another.
 */
interface CapsuleReadMarks {
    val read: Flow<Set<String>>
    fun markRead(capsuleId: String)
}

/**
 * [CapsuleReadMarks] in the preferences of the app, one set per member signed in on the phone. Every
 * reader follows the preferences, so the list sees at once what its capsule page opened.
 */
class PrefsCapsuleReadMarks(context: Context, memberId: String) : CapsuleReadMarks {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val key = "read_$memberId"

    private fun current(): Set<String> = prefs.getStringSet(key, emptySet()).orEmpty().toSet()

    override val read: Flow<Set<String>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed -> if (changed == key) trySend(current()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        send(current())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    override fun markRead(capsuleId: String) {
        val now = current()
        if (capsuleId in now) return
        prefs.edit().putStringSet(key, now + capsuleId).apply()
    }

    private companion object {
        const val PREFS = "capsules_read"
    }
}
