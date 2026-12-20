package fr.familia.app.core.data

import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.BringList
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** events/{eventId}/bring/{itemId} (PRD, récit 4 bis) and bringLists (récit 155). See docs/data-model.md. */
interface BringRepository {
    /** The lines of an event, in the order they were added, updated live. */
    fun observe(eventId: String): Flow<List<BringItem>>

    /**
     * Adds a line, taken at once by [authorId] when [take] is set, with the recipe [recipeId] if any;
     * [many]: « Plusieurs personnes peuvent en apporter ».
     */
    suspend fun add(eventId: String, label: String, authorId: String, authorName: String, take: Boolean, recipeId: String? = null, many: Boolean = false)

    /** Takes a free line for [memberId]: me, or a child I answer for (« Pour qui ? »), with their first name. */
    suspend fun take(eventId: String, itemId: String, memberId: String, firstName: String)

    suspend fun release(eventId: String, itemId: String)

    /** « Moi aussi » on a line « plusieurs possibles ». */
    suspend fun join(eventId: String, itemId: String, memberId: String) {}

    /** « Je ne l’apporte plus » on a line « plusieurs possibles », or the organizer taking someone off. */
    suspend fun leave(eventId: String, itemId: String, memberId: String) {}

    suspend fun delete(eventId: String, itemId: String)

    /**
     * « Non concerné » (19/12): who said the list of the event is not for them, updated live. The list
     * leaves their « Ma journée » and stays as it is for the others.
     */
    fun observeOut(eventId: String): Flow<Set<String>> = flowOf(emptySet())

    /** Says « Non concerné » for [memberId] ([out]), or takes it back; [saidBy] is me. */
    suspend fun setOut(eventId: String, memberId: String, saidBy: String, out: Boolean) {}

    /** The lists of the events of [from] and after (la gazette, récit 155), updated live. */
    fun observeLists(from: LocalDate): Flow<List<BringList>> = flowOf(emptyList())
}
