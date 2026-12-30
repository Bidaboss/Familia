package fr.familia.app.core.model

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * « Qui est-ce ? » (PRD, récits 43 et 131): an old photo scanned by a member. The family guesses who
 * is on it and the year; everything shows at the date its author chose ([revealAt], 18 h). Before,
 * one sees only who answered ([guessers], kept by the server). No score. See docs/data-model.md.
 */
data class WhoIsItPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    /** « Un mariage, au printemps »: may be empty. */
    val hint: String,
    val createdAt: Instant?,
    /** The reveal; null for a photo published before v2, which counts as revealed. */
    val revealAt: Instant? = null,
    /** Revealed as soon as every member with the app, its author left out, has answered. */
    val revealEarly: Boolean = true,
    /** Who answered, never what. */
    val guessers: List<String> = emptyList(),
    /** The faces to name (30/12); without any, one text names everyone. Then its author judges the guesses, so reads them as they come. */
    val faces: List<WhoIsItFace> = emptyList(),
) {
    val photoPath: String get() = "whoIsIt/$authorId/$id/photo.jpg"
    val thumbPath: String get() = "whoIsIt/$authorId/$id/photo-thumb.jpg"

    /** The rules open the answer and the guesses of the others from this moment. */
    fun isRevealed(now: Instant): Boolean = revealAt == null || !revealAt.isAfter(now)

    companion object {
        const val MAX_HINT = 140
        const val MAX_WHO = 80
        const val MAX_FACES = 20
        const val FIRST_YEAR = 1850

        /** The reveal is always at 18 h (spec du 30/11), 30 days ahead at most. */
        val REVEAL_TIME: LocalTime = LocalTime.of(18, 0)
        const val MAX_REVEAL_DAYS = 30L
        const val DEFAULT_REVEAL_DAYS = 3L
    }
}

/** How the author picks the reveal: « Dans 3 jours » (by default), « Dimanche prochain », a date. */
enum class WhoIsItRevealChoice(val key: String) {
    InThreeDays("3days"),
    NextSunday("sunday"),
    OnDate("date"),
    ;

    companion object {
        fun fromKey(key: String?): WhoIsItRevealChoice = entries.firstOrNull { it.key == key } ?: InThreeDays
    }
}

/** 18 h on [day], in the family's time zone. */
fun whoIsItRevealAt(day: LocalDate, zone: ZoneId): Instant = day.atTime(WhoIsItPost.REVEAL_TIME).atZone(zone).toInstant()

/** The next Sunday after [today] (a week later when today is Sunday). */
fun nextSunday(today: LocalDate): LocalDate = today.with(TemporalAdjusters.next(DayOfWeek.SUNDAY))

/** The days the date picker offers: tomorrow (today if 18 h is still ahead) to 30 days ahead. */
fun whoIsItRevealDays(now: Instant, zone: ZoneId): ClosedRange<LocalDate> {
    val today = now.atZone(zone).toLocalDate()
    val first = if (whoIsItRevealAt(today, zone).isAfter(now)) today else today.plusDays(1)
    return first..today.plusDays(WhoIsItPost.MAX_REVEAL_DAYS)
}

/** The day of the reveal for [choice]; null for a date not picked yet or out of the range. */
fun whoIsItRevealDay(choice: WhoIsItRevealChoice, picked: LocalDate?, now: Instant, zone: ZoneId): LocalDate? {
    val today = now.atZone(zone).toLocalDate()
    return when (choice) {
        WhoIsItRevealChoice.InThreeDays -> today.plusDays(WhoIsItPost.DEFAULT_REVEAL_DAYS)
        WhoIsItRevealChoice.NextSunday -> nextSunday(today)
        WhoIsItRevealChoice.OnDate -> picked?.takeIf { it in whoIsItRevealDays(now, zone) }
    }
}

/** « Dévoilé dans n jours »: the days of the calendar until the reveal, 0 on its day. */
fun whoIsItDaysLeft(revealAt: Instant, now: Instant, zone: ZoneId): Long =
    ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), revealAt.atZone(zone).toLocalDate()).coerceAtLeast(0)

/** The soft badges once revealed (récit 131, point 6): never a score, never a ranking. */
enum class WhoIsItBadge { Found, GoodYear, DontKnow }

/** « ✓ Trouvé » when the name matches the answer (case, accents and spaces aside), « 🎯 » for the year. */
fun whoIsItBadges(guess: WhoIsItGuess, answer: WhoIsItAnswer?): Set<WhoIsItBadge> {
    if (guess.who.isBlank()) return setOf(WhoIsItBadge.DontKnow)
    if (answer == null) return emptySet()
    return buildSet {
        val said = whoIsItPlain(guess.who)
        val right = whoIsItPlain(answer.who)
        if (said.isNotEmpty() && (said == right || right.contains(said) || said.contains(right))) add(WhoIsItBadge.Found)
        if (guess.year != null && guess.year == answer.year) add(WhoIsItBadge.GoodYear)
    }
}

/** Case, accents, spaces and punctuation aside. */
internal fun whoIsItPlain(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

/** Who is on the photo and when, written by its author; [personId] is someone of the tree (récit 40). */
data class WhoIsItAnswer(
    val who: String,
    val year: Int?,
    val personId: String? = null,
    /** One per face, in their order; [who] is then their summary. */
    val names: List<WhoIsItName> = emptyList(),
)

/** One guess, in the name of [memberId]; an empty [who] is « Je ne sais pas ». Changed until the reveal. */
data class WhoIsItGuess(
    val memberId: String,
    val name: String,
    val who: String,
    val year: Int?,
    /** One per face, in their order; empty from an app from before the faces. */
    val names: List<WhoIsItName> = emptyList(),
)

/** A year typed as text: blank gives no year, anything else must be a year the rules accept. */
fun parseWhoIsItYear(text: String, thisYear: Int): Result<Int?> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return Result.success(null)
    val year = trimmed.toIntOrNull()
    return if (year != null && year in WhoIsItPost.FIRST_YEAR..thisYear) Result.success(year) else Result.failure(IllegalArgumentException(trimmed))
}
