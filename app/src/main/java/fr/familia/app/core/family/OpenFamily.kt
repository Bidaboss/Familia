package fr.familia.app.core.family

import android.content.SharedPreferences

/**
 * Plusieurs familles (récit 145): the family whose gazette is open, kept on the phone so the app
 * reopens on the last one. Null means the family of today: a member of one family never changes it,
 * and the app behaves exactly as before.
 */
class OpenFamily(private val prefs: SharedPreferences) {

    @Volatile
    private var cached: String? = prefs.getString(KEY, null)

    /** The open family, null for the family of today. */
    val familyId: String? get() = cached

    /** Opens [familyId] (null or [FamilyRoot.ROOT_FAMILY] for the family of today). */
    fun open(familyId: String?) {
        val id = familyId?.takeIf { it != FamilyRoot.ROOT_FAMILY }
        cached = id
        prefs.edit().apply { if (id == null) remove(KEY) else putString(KEY, id) }.commit()
    }

    private companion object {
        const val KEY = "familyId"
    }
}
