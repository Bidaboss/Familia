package fr.familia.app.core.model

import fr.familia.app.core.data.isCustodyUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Récit 135: where the member of the calendar of custody is. Fictional names and places. */
class CustodyTest {

    private val config = CustodyConfig("Enfants Camille", "Port-Joie", "Bourg-Clair", "papa", "h1", "camille")
    private val wed = LocalDate.of(2026, 12, 2)
    private val thu = wed.plusDays(1)
    private val fri = wed.plusDays(2)
    private val sat = wed.plusDays(3)
    private val read = CustodyDays(setOf(wed, thu, fri), hasUrl = true, readAt = Instant.EPOCH, found = 3, error = null)

    @Test
    fun `a day of the calendar is at the place of custody, any other day at the other place`() {
        val custody = Custody(config, read)
        assertEquals(CustodyWhere(CustodyPlace.With, chosen = false), custody.placeOn(thu))
        assertEquals(CustodyWhere(CustodyPlace.Without, chosen = false), custody.placeOn(sat))
        assertEquals("Port-Joie", custody.nameOf(CustodyPlace.With))
    }

    @Test
    fun `nothing is told before the first reading, nor without a config`() {
        assertNull(Custody(config, read.copy(readAt = null)).placeOn(thu))
        assertNull(Custody(config, read.copy(hasUrl = false)).placeOn(thu))
        assertNull(Custody(config, null).placeOn(thu))
        assertNull(Custody(null, read).placeOn(thu))
    }

    @Test
    fun `the choice of the day wins for that day only`() {
        val custody = Custody(config, read, CustodyOverride(CustodyPlace.Without, thu))
        assertEquals(CustodyWhere(CustodyPlace.Without, chosen = true), custody.placeOn(thu))
        assertEquals(CustodyWhere(CustodyPlace.With, chosen = false), custody.placeOn(fri))
        // A choice still tells, even before the calendar is read.
        assertEquals(CustodyWhere(CustodyPlace.With, chosen = true), Custody(config, null, CustodyOverride(CustodyPlace.With, sat)).placeOn(sat))
    }

    @Test
    fun `the band covers the whole run, even past the week`() {
        val custody = Custody(config, read.copy(days = setOf(wed, thu, fri, sat, sat.plusDays(1), sat.plusDays(2))))
        val week = (0L until 7L).map { LocalDate.of(2026, 11, 30).plusDays(it) }
        assertEquals(listOf(wed..sat.plusDays(2)), custody.runsTouching(week))
        assertEquals(setOf(wed, thu, fri, sat, sat.plusDays(1)), custody.custodyDaysIn(week))
    }

    @Test
    fun `a choice cuts a run in two`() {
        val custody = Custody(config, read, CustodyOverride(CustodyPlace.Without, thu))
        val week = (0L until 7L).map { LocalDate.of(2026, 11, 30).plusDays(it) }
        assertEquals(listOf(wed..wed, fri..fri), custody.runsTouching(week))
    }

    @Test
    fun `the children are those of the household who list the member as a parent, the eldest first`() {
        fun child(id: String, name: String, born: Int, household: String = "h1", parents: List<String> = listOf("camille")) =
            Member(id, name, null, LocalDate.of(born, 1, 1), household, MemberProfile.ChildWithApp, false, parents, null)
        val family = Family(
            emptyList(),
            listOf(
                child("noe", "Noé", 2021),
                child("lou", "Lou", 2015),
                child("jules", "Jules", 2012, household = "h2"),
                child("ines", "Inès", 2018, parents = listOf("someone")),
                Member("camille", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null),
            ),
        )
        assertEquals(listOf("Lou", "Noé"), custodyChildren(config, family).map { it.firstName })
    }

    @Test
    fun `the short name drops the article and keeps the first word`() {
        assertEquals("Val", custodyShortName("Le Val-de-Brume"))
        assertEquals("Brume", custodyShortName("Brume"))
        assertEquals("Fontain", custodyShortName("La Fontaine"))
        assertEquals("Port", custodyShortName("Port-Joie"))
        assertEquals("Orme", custodyShortName("L'Orme-Haut"))
    }

    @Test
    fun `only the secret iCal address of a Google calendar is taken`() {
        assertTrue(isCustodyUrl(" https://calendar.google.com/calendar/ical/abc%40group.calendar.google.com/private-0123/basic.ics "))
        assertFalse(isCustodyUrl("http://calendar.google.com/calendar/ical/abc/basic.ics"))
        assertFalse(isCustodyUrl("https://example.com/calendar/ical/abc/basic.ics"))
        assertFalse(isCustodyUrl("https://calendar.google.com/calendar/embed?src=abc"))
    }
}
