package fr.familia.app.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * A poll (PRD, récits 2 bis et 2 ter): a date poll proposes 2 to 5 dates, each answered yes,
 * maybe or no; a free poll proposes 2 to 6 texts, one or several chosen. A « coup de main »
 * (récit 129 bis) asks who can help on one day, or any day ([HELP_ANY_DAY]): each answers yes or
 * no, and once [HelpAsk.wanted] said yes it is complete and the server makes its event.
 */
data class Poll(
    val id: String,
    val kind: Kind,
    val question: String,
    /** For a date poll, « 2026-12-19 » or « 2026-12-19 12:30 »; see [dateOption]. */
    val options: List<String>,
    val multiple: Boolean,
    val askedIds: List<String>,
    val viewerIds: List<String>,
    val eventId: String?,
    val closesAt: Instant?,
    val closed: Boolean,
    val chosen: Int?,
    val createdEventId: String?,
    val authorId: String,
    val authorName: String,
    val createdAt: Instant?,
    /** What a « coup de main » asks besides the question; null for the other kinds. */
    val help: HelpAsk? = null,
) {
    enum class Kind(val key: String) {
        Date("date"),
        Choice("choice"),
        Help("help"),
    }

    /** A « coup de main » for « Peu importe »: no day, no time, never an event (récit 129 bis). */
    val isAnyDay: Boolean get() = kind == Kind.Help && options.firstOrNull() == HELP_ANY_DAY

    /** The day and the time of a « coup de main », or null for « Peu importe ». */
    val helpDay: Pair<LocalDate, LocalTime?>? get() = if (kind == Kind.Help) options.firstOrNull()?.let(::dateOption) else null

    /** A « coup de main » whose wanted helpers said yes, or closed with its helpers by its author. */
    val isComplete: Boolean get() = kind == Kind.Help && closed && chosen != null

    /** Votes are taken until it is closed or its end date passes. */
    fun isOpen(now: Instant): Boolean = !closed && (closesAt == null || now < closesAt)

    companion object {
        const val MAX_QUESTION = 120
        const val MAX_OPTION = 80
        const val MIN_OPTIONS = 2
        const val MAX_DATES = 5
        const val MAX_CHOICES = 6

        const val MAX_HELPERS = 20
        const val MAX_DETAILS = 500
        const val MAX_PLACE = 120

        /** The one option of a « coup de main » for « Peu importe » (pas de date ni heure). */
        const val HELP_ANY_DAY = "any"

        fun maxOptions(kind: Kind) = when (kind) {
            Kind.Date -> MAX_DATES
            Kind.Choice -> MAX_CHOICES
            Kind.Help -> 1
        }

        /** « 2026-12-19 12:30 » → the day and the time; null when it is not a date option. */
        fun dateOption(option: String): Pair<LocalDate, LocalTime?>? = runCatching {
            val parts = option.split(" ")
            LocalDate.parse(parts[0]) to parts.getOrNull(1)?.let { LocalTime.parse(it) }
        }.getOrNull()

        fun dateOptionKey(day: LocalDate, time: LocalTime?): String =
            if (time == null) day.toString() else "$day ${time.toString().take(5)}"
    }
}

/**
 * A « coup de main » (récit 129 bis): how many helpers are wanted, the details, until when, and
 * where, the same three ways as an event (récit 74): [placeKind] null for « Autre ».
 */
data class HelpAsk(
    val wanted: Int,
    val details: String? = null,
    val endTime: LocalTime? = null,
    val place: String? = null,
    val placeKind: PlaceKind = PlaceKind.Other,
    val placeHouseholdId: String? = null,
)

enum class DateAnswer(val key: String) {
    Yes("yes"),
    Maybe("maybe"),
    No("no"),
}

/** One member's vote: for a date poll one answer per date, for a free poll the indexes chosen. */
data class PollVote(
    val memberId: String,
    /** One per option, in order; null for a date added or changed since (récit 127). */
    val answers: List<DateAnswer?> = emptyList(),
    val choices: List<Int> = emptyList(),
    val votedBy: String,
    /**
     * « Pas concerné » (l'admin, 17/12): a child left out of this poll, no answer given. Not waited
     * for any more, and counted neither in those who answered nor in those asked.
     */
    val out: Boolean = false,
)

/**
 * « 8 sur 12 ont répondu · 1 pas concerné »: those asked who answered, those still counted (the
 * asked less those « pas concerné »), and those « pas concerné ». [known] keeps only the members of
 * the family (a member removed since is left out).
 */
data class PollCount(val answered: Int, val asked: Int, val out: Int)

fun pollCount(poll: Poll, votes: List<PollVote>, known: (String) -> Boolean = { true }): PollCount {
    val asked = poll.askedIds.filter(known).toSet()
    val mine = votes.filter { it.memberId in asked }
    val out = mine.filter { it.out }.map { it.memberId }.toSet()
    val answered = mine.filter { !it.out }.map { it.memberId }.toSet()
    return PollCount(answered = answered.size, asked = asked.size - out.size, out = out.size)
}

/**
 * « Pas concerné » said by one of their adults, not by the child themself (retour d'essai, 19/12): it
 * leaves the child free to answer on their own phone, their answers open, without « Changer » first.
 */
fun PollVote.isOutByOther(): Boolean = out && votedBy.isNotEmpty() && votedBy != memberId

/** Only a child can be « pas concerné », and never by a « coup de main » (l'admin, 17/12). */
fun canBeOut(poll: Poll, member: Member): Boolean = poll.kind != Poll.Kind.Help && member.profile != MemberProfile.Adult

/** How many chose each option of a free poll, or said yes / maybe to each date. */
data class OptionTally(val yes: List<String>, val maybe: List<String> = emptyList())

fun tally(poll: Poll, votes: List<PollVote>): List<OptionTally> = poll.options.indices.map { i ->
    when (poll.kind) {
        Poll.Kind.Choice -> OptionTally(votes.filter { i in it.choices }.map { it.memberId })
        Poll.Kind.Date, Poll.Kind.Help -> OptionTally(
            yes = votes.filter { it.answers.getOrNull(i) == DateAnswer.Yes }.map { it.memberId },
            maybe = votes.filter { it.answers.getOrNull(i) == DateAnswer.Maybe }.map { it.memberId },
        )
    }
}

/**
 * The options in the lead: most yes (then most maybe, for dates). Empty while nobody answered,
 * so the screen highlights nothing.
 */
fun leaders(poll: Poll, votes: List<PollVote>): Set<Int> {
    val tallies = tally(poll, votes)
    val score = tallies.map { it.yes.size * 1000 + it.maybe.size }
    val best = score.maxOrNull() ?: return emptySet()
    if (best == 0) return emptySet()
    return score.indices.filter { score[it] == best }.toSet()
}

/** The members asked who have not answered yet. */
fun notAnswered(poll: Poll, votes: List<PollVote>): List<String> {
    val answered = votes.filter { it.answersAll(poll) }.map { it.memberId }.toSet()
    return poll.askedIds.filter { it !in answered }
}

/**
 * Who can see a poll asking [askedIds]: the author first (the rules check it), the members asked,
 * then the responsible adults of the children asked, who answer for them, and those of a child who
 * asks (a coup de main, PRODUIT 30/11): they see what their child asked.
 */
fun pollViewers(authorId: String, askedIds: List<String>, members: List<Member>): List<String> {
    val byId = members.associateBy { it.id }
    val parents = (askedIds + authorId).flatMap { byId[it]?.parentIds.orEmpty() }
    return (listOf(authorId) + askedIds + parents).distinct()
}

/**
 * A vote that answers the poll as it is now: every date (a date added or changed since has none,
 * récit 127), or at least one choice, or « pas concerné ». Otherwise its member still has to answer.
 */
fun PollVote.answersAll(poll: Poll): Boolean = out || when (poll.kind) {
    Poll.Kind.Date, Poll.Kind.Help -> answers.size == poll.options.size && answers.all { it != null }
    Poll.Kind.Choice -> choices.isNotEmpty()
}

/** Those who said « Je peux » to a « coup de main », in the order they answered. */
fun helpers(poll: Poll, votes: List<PollVote>): List<String> =
    if (poll.kind != Poll.Kind.Help) emptyList() else votes.filter { it.answers.firstOrNull() == DateAnswer.Yes }.map { it.memberId }
