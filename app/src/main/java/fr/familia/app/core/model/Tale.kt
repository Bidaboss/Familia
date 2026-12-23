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
    /** The time of the story (concours de fins, 21/12): written, its ends written, voted, revealed. */
    val status: TaleStatus = if (revealed) TaleStatus.Revealed else TaleStatus.Open,
    /** When the ends are written, when the vote opens (planned, moved forward when a time comes sooner). */
    val endingAt: Instant? = null,
    val votingAt: Instant? = null,
    /** « L'histoire sans fin touche à sa fin » rang (the 27th sentence or the day before the 7th day). */
    val warned: Boolean = false,
    /** The ends written so far (while they are written), or offered to the vote. */
    val endsCount: Int = 0,
    /** While the family votes: the ends without their authors, in the server's order. */
    val ends: List<TaleBallotEnd> = emptyList(),
    /** Once revealed: the end the family chose (« Fin »), with its author like a sentence; null without one. */
    val end: TaleLine? = null,
    /** Once revealed: the other ends, mixed, with their authors (« Les autres fins »). */
    val otherEnds: List<TaleLine> = emptyList(),
    /** When the server last wrote the story; while it is written, the time of its last sentence. */
    val updatedAt: Instant? = null,
) {
    /**
     * When the story being written last moved: its last sentence, then the opening of the ends, then
     * of the vote. An end written or a vote does not count, though the server changes [updatedAt].
     */
    val movedAt: Instant? get() = when (status) {
        TaleStatus.Open -> updatedAt
        TaleStatus.Ending -> endingAt
        TaleStatus.Voting -> votingAt
        TaleStatus.Revealed -> revealedAt
    } ?: startedAt

    /** Sentences are still written (« Écrire la suite »). */
    val writing: Boolean get() = status == TaleStatus.Open

    /**
     * « Plus que 3 phrases avant la fin », 2, then 1 (« Encore une phrase ») from the 27th sentence
     * (l’admin, 21/12); null before, or once the ends are written.
     */
    val countdown: Int? get() = (MAX_LINES - count).takeIf { writing && count >= WARN_LINES && it > 0 }

    /** « Demain, on écrit la fin »: the day before the 7th day rang before the 27th sentence. */
    val endsTomorrow: Boolean get() = writing && warned && countdown == null

    /** What one reads of the story being written: the two last sentences, or [last] alone. */
    val shown: List<String> get() = recent.filter { it.isNotBlank() }.takeLast(RECENT).ifEmpty { listOf(last).filter { it.isNotBlank() } }

    /** The ends written, once revealed: the chosen one and the others (« 5 fins »). */
    val endsTotal: Int get() = (if (end != null) 1 else 0) + otherEnds.size

    /** The first sentence, once revealed (the title in « Nos histoires »). */
    val first: String get() = lines.firstOrNull { !it.hidden }?.text.orEmpty()

    companion object {
        /** The longest sentence. */
        const val MAX_TEXT = 200

        /** The last sentences one reads while the story is written (l'admin, 20/12: 2 with the bookmark). */
        const val RECENT = 2

        /** Sentences of others to wait for after one's last (158 ter). */
        const val WAIT = 2

        /** « Passer à la fin » (the admin principal) is offered from this many sentences. */
        const val MIN_TO_REVEAL = 2

        /** The ends are written at this many sentences (the server's TALE_MAX_LINES). */
        const val MAX_LINES = 30

        /** The countdown begins at this sentence (« Plus que 3 phrases »). */
        const val WARN_LINES = MAX_LINES - 3
    }
}

/** The four times of a story (concours de fins): `open`, `ending`, `voting`, `revealed`. */
enum class TaleStatus {
    Open, Ending, Voting, Revealed;

    companion object {
        fun of(value: String?): TaleStatus? = when (value) {
            "open" -> Open
            "ending" -> Ending
            "voting" -> Voting
            "revealed" -> Revealed
            else -> null
        }
    }
}

/** An end offered to the vote: its [key] (what a vote names), its text, never its author. */
data class TaleBallotEnd(val key: String, val text: String)

/**
 * The ends as [memberId] reads them: mixed in an order of their own, the same each time they open
 * the volet, another one for each member (maquette I).
 */
fun taleBallot(tale: Tale, memberId: String): List<TaleBallotEnd> {
    val seed = "$memberId:${tale.id}".hashCode()
    return tale.ends.sortedWith(compareBy<TaleBallotEnd> { mixBits(seed * 31 + it.key.hashCode()) }.thenBy { it.key })
}

/** A strong mix of the bits (the end of MurmurHash3): a close seed gives a far order. */
private fun mixBits(x: Int): Int {
    var h = x
    h = h xor (h ushr 16)
    h *= 0x45d9f3b
    h = h xor (h ushr 16)
    h *= 0x45d9f3b
    return h xor (h ushr 16)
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

/**
 * What only I read of a story: « Tu l'as lancée », the place of my last sentence, « Pas cette fois »
 * for each time, « Ta fin » and its key, « Ton vote » (the key of an end), and the same for each
 * child without the app I write for ([kids]).
 */
data class TaleMine(
    val started: Boolean = false,
    val lastAt: Int? = null,
    val skipped: Boolean = false,
    val skippedEnd: Boolean = false,
    val skippedVote: Boolean = false,
    val end: String? = null,
    val endKey: String? = null,
    val vote: String? = null,
    val kids: Map<String, TaleVoice> = emptyMap(),
) {
    /** My own part, or that of the child [forId]. */
    fun voice(forId: String?): TaleVoice = if (forId == null) TaleVoice(end, endKey, vote) else kids[forId] ?: TaleVoice()
}

/** One voice of the contest: the end written and the vote, for me or for a child. */
data class TaleVoice(val end: String? = null, val endKey: String? = null, val vote: String? = null)

/**
 * The voices still to give in the present time: me, then each child of [kidIds] I write for, while
 * the ends are written (no end yet) or voted (no vote yet). Empty otherwise.
 */
fun taleVoicesLeft(tale: Tale, mine: TaleMine?, kidIds: List<String>): List<String?> {
    val voices = listOf<String?>(null) + kidIds
    return when (tale.status) {
        TaleStatus.Ending -> voices.filter { (mine ?: TaleMine()).voice(it).end == null }
        TaleStatus.Voting -> voices.filter { (mine ?: TaleMine()).voice(it).vote == null }
        else -> emptyList()
    }
}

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
