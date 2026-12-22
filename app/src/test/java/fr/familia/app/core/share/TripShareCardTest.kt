package fr.familia.app.core.share

import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Partage d'un voyage v1 (03/12): the dates of the card and the photo of the trip (carte EXPERT-2). */
class TripShareCardTest {

    @Test
    fun `the dates hold on one line, the year once when both days share it`() {
        assertEquals("30\u00A0août → 12\u00A0septembre 2027", tripCardDates(LocalDate.of(2027, 8, 30), LocalDate.of(2027, 9, 12)))
        assertEquals("30\u00A0décembre 2026 → 3\u00A0janvier 2027", tripCardDates(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 3)))
        assertEquals("14\u00A0juillet 2027", tripCardDates(LocalDate.of(2027, 7, 14), LocalDate.of(2027, 7, 14)))
        assertEquals("1er\u00A0mai → 10\u00A0mai 2027", tripCardDates(LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 10)))
        assertEquals("20\u00A0avril → 1er\u00A0mai 2027", tripCardDates(LocalDate.of(2027, 4, 20), LocalDate.of(2027, 5, 1)))
        assertEquals("11\u00A0mai → 15\u00A0mai 2027", tripCardDates(LocalDate.of(2027, 5, 11), LocalDate.of(2027, 5, 15)))
    }

    @Test
    fun `the globe shrinks so that its bottom stays above a long title, VOB-12`() {
        assertEquals(0.88f, globeScale(260f), 0.001f)
        val scale = globeScale(170f)
        assertTrue(scale < 0.88f)
        assertTrue(38f + (203.5f - 38f) * scale <= 160.01f)
        assertEquals(0.6f, globeScale(60f), 0.001f)
    }

    private fun member(id: String, profile: MemberProfile, parents: List<String> = emptyList()) =
        Member(id, id, null, null, "h1", profile, false, parents, null)

    private val members = listOf(
        member("adulte", MemberProfile.Adult),
        member("parent", MemberProfile.Adult),
        member("enfant", MemberProfile.ChildWithApp, listOf("parent")),
    )

    @Test
    fun `the photo of the trip goes out by who sent it, and stays when in doubt`() {
        assertTrue(tripCoverAllowed("parent", "adulte", members))
        assertTrue(tripCoverAllowed("parent", "enfant", members))
        assertFalse(tripCoverAllowed("adulte", "enfant", members))
        assertFalse(tripCoverAllowed("adulte", null, members))
        assertFalse(tripCoverAllowed("adulte", "parti", members))
    }
}
