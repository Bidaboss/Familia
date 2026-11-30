package fr.familia.app.feature.polls.edit

import fr.familia.app.core.model.HelpAsk
import fr.familia.app.core.model.PlaceKind
import fr.familia.app.core.model.Poll
import fr.familia.app.feature.polls.lastDayOf
import java.time.LocalDate
import java.time.LocalTime

/** One proposed date of a date poll; [day] is null until it is picked. */
data class DateChoice(val day: LocalDate? = null, val time: LocalTime? = null)

/** What the « Nouveau sondage » and « Modifier le sondage » forms hold. */
data class PollForm(
    val kind: Poll.Kind = Poll.Kind.Date,
    val question: String = "",
    val dates: List<DateChoice> = listOf(DateChoice(), DateChoice()),
    val choices: List<String> = listOf("", ""),
    val multiple: Boolean = false,
    val askedIds: Set<String> = emptySet(),
    /** The last day answers are taken; null: until the author ends it. */
    val closesOn: LocalDate? = null,
    /** Asked from an event: what it is about, to fill the question; never stored. */
    val motive: PollMotive? = null,
    /** A « coup de main » (récit 129 bis): its one day and hours, or « Peu importe »… */
    val help: HelpForm = HelpForm(),
) {
    /**
     * The options as stored: the dates picked, without duplicates and in order, or the texts
     * typed, trimmed and without duplicates. Empty slots are left out.
     */
    fun options(): List<String> = when (kind) {
        Poll.Kind.Date -> dates
            .mapNotNull { choice -> choice.day?.let { it to choice.time } }
            .distinct()
            .sortedWith(compareBy({ it.first }, { it.second != null }, { it.second }))
            .map { (day, time) -> Poll.dateOptionKey(day, time) }
        Poll.Kind.Choice -> choices.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        Poll.Kind.Help -> when {
            help.anyDay -> listOf(Poll.HELP_ANY_DAY)
            help.day != null -> listOf(Poll.dateOptionKey(help.day, help.start))
            else -> emptyList()
        }
    }

    val canAddOption: Boolean
        get() = when (kind) {
            Poll.Kind.Date -> dates.size < Poll.MAX_DATES
            Poll.Kind.Choice -> choices.size < Poll.MAX_CHOICES
            Poll.Kind.Help -> false
        }

    val canRemoveOption: Boolean
        get() = when (kind) {
            Poll.Kind.Date -> dates.size > Poll.MIN_OPTIONS
            Poll.Kind.Choice -> choices.size > Poll.MIN_OPTIONS
            Poll.Kind.Help -> false
        }
}

/**
 * What a « coup de main » asks besides the question (maquette coup-de-main-sondage.png, page 2):
 * the details, one day with its hours or « Peu importe », where (like an event, récit 74), and how
 * many helpers are wanted.
 */
data class HelpForm(
    val details: String = "",
    val day: LocalDate? = null,
    val anyDay: Boolean = false,
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val placeKind: PlaceKind = PlaceKind.Household,
    val place: String = "",
    val placeHouseholdId: String? = null,
    val wanted: Int = 1,
) {
    /** What is stored with the poll; the times and the place are dropped for « Peu importe » times. */
    fun ask(): HelpAsk = HelpAsk(
        wanted = wanted.coerceIn(1, Poll.MAX_HELPERS),
        details = details.trim().ifEmpty { null },
        endTime = end.takeIf { !anyDay && start != null },
        place = place.trim().ifEmpty { null },
        placeKind = if (place.isBlank()) PlaceKind.Other else placeKind,
        placeHouseholdId = placeHouseholdId.takeIf { placeKind == PlaceKind.Household && place.isNotBlank() },
    )
}

enum class PollFormError {
    QuestionMissing,
    QuestionTooLong,
    TooFewOptions,
    OptionTooLong,
    DatePast,
    NobodyAsked,
    ClosesPast,

    /** A « coup de main »: no day and not « Peu importe ». */
    HelpDayMissing,

    /** A « coup de main »: it ends before it starts. */
    HelpEndBeforeStart,
    HelpDetailsTooLong,
    HelpPlaceTooLong,
}

/** [kept]: the options of a poll being modified, whose dates may have passed meanwhile (récit 127). */
fun validate(form: PollForm, today: LocalDate, kept: Set<String> = emptySet()): Set<PollFormError> = buildSet {
    val question = form.question.trim()
    if (question.isEmpty()) add(PollFormError.QuestionMissing)
    if (question.length > Poll.MAX_QUESTION) add(PollFormError.QuestionTooLong)
    if (form.kind == Poll.Kind.Help) {
        val help = form.help
        if (form.options().isEmpty()) add(PollFormError.HelpDayMissing)
        if (!help.anyDay && help.day != null && help.day < today) add(PollFormError.DatePast)
        if (!help.anyDay && help.start != null && help.end != null && help.end <= help.start) add(PollFormError.HelpEndBeforeStart)
        if (help.details.trim().length > Poll.MAX_DETAILS) add(PollFormError.HelpDetailsTooLong)
        if (help.place.trim().length > Poll.MAX_PLACE) add(PollFormError.HelpPlaceTooLong)
    } else if (form.options().size < Poll.MIN_OPTIONS) {
        add(PollFormError.TooFewOptions)
    }
    if (form.kind == Poll.Kind.Choice && form.choices.any { it.trim().length > Poll.MAX_OPTION }) add(PollFormError.OptionTooLong)
    if (form.kind == Poll.Kind.Date && form.dates.any { it.day != null && it.day < today && Poll.dateOptionKey(it.day, it.time) !in kept }) {
        add(PollFormError.DatePast)
    }
    if (form.askedIds.isEmpty()) add(PollFormError.NobodyAsked)
    if (form.closesOn != null && form.closesOn < today) add(PollFormError.ClosesPast)
}

/** The form of a poll to modify (récit 127): its question, options and end date as they are. */
fun formOf(poll: Poll): PollForm = PollForm(
    kind = poll.kind,
    question = poll.question,
    dates = if (poll.kind == Poll.Kind.Date) {
        poll.options.mapNotNull { Poll.dateOption(it) }.map { (day, time) -> DateChoice(day, time) }
    } else {
        PollForm().dates
    },
    choices = if (poll.kind == Poll.Kind.Choice) poll.options else PollForm().choices,
    multiple = poll.multiple,
    askedIds = poll.askedIds.toSet(),
    closesOn = poll.closesAt?.let(::lastDayOf),
)
