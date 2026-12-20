package fr.familia.app.feature.usage

import fr.familia.app.core.model.DayUsage
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Reaction
import fr.familia.app.core.model.UsageDay
import fr.familia.app.core.model.UsageScreen
import fr.familia.app.feature.goodnews.goodNews
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageReportTest {
    private val today = LocalDate.of(2026, 11, 21)

    private fun member(id: String, profile: MemberProfile = MemberProfile.Adult, parents: List<String> = emptyList()) =
        Member(id, id.replaceFirstChar { it.uppercase() }, null, null, "h1", profile, false, parents, null)

    private val adult = member("alix")
    private val other = member("bruno")
    private val child = member("chloe", MemberProfile.ChildWithApp, listOf("alix"))
    private val baby = member("dany", MemberProfile.ChildWithoutApp, listOf("alix"))

    private fun day(member: Member, back: Long, opens: Int, vararg seconds: Pair<UsageScreen, Int>) =
        UsageDay(member.id, today.minusDays(back), DayUsage(opens, seconds.associate { (s, n) -> s.key to n }))

    @Test
    fun onlyMembersWithTheAppAreCounted() {
        assertEquals(listOf("alix", "bruno", "chloe"), UsageReport.counted(listOf(other, baby, child, adult)).map { it.id })
        assertEquals(listOf("chloe"), UsageReport.childrenOf(listOf(other, baby, child, adult), "alix").map { it.id })
        assertTrue(UsageReport.childrenOf(listOf(other, baby, child, adult), "bruno").isEmpty())
    }

    @Test
    fun theFamilyAndEachPersonOverSevenAndThirtyDays() {
        val days = listOf(
            day(adult, 0, 2, UsageScreen.Planning to 600, UsageScreen.Home to 60),
            day(adult, 10, 1, UsageScreen.Planning to 300),
            day(child, 3, 4, UsageScreen.Gifts to 800),
            day(child, 40, 1, UsageScreen.Gifts to 999),
        )
        val members = listOf(adult, other, child)
        val report = UsageReport.build(members, days, mapOf("bruno" to null), emptyList(), today, full = true)
        val family = report.family!!
        assertEquals(2, family.active7)
        assertEquals(2, family.active30)
        assertEquals(3, family.withApp)
        assertEquals(30, family.opensPerDay.size)
        assertEquals(today to 2, family.opensPerDay.last())
        assertEquals(listOf(UsageScreen.Planning, UsageScreen.Gifts, UsageScreen.Home), family.screens.map { it.screen })
        assertEquals(ScreenTime(UsageScreen.Planning, 600, 900), family.screens.first())

        val alix = report.people.first { it.member.id == "alix" }
        assertEquals(today, alix.lastDay)
        assertEquals(660, alix.seconds7)
        assertEquals(960, alix.seconds30)
        val bruno = report.people.first { it.member.id == "bruno" }
        assertNull(bruno.lastDay)
        assertEquals(0, bruno.seconds30)
    }

    @Test
    fun anOlderVisitIsShownWhenNothingIsRecent() {
        val report = UsageReport.build(listOf(other), emptyList(), mapOf("bruno" to today.minusDays(90)), emptyList(), today, full = true)
        assertEquals(today.minusDays(90), report.people.single().lastDay)
    }

    @Test
    fun aResponsibleAdultSeesTotalsOnly() {
        val report = UsageReport.build(listOf(child), listOf(day(child, 1, 3, UsageScreen.Gifts to 120)), emptyMap(), emptyList(), today, full = false)
        assertNull(report.family)
        val chloe = report.people.single()
        assertEquals(120, chloe.seconds7)
        assertTrue(chloe.screens.isEmpty())
    }

    @Test
    fun theHealthOfTheFamilyCountsGoodNewsAndReactionsPerWeek() {
        // 21/11/2026 is a Saturday: this week starts on Monday 16/11.
        val news = listOf(
            goodNews("n1", adult, daysAgo = 0).copy(reactions = mapOf("bruno" to Reaction.entries.first(), "chloe" to Reaction.entries.first())),
            goodNews("n2", other, daysAgo = 6),
            goodNews("n3", other, daysAgo = 30),
        )
        val weeks = UsageReport.health(news, today, ZoneOffset.UTC)
        assertEquals(4, weeks.size)
        assertEquals(WeekHealth(LocalDate.of(2026, 11, 16), 1, 2), weeks.last())
        assertEquals(WeekHealth(LocalDate.of(2026, 11, 9), 1, 0), weeks[2])
        assertEquals(0, weeks.first().posts)
    }

    @Test
    fun readsOverSevenDaysByScreenAndSource() {
        fun reads(member: Member, back: Long, screens: Map<String, Int>, sources: Map<String, Int>) =
            UsageDay(member.id, today.minusDays(back), DayUsage(0, emptyMap(), screens, sources))
        val days = listOf(
            reads(adult, 0, mapOf("HomeDestination" to 100, "PlanningDestination" to 10), mapOf("Events:1" to 110)),
            reads(child, 1, mapOf("HomeDestination" to 50), mapOf("Members:2" to 50)),
            // Older than 7 days: left out.
            reads(adult, 7, mapOf("TripsDestination" to 999), mapOf("Trips:3" to 999)),
        )
        val report = UsageReport.reads(days, today)
        assertEquals(160, report.total)
        assertEquals(7, report.perDay.size)
        assertEquals(today to 110, report.perDay.last())
        assertEquals(listOf("HomeDestination" to 150, "PlanningDestination" to 10), report.screens)
        assertEquals(listOf("Events:1" to 110, "Members:2" to 50), report.sources)
        assertEquals(0, UsageReport.reads(listOf(day(adult, 0, 2, UsageScreen.Home to 60)), today).total)
    }

    @Test
    fun everyFamilyIsAddedUpAndSomeoneInTwoFamiliesCountsOnce() {
        // Plusieurs familles (l'admin, 20/12): alix is in both families, with time spent in each.
        val first = FamilyRead(
            "Famille Un",
            listOf(adult, child),
            listOf(day(adult, 0, 2, UsageScreen.Planning to 600), day(child, 1, 1, UsageScreen.Gifts to 120)),
            emptyMap(),
            emptyList(),
        )
        val second = FamilyRead(
            "Famille Deux",
            listOf(adult, other),
            listOf(day(adult, 0, 1, UsageScreen.Home to 60), day(other, 2, 3, UsageScreen.Home to 300)),
            emptyMap(),
            emptyList(),
        )
        val report = UsageReport.buildAll(listOf(first, second), missing = emptyList(), today = today)
        val family = report.family!!
        assertEquals(listOf("alix", "bruno", "chloe"), report.people.map { it.member.id })
        assertEquals(3, family.withApp)
        assertEquals(3, family.active7)
        assertEquals(today to 3, family.opensPerDay.last())
        assertEquals(listOf("Famille Un", "Famille Deux"), report.familyNames)
        val alix = report.people.first { it.member.id == "alix" }
        assertEquals(660, alix.seconds7)
        assertEquals(listOf("Famille Un", "Famille Deux"), alix.families)
        assertEquals(listOf("Famille Deux"), report.people.first { it.member.id == "bruno" }.families)
    }

    @Test
    fun oneFamilyOnlyKeepsTheReportAsBefore() {
        val only = FamilyRead("", listOf(other, baby, adult), listOf(day(adult, 0, 1, UsageScreen.Home to 60)), mapOf("bruno" to null), emptyList())
        val report = UsageReport.buildAll(listOf(only), missing = emptyList(), today = today)
        assertTrue(report.familyNames.isEmpty())
        assertTrue(report.people.all { it.families.isEmpty() })
        assertEquals(listOf("alix", "bruno", "dany"), report.people.map { it.member.id })
    }

    @Test
    fun theLastVisitIsTheLatestOfAllFamiliesAndAMissingFamilyIsNamed() {
        val first = FamilyRead("Un", listOf(other), emptyList(), mapOf("bruno" to today.minusDays(90)), emptyList())
        val second = FamilyRead("Deux", listOf(other), emptyList(), mapOf("bruno" to today.minusDays(60)), emptyList())
        val report = UsageReport.buildAll(listOf(first, second), missing = listOf("Trois"), today = today)
        assertEquals(today.minusDays(60), report.people.single().lastDay)
        assertEquals(listOf("Trois"), report.missing)
    }
}
