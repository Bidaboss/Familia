package fr.familia.app.core.model

import androidx.compose.ui.graphics.Color
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The 8 dark tints of a défi (spec « Le ticket joyeux »): the band of its card goes from [top] to
 * [bottom], and white text stays readable on both (≥ 4.5:1). [key] is the value kept in Firestore,
 * the same list as the rules (defiList) and the functions (defis.ts, DEFI_COLORS).
 */
enum class DefiColor(val key: String, val top: Color, val bottom: Color) {
    Forest("forest", Color(0xFF2E6B47), Color(0xFF143A26)),
    Plum("plum", Color(0xFF6B3470), Color(0xFF3A1840)),
    Ocean("ocean", Color(0xFF235A8A), Color(0xFF12304D)),
    Berry("berry", Color(0xFF9A2350), Color(0xFF5A1230)),
    Night("night", Color(0xFF353B70), Color(0xFF151933)),
    Rust("rust", Color(0xFFA0421F), Color(0xFF5E230F)),
    Teal("teal", Color(0xFF17706F), Color(0xFF0B3B3B)),
    Cocoa("cocoa", Color(0xFF6A4630), Color(0xFF352217)),
    ;

    companion object {
        fun of(key: String?): DefiColor = entries.firstOrNull { it.key == key } ?: Forest
    }
}

/** How one takes part: a photo or a few words, or a news (« Une actualité »). */
enum class DefiParticipation(val key: String) {
    PhotoOrWord("photoOrWord"),
    News("news"),
    ;

    companion object {
        fun of(key: String?): DefiParticipation = entries.firstOrNull { it.key == key } ?: PhotoOrWord
    }
}

/** What the admin principal writes for a défi of the list (récit 35 ter). */
data class DefiDraft(
    val emoji: String = "🏆",
    val title: String = "",
    val sentence: String = "",
    val button: String = "",
    val color: DefiColor = DefiColor.Forest,
    val participation: DefiParticipation = DefiParticipation.PhotoOrWord,
) {
    val canSave: Boolean get() = title.isNotBlank() && button.isNotBlank() && emoji.isNotBlank()

    fun trimmed(): DefiDraft = copy(emoji = emoji.trim(), title = title.trim(), sentence = sentence.trim(), button = button.trim())

    companion object {
        const val MAX_TITLE = 60
        const val MAX_SENTENCE = 200
        const val MAX_BUTTON = 40
        const val MAX_EMOJI = 16
    }
}

/**
 * A défi of the list in Administration (defiList/{id}). [proposedMonth] is set by the server when
 * it launches it, the 1st at 9 h; until then it waits in the order of [rank].
 */
data class DefiItem(
    val id: String,
    val draft: DefiDraft,
    val rank: Int,
    val proposedMonth: YearMonth?,
)

/** The list cut in three, as Administration shows it: en cours, à venir dans l'ordre, déjà proposés. */
data class DefiSections(
    val current: DefiItem?,
    /** In the order of the list, each with the month it will be proposed. */
    val upcoming: List<Pair<DefiItem, YearMonth>>,
    /** The most recent first. */
    val done: List<DefiItem>,
) {
    val isExhausted: Boolean get() = upcoming.isEmpty()

    companion object {
        /**
         * The months are computed from the order: the first waiting défi is for this month while
         * no défi was proposed for it (the server launches it at its next run), else for the next.
         */
        fun of(items: List<DefiItem>, now: YearMonth): DefiSections {
            val current = items.firstOrNull { it.proposedMonth == now }
            val waiting = items.filter { it.proposedMonth == null }.sortedWith(compareBy({ it.rank }, { it.id }))
            val first = if (current != null) now.plusMonths(1) else now
            return DefiSections(
                current = current,
                upcoming = waiting.mapIndexed { i, item -> item to first.plusMonths(i.toLong()) },
                done = items.filter { it.proposedMonth != null && it.proposedMonth < now }.sortedByDescending { it.proposedMonth },
            )
        }
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)

/** « Janvier 2027 ». */
fun YearMonth.defiLabel(): String = format(monthFormat).replaceFirstChar { it.titlecase(Locale.FRENCH) }

/**
 * The défi of a month (defis/{AAAA-MM}), written by the server: what the list said when it was
 * launched, who took part (each once) and how many publications. Never a count per person.
 */
data class MonthDefi(
    val month: YearMonth,
    val draft: DefiDraft,
    val participantIds: Set<String> = emptySet(),
    val posts: Int = 0,
    val bloomed: Boolean = false,
    val ended: Boolean = false,
    val startedAt: java.time.Instant? = null,
) {
    /** The days left, today included (1 on the last day); 0 once the month is over. */
    fun daysLeft(today: java.time.LocalDate): Int =
        if (YearMonth.from(today) == month) month.lengthOfMonth() - today.dayOfMonth + 1 else 0

    /** « 3 / 9 »: among [withApp] (the members with the app), those who took part. */
    fun took(withApp: List<Member>): Int = withApp.count { it.id in participantIds }

    /** The chip of Publier and the label of a publication: « 🏆 Défi · Le mois de Noël ». */
    val chipLabel: String get() = "🏆 Défi · ${draft.title}"

    /** « NOUVEAU DÉFI ! » the first 3 days, then « Défi de décembre ». */
    fun isNew(today: java.time.LocalDate): Boolean = YearMonth.from(today) == month && today.dayOfMonth <= NEW_DAYS

    companion object {
        const val NEW_DAYS = 3
    }
}

/** Those who count for a défi: every member but a child without the app. */
fun defiMembers(family: Family): List<Member> = family.members.filter { it.profile != MemberProfile.ChildWithoutApp }
