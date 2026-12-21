package fr.familia.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The same days as the server (functions/test/series.test.ts), so the app and it agree. */
class SeriesRuleTest {

    private fun d(text: String) = LocalDate.parse(text)
    private fun days(rule: SeriesRule, to: String) = rule.days(d(to)).map { it.toString() }

    @Test
    fun `every week and every 2 weeks`() {
        assertEquals(listOf("2027-01-05", "2027-01-12", "2027-01-19"), days(SeriesRule(RepeatFreq.Weekly, start = d("2027-01-05")), "2027-01-20"))
        assertEquals(listOf("2027-01-05", "2027-01-19"), days(SeriesRule(RepeatFreq.Weekly, 2, start = d("2027-01-05")), "2027-01-20"))
    }

    @Test
    fun `the 31 of each month only where it exists`() {
        val rule = SeriesRule(RepeatFreq.Monthly, 1, MonthlyBy.Date, d("2027-01-31"))
        assertEquals(listOf("2027-01-31", "2027-03-31", "2027-05-31"), days(rule, "2027-06-30"))
    }

    @Test
    fun `the last day of each month from a 31 (audit 21-12, F14)`() {
        val rule = SeriesRule(RepeatFreq.Monthly, 1, MonthlyBy.Last, d("2027-01-31"))
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"), days(rule, "2027-04-30"))
    }

    @Test
    fun `the last day choice only from a 29, 30 or 31`() {
        assertEquals(false, offersLastDay(d("2027-01-28")))
        assertEquals(true, offersLastDay(d("2027-01-29")))
        assertEquals(RepeatChoice.MonthlyLast, choiceOf(ruleFor(RepeatChoice.MonthlyLast, RepeatEnd.Never, d("2027-01-31"))!!).first)
    }

    @Test
    fun `a 5th Sunday only in the months that have one`() {
        val rule = SeriesRule(RepeatFreq.Monthly, 1, MonthlyBy.Weekday, d("2027-01-31"))
        assertEquals(listOf("2027-01-31", "2027-05-30"), days(rule, "2027-06-30"))
    }

    @Test
    fun `the 1st Sunday of each month`() {
        val rule = SeriesRule(RepeatFreq.Monthly, 1, MonthlyBy.Weekday, d("2027-01-03"))
        assertEquals(listOf("2027-01-03", "2027-02-07", "2027-03-07"), days(rule, "2027-03-31"))
    }

    @Test
    fun `a 29 February only in leap years`() {
        val rule = SeriesRule(RepeatFreq.Yearly, start = d("2028-02-29"))
        assertEquals(listOf("2028-02-29", "2032-02-29"), days(rule, "2033-01-01"))
    }

    @Test
    fun `an end day and a number of times`() {
        assertEquals(listOf("2027-01-05", "2027-01-12"), days(SeriesRule(RepeatFreq.Weekly, start = d("2027-01-05"), until = d("2027-01-15")), "2027-12-31"))
        assertEquals(3, SeriesRule(RepeatFreq.Weekly, start = d("2027-01-05"), count = 3).days(d("2027-12-31")).size)
    }

    @Test
    fun `the days still to come before a day leave out the past and those taken out`() {
        val series = EventSeries(
            "s1", "Piscine", null, null, null, EventTarget.ForFamily, "a", "Camille",
            SeriesRule(RepeatFreq.Weekly, start = d("2027-01-05")), exdates = listOf(d("2027-01-19")),
        )
        assertEquals(listOf(d("2027-01-12")), series.comingBefore(d("2027-01-26"), today = d("2027-01-10")))
        assertEquals(emptyList<LocalDate>(), series.comingBefore(d("2027-01-12"), today = d("2027-01-10")))
    }

    @Test
    fun `a choice and its end come back from the rule`() {
        val start = d("2027-01-03")
        RepeatChoice.entries.filter { it != RepeatChoice.None }.forEach { choice ->
            // « Le dernier jour du mois » is only offered from a 29, 30 or 31.
            val from = if (choice == RepeatChoice.MonthlyLast) d("2027-01-31") else start
            listOf(RepeatEnd.Never, RepeatEnd.OnDay(d("2027-06-01")), RepeatEnd.After(5)).forEach { end ->
                assertEquals(choice to end, choiceOf(ruleFor(choice, end, from)!!))
            }
        }
        assertNull(ruleFor(RepeatChoice.None, RepeatEnd.Never, start))
        // From a 3, « dernier jour » would mean the 3: it is saved as « le 3 de chaque mois ».
        assertEquals(MonthlyBy.Date, ruleFor(RepeatChoice.MonthlyLast, RepeatEnd.Never, start)!!.monthlyBy)
    }
}
