package fr.familia.app.feature.secrets

import androidx.compose.ui.geometry.Rect

/**
 * La chanson cachée de l'Accueil: a finger held still for 4 s on the 👋 of « Bonjour » starts the
 * song the admin chose; the next touch, anywhere, stops it. Pure rules, tested in SecretSongRulesTest.
 */
object SecretSongRules {
    /** How long the finger stays down, still, before the song starts. */
    const val HOLD_MS = 4_000L

    /** The biggest song the admin may send (a song of a few minutes is 3 to 8 Mo). */
    const val MAX_BYTES = 15L * 1024 * 1024

    /** Where the song lives in Cloud Storage: one song for every family (storage.rules, secrets/song). */
    const val STORAGE_PATH = "secrets/song"

    /**
     * Whether a finger down for a while still counts as held: one finger only, never moved further
     * than [slopPx] (a scroll, a pull on the gazette), and the window still in front (a menu or a
     * dialog that opened on a long press takes it: the gesture belonged to it).
     */
    fun stillHeld(pointers: Int, movedPx: Float, slopPx: Float, windowFocused: Boolean): Boolean =
        pointers == 1 && movedPx <= slopPx && windowFocused

    /** Where the finger may land for the 👋 drawn in [hand]: around its middle, at least [minPx] wide and high. */
    fun touchZone(hand: Rect, minPx: Float): Rect {
        val width = maxOf(hand.width, minPx)
        val height = maxOf(hand.height, minPx)
        return Rect(hand.center.x - width / 2f, hand.center.y - height / 2f, hand.center.x + width / 2f, hand.center.y + height / 2f)
    }

    /** Whether a file picked by the admin may be sent: a sound, not empty, not over [MAX_BYTES]. */
    fun acceptable(mimeType: String?, sizeBytes: Long?): Boolean =
        mimeType != null && mimeType.startsWith("audio/") && sizeBytes != null && sizeBytes in 1..MAX_BYTES

    /** Whether the song kept on this phone must be fetched again: none yet, or the admin changed it. */
    fun needsDownload(keptHash: String?, keptFileExists: Boolean, remoteHash: String?): Boolean =
        remoteHash != null && (!keptFileExists || keptHash != remoteHash)
}
