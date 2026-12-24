package fr.familia.app.core.model

import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * The years of the défis (récit 35 ter, arbres-defis-v2): a year runs from December to November,
 * the first from December 2026. Its tree grows one stage a month (1 in December … 12 in November),
 * bears fruit the months that bloomed (one member with the app took part is enough), and welcomes one
 * more animal after each month that bloomed, once that month is over.
 */
data class DefiYear(
    /** 1 for December 2026 → November 2027, then 2… */
    val index: Int,
    val start: YearMonth,
    /** 1 to 12: the stage of the tree this month. */
    val stage: Int,
    /** The stages of the months that bloomed, this month included. */
    val fruitedStages: Set<Int>,
    /** The animals settled: the months that bloomed and are over. */
    val animals: Int,
) {
    val end: YearMonth get() = start.plusMonths(11)

    companion object {
        val FIRST: YearMonth = YearMonth.of(2026, 12)

        /** The year of [month] with the months of [bloomed] (AAAA-MM, other years ignored). */
        fun of(month: YearMonth, bloomed: Collection<String>): DefiYear {
            val since = ChronoUnit.MONTHS.between(FIRST, month).coerceAtLeast(0).toInt()
            val start = FIRST.plusMonths((since / 12 * 12).toLong())
            val stage = since % 12 + 1
            val stages = bloomed.mapNotNull { runCatching { YearMonth.parse(it) }.getOrNull() }
                .filter { !it.isBefore(start) && !it.isAfter(month) }
                .map { ChronoUnit.MONTHS.between(start, it).toInt() + 1 }
                .toSet()
            return DefiYear(since / 12 + 1, start, stage, stages, animals = stages.count { it < stage })
        }

        /** The years over before [month], each at its end (stage 12), the oldest first: the forest. */
        fun pastYears(month: YearMonth, bloomed: Collection<String>): List<DefiYear> {
            val current = of(month, bloomed)
            return (1 until current.index).map { i -> of(FIRST.plusMonths((i * 12 - 1).toLong()), bloomed).let { it.copy(animals = it.fruitedStages.size) } }
        }
    }
}
