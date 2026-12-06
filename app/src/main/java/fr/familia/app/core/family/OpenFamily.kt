package fr.familia.app.core.family

import android.content.Context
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

    /** The folder of the open family, "" for the family of today, "families/{fid}/" otherwise. */
    val folder: String get() = cached?.let { "${FamilyRoot.FAMILIES}/$it/" }.orEmpty()

    companion object {
        const val PREFS = "open-family"
        private const val KEY = "familyId"

        /** For the workers that run outside the screens (videos sent in the background). */
        fun of(context: Context): OpenFamily = OpenFamily(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))
    }
}
