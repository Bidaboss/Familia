package fr.familia.app.feature.photothrow

import android.content.Context
import androidx.core.content.edit

/**
 * On the phone: whether the sheet « Un tour de magie se cache dans Familia » was already shown (once,
 * at the first opening after the update) and whether this phone catches the photos thrown nearby.
 * « Pas maintenant » leaves [catching] off; Réglages › Apparence turns it on later.
 */
class ThrowPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var asked: Boolean
        get() = prefs.getBoolean(KEY_ASKED, false)
        set(value) = prefs.edit { putBoolean(KEY_ASKED, value) }

    var catching: Boolean
        get() = prefs.getBoolean(KEY_CATCHING, false)
        set(value) = prefs.edit { putBoolean(KEY_CATCHING, value) }

    private companion object {
        const val FILE = "photo-throw"
        const val KEY_ASKED = "asked"
        const val KEY_CATCHING = "catching"
    }
}
