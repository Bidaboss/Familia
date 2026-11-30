package fr.familia.app.core.model

import java.time.Instant
import java.time.LocalDate

/**
 * Récit 135 (PRD rév. 454), « Où est … : ici ou là-bas »: the admin principal pastes once, in
 * Administration › Données, the secret iCal address of a Google calendar of custody. The server reads
 * its all-day events named [CustodyConfig.title] (custody/days); such a day, [CustodyConfig.memberId]
 * is at [CustodyConfig.placeWith] with their children, any other day at [CustodyConfig.placeWithout].
 * The member corrects it by hand for the day (custody/override), until midnight. One config for the
 * whole family; no name, no place and no word is ever written in the code.
 */
data class CustodyConfig(
    val title: String,
    val placeWith: String,
    val placeWithout: String,
    /** « Mot affiché dans le Planning »: the band reads « Lou et Noé avec [word] ». */
    val word: String,
    val householdId: String,
    val memberId: String,
) {
    companion object {
        /** The rules check them too. */
        const val TITLE_MAX = 80
        const val PLACE_MAX = 60
        const val WORD_MAX = 30
    }
}

/** custody/days, written by the server alone after each reading of the calendar. */
data class CustodyDays(
    /** The days of custody, from 7 days ago to 180 days ahead. */
    val days: Set<LocalDate>,
    val hasUrl: Boolean,
    /** The last good reading; null while the calendar was never read. */
    val readAt: Instant?,
    /** The days of custody found from today on. */
    val found: Int,
    /** In French, for the admin; null when the last reading went well. */
    val error: String?,
)

/** Where the member is: the place of custody, or the other one. */
enum class CustodyPlace(val firestoreValue: String) {
    With("with"),
    Without("without"),
    ;

    companion object {
        fun from(value: String?): CustodyPlace? = entries.firstOrNull { it.firestoreValue == value }
    }
}

/** custody/override: « Je suis à… », for [day] only (Paris), then the calendar takes over. */
data class CustodyOverride(val place: CustodyPlace, val day: LocalDate)

/** Everything the screens read; each part is null while its document is missing. */
data class Custody(
    val config: CustodyConfig? = null,
    val days: CustodyDays? = null,
    val override: CustodyOverride? = null,
) {
    /** The calendar was read at least once: its days can be trusted. */
    private val calendarRead: Boolean get() = days != null && days.hasUrl && days.readAt != null

    /** Where the member is on [day], and why; null when nothing tells (no calendar, no choice). */
    fun placeOn(day: LocalDate): CustodyWhere? {
        if (config == null) return null
        if (override != null && override.day == day) return CustodyWhere(override.place, chosen = true)
        if (!calendarRead) return null
        return CustodyWhere(if (day in days!!.days) CustodyPlace.With else CustodyPlace.Without, chosen = false)
    }

    /** The name of [place], as the admin typed it. */
    fun nameOf(place: CustodyPlace): String = when (place) {
        CustodyPlace.With -> config?.placeWith.orEmpty()
        CustodyPlace.Without -> config?.placeWithout.orEmpty()
    }

    /** The custody days of [week] (Monday first), the choice of the day counted. */
    fun custodyDaysIn(dates: List<LocalDate>): Set<LocalDate> =
        dates.filter { placeOn(it)?.place == CustodyPlace.With }.toSet()

    /**
     * The runs of custody that touch [dates] (a week): each run whole, even past the week, so that
     * the band says « du mer. 2 au ven. 4 » or « jusqu'au lun. 9 ». Read from the calendar days
     * around, within 31 days, the choice of the day counted.
     */
    fun runsTouching(dates: List<LocalDate>): List<ClosedRange<LocalDate>> {
        if (dates.isEmpty() || config == null) return emptyList()
        val inside = dates.filter { placeOn(it)?.place == CustodyPlace.With }
        val runs = mutableListOf<ClosedRange<LocalDate>>()
        inside.forEach { day ->
            if (runs.any { day in it }) return@forEach
            var start = day
            var end = day
            repeat(RUN_LOOK) { if (placeOn(start.minusDays(1))?.place == CustodyPlace.With) start = start.minusDays(1) }
            repeat(RUN_LOOK) { if (placeOn(end.plusDays(1))?.place == CustodyPlace.With) end = end.plusDays(1) }
            runs += start..end
        }
        return runs
    }

    private companion object {
        const val RUN_LOOK = 31
    }
}

data class CustodyWhere(val place: CustodyPlace, val chosen: Boolean)

/**
 * The children of the band: the children of the household of the config who list the member among
 * their parents, the eldest first. Their first names come from their profiles.
 */
fun custodyChildren(config: CustodyConfig, family: Family): List<Member> =
    family.members
        .filter { it.profile != MemberProfile.Adult && it.householdId == config.householdId && config.memberId in it.parentIds }
        .sortedWith(compareBy<Member, LocalDate?>(nullsLast()) { it.birthDate }.thenBy { it.firstName })

/**
 * The short name under a day of the Planning: « L'Honor-de-Cos » gives « Honor », « Saint-Malo »
 * gives « Saint », « Lyon » stays « Lyon ». At most 7 letters, so it fits a day box.
 */
fun custodyShortName(place: String): String {
    val trimmed = place.trim()
    val withoutArticle = ARTICLES.firstOrNull { trimmed.startsWith(it, ignoreCase = true) && trimmed.length > it.length }
        ?.let { trimmed.substring(it.length) } ?: trimmed
    val first = withoutArticle.split('-', ' ').firstOrNull { it.isNotBlank() } ?: withoutArticle
    return first.take(SHORT_MAX)
}

private val ARTICLES = listOf("L'", "L’", "Le ", "La ", "Les ")
private const val SHORT_MAX = 7
