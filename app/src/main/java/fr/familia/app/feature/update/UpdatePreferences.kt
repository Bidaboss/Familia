package fr.familia.app.feature.update

import android.content.Context
import androidx.core.content.edit

/**
 * The pop-up « Une nouvelle version est prête » on this phone (maquette mise-a-jour v2, 17/12): the
 * version whose pop-up was shown, when it was shown first, and whether its one reminder came.
 */
class UpdatePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("familia", Context.MODE_PRIVATE)

    var sheetSeen: String?
        get() = prefs.getString(SHEET_SEEN_KEY, null)
        set(value) = prefs.edit { putString(SHEET_SEEN_KEY, value) }

    /** When the pop-up of [sheetSeen] came the first time (epoch millis), 0 when unknown. */
    var sheetFirstShownAt: Long
        get() = prefs.getLong(SHEET_FIRST_SHOWN_KEY, 0L)
        set(value) = prefs.edit { putLong(SHEET_FIRST_SHOWN_KEY, value) }

    /** The version whose reminder, 7 days later, was already shown. */
    var sheetReminded: String?
        get() = prefs.getString(SHEET_REMINDED_KEY, null)
        set(value) = prefs.edit { putString(SHEET_REMINDED_KEY, value) }

    /** Notes that the pop-up of [versionName] was just shown, at [now]. */
    fun noteShown(versionName: String, now: Long) {
        if (sheetSeen != versionName) {
            sheetSeen = versionName
            sheetFirstShownAt = now
        } else if (now - sheetFirstShownAt >= UPDATE_REMINDER_DELAY_MS) {
            sheetReminded = versionName
        }
    }

    private companion object {
        const val SHEET_SEEN_KEY = "updateSheetSeen"
        const val SHEET_FIRST_SHOWN_KEY = "updateSheetFirstShownAt"
        const val SHEET_REMINDED_KEY = "updateSheetReminded"
    }
}

/** The pop-up comes back once, 7 days after the first time, if the version is still not installed. */
const val UPDATE_REMINDER_DELAY_MS = 7L * 24 * 60 * 60 * 1000

/**
 * True when the pop-up of [update] should show: the first time a version is offered on this phone,
 * then once more [UPDATE_REMINDER_DELAY_MS] after that first time ([firstShownAt]), never again.
 */
fun shouldShowUpdateSheet(
    update: AppUpdate?,
    seenVersion: String?,
    firstShownAt: Long = 0L,
    remindedVersion: String? = null,
    now: Long = 0L,
): Boolean {
    if (update == null) return false
    if (update.versionName != seenVersion) return true
    if (remindedVersion == update.versionName || firstShownAt <= 0L) return false
    return now - firstShownAt >= UPDATE_REMINDER_DELAY_MS
}
