package fr.familia.app.core.data

import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import kotlinx.coroutines.flow.Flow

/** "Qui vient": the answers to an event. Screens never talk to Firestore directly. */
interface RsvpRepository {
    /** The answers to [eventId], updated live (and served from the offline cache). */
    fun observeRsvps(eventId: String): Flow<List<Rsvp>>

    /**
     * The answers to [eventIds] only, by event id, for the counters of the planning: the events to
     * come, rather than every answer of the family since the start. An event left out has no answer,
     * or its answers cannot be read (the planning then shows it without counters).
     * There is no « every answer of the family » on purpose: it would read the whole history at
     * each opening, and grow with the years (AUDIT-10). Only the export reads them all, once.
     */
    fun observeRsvpsOf(eventIds: List<String>): Flow<Map<String, List<Rsvp>>>

    /**
     * The answers of [memberId] alone to [eventIds], by event id, for « À faire » of the home
     * screen: one document per event instead of every answer of the family since the start.
     * An event left out has no answer. An event whose answer cannot be read comes with an empty
     * list: « À faire » then does not ask again, as if the answer was lost (note C de #317).
     */
    fun observeAnswersOf(memberId: String, eventIds: List<String>): Flow<Map<String, List<Rsvp>>>

    /** Answers for [memberId]; [answeredBy] is the member signed in, who may answer for a child. */
    suspend fun setRsvp(eventId: String, memberId: String, status: RsvpStatus, answeredBy: String)
}
