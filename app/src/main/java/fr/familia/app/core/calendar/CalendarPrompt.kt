package fr.familia.app.core.calendar

import android.content.Context
import androidx.core.content.edit
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.RsvpStatus
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Récit 152 (AUDIT-9): right after « Je viens », a band offers to put the event in the phone's
 * calendar. Only for the member's own « Je viens » (never « Peut-être » nor « Je ne viens pas »),
 * only for an event still to come, and once per event. « Ne plus proposer » silences it for every
 * event on this phone; « Proposer l'agenda après Je viens » in the account sheet turns it back on.
 * Kept on the phone only: no data on the server, no switch in Administration.
 */
interface CalendarPromptStore {
    /** False once the member touched « Ne plus proposer ». */
    var enabled: Boolean

    fun wasOffered(eventId: String): Boolean

    fun markOffered(eventId: String)
}

/** True when the band shows after this answer; the caller then calls [CalendarPromptStore.markOffered]. */
fun shouldOfferCalendar(
    status: RsvpStatus,
    forMe: Boolean,
    event: Event,
    now: LocalDateTime,
    store: CalendarPromptStore,
): Boolean =
    status == RsvpStatus.Yes &&
        forMe &&
        isUpcoming(event, now) &&
        store.enabled &&
        !store.wasOffered(event.id)

/** Later today (or today without an hour), or a day after today. Times are those of Paris. */
fun isUpcoming(event: Event, now: LocalDateTime): Boolean = when {
    event.date.isAfter(now.toLocalDate()) -> true
    event.date.isBefore(now.toLocalDate()) -> false
    else -> event.time == null || event.time.isAfter(now.toLocalTime())
}

/** Now in Paris, the zone of the events of the family. */
fun parisNow(): LocalDateTime = LocalDateTime.now(ZoneId.of("Europe/Paris"))

/** The setting and the events already offered, in the preferences of this phone. */
class CalendarPromptSettings(context: Context) : CalendarPromptStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_ENABLED, value) }

    override fun wasOffered(eventId: String): Boolean = eventId in offered()

    override fun markOffered(eventId: String) {
        // The most recent last; the oldest leave beyond MAX_KEPT, they are long past by then.
        val kept = (offered().filter { it != eventId } + eventId).takeLast(MAX_KEPT)
        prefs.edit { putString(KEY_OFFERED, kept.joinToString(SEPARATOR)) }
    }

    private fun offered(): List<String> =
        prefs.getString(KEY_OFFERED, null)?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    private companion object {
        const val PREFS = "calendarPrompt"
        const val KEY_ENABLED = "enabled"
        const val KEY_OFFERED = "offered"
        const val SEPARATOR = "\n"
        const val MAX_KEPT = 200
    }
}
