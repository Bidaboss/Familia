package fr.familia.app.core.model

import java.time.Instant

/**
 * « L'histoire sans fin » (récits 158, 158 bis, 158 ter): the family writes a story one sentence at a
 * time. While it is written, a phone reads only [count], the [last] sentence and the two last ones
 * ([recent], l'admin 20/12) without their authors, and the day it shows ([revealAt]); once revealed, every sentence with its author ([lines]). Everything is
 * written by the function « tale » of the server. See docs/data-model.md.
 */
data class Tale(
    val id: String,
    val revealed: Boolean,
    val count: Int,
    val last: String,
    val startedAt: Instant?,
    val revealAt: Instant?,
    val revealedAt: Instant? = null,
    val lines: List<TaleLine> = emptyList(),
    val starterId: String? = null,
    val starterName: String = "",
    val authorCount: Int = 0,
    /** Brought back to the gazette as a souvenir (158 bis): when, and by whom. */
    val souvenirAt: Instant? = null,
    val souvenirById: String? = null,
    val souvenirByName: String = "",
    /** The last sentences, the oldest first (empty on a story written before 20/12; three before the bookmark). */
    val recent: List<String> = emptyList(),
) {
    /** What one reads of the story being written: the two last sentences, or [last] alone. */
    val shown: List<String> get() = recent.filter { it.isNotBlank() }.takeLast(RECENT).ifEmpty { listOf(last).filter { it.isNotBlank() } }

    /** The first sentence, once revealed (the title in « Nos histoires »). */
    val first: String get() = lines.firstOrNull { !it.hidden }?.text.orEmpty()

    companion object {
        /** The longest sentence. */
        const val MAX_TEXT = 200

        /** The last sentences one reads while the story is written (l'admin, 20/12: 2 with the bookmark). */
        const val RECENT = 2

        /** Sentences of others to wait for after one's last (158 ter). */
        const val WAIT = 2

        /** « Dévoiler » is offered from this many sentences. */
        const val MIN_TO_REVEAL = 2
    }
}

/** One sentence of a revealed story: who it counts for ([authorId]), who wrote it for a child ([byId]). */
data class TaleLine(
    val text: String,
    val authorId: String,
    val authorName: String,
    val byId: String? = null,
    val byName: String = "",
    /** Hidden by the admin principal: no text, no author. */
    val hidden: Boolean = false,
)

/** What only I read of a story: « Tu l'as lancée », the place of my last sentence, « Pas cette fois ». */
data class TaleMine(
    val started: Boolean = false,
    val lastAt: Int? = null,
    val skipped: Boolean = false,
)

/**
 * How many sentences of others are still missing before I write again (0: I may). The last author
 * waits 2, the one before 1 (158 ter): the same count as the server's.
 */
fun taleWait(count: Int, mine: TaleMine?): Int {
    val at = mine?.lastAt ?: return 0
    return when (at) {
        count -> Tale.WAIT
        count - 1 -> Tale.WAIT - 1
        else -> 0
    }
}

/** A sentence as the server keeps it: line breaks turned into spaces, trimmed. */
fun cleanTaleText(text: String): String = text.replace(Regex("""\s*[\r\n]+\s*"""), " ").trim()

/** May [me] write for [child] (« J'écris pour »): a child without the app that [me] looks after. */
fun writesTaleFor(me: Member, child: Member): Boolean =
    child.profile == MemberProfile.ChildWithoutApp && caresFor(me, child)

/** What the server answered to an action on a story. */
sealed interface TaleResult {
    data class Done(val taleId: String) : TaleResult

    /** Someone wrote just before: the new [last] sentence and [count] (maquette E). */
    data class Moved(val count: Int, val last: String) : TaleResult

    /** I am one of the two last authors: [missing] sentences of others to wait for (maquette F). */
    data class Wait(val missing: Int) : TaleResult

    /** Refused: a story already open, the story closed, a text too long, not allowed, already done. */
    data class Refused(val reason: String) : TaleResult
}
