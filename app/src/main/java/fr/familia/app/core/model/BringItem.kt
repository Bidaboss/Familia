package fr.familia.app.core.model

import java.time.Instant
import java.time.LocalDate

/**
 * One line of « À apporter » (PRD, récit 4 bis, récit 155): something to bring to an event, and who
 * took it ([takerId] null while it is free). Its label never changes once added.
 * « Plusieurs possibles » ([many]): several bring it, [takerIds], and [takerId] stays null.
 */
data class BringItem(
    val id: String,
    val label: String,
    val authorId: String,
    val takerId: String?,
    val takerName: String?,
    /** A recipe of the book joined when the line was added (« Joindre une recette »), or null. */
    val recipeId: String? = null,
    /** « Plusieurs personnes peuvent en apporter » (récit 155), set when the line is added. */
    val many: Boolean = false,
    /** Those who bring a line [many], in the order they said it. */
    val takerIds: List<String> = emptyList(),
) {
    /** Who brings it: its taker, or every one of a line « plusieurs possibles ». */
    val takers: List<String> get() = if (many) takerIds else listOfNotNull(takerId)

    /** Counted « pris » from its first taker (spec §carte). */
    val isTaken: Boolean get() = takers.isNotEmpty()

    companion object {
        const val MAX_LABEL = 60

        /** The rules keep 30 takers at most on a line « plusieurs possibles ». */
        const val MAX_TAKERS = 30
    }
}

/**
 * bringLists/{eventId} (récit 155), written by the functions: an event of [date] has a list of
 * [lines], [taken] of them taken, since [firstAt]: the card of the gazette stands there, until J-2
 * brings it back up once at [resurfacedAt] when something is still free (règle 3).
 */
data class BringList(
    val eventId: String,
    val date: LocalDate,
    val lines: Int,
    val taken: Int,
    val firstAt: Instant,
    val resurfacedAt: Instant? = null,
) {
    /** Where the card stands in the gazette. */
    val at: Instant get() = resurfacedAt?.takeIf { it.isAfter(firstAt) } ?: firstAt
}
