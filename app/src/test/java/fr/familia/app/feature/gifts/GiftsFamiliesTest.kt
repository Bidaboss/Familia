package fr.familia.app.feature.gifts

import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.GiftList
import fr.familia.app.core.model.GiftListKind
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Plusieurs familles (récit 145): the Cadeaux tab of a member of several families. */
class GiftsFamiliesTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val one = FamilyTag("racine", "Famille 1", 0)
    private val two = FamilyTag("f2", "Famille 2", 5)

    private fun member(id: String, name: String, born: LocalDate? = null, household: String = "h1") =
        Member(id, name, null, born, household, MemberProfile.Adult, false, emptyList(), null)

    private fun wishes(beneficiary: String) =
        GiftList("wishes-$beneficiary", GiftListKind.Wishes, "Mes envies", null, null, beneficiary, emptyList(), beneficiary, "")

    private fun state(sections: List<GiftPersonSection>, birthdays: List<Birthday> = emptyList()) = GiftsUiState.Success(
        today = today,
        birthdays = birthdays,
        canPrepareSurprise = true,
        sections = sections,
        archived = emptyList(),
    )

    private val meHere = member("a", "Camille", LocalDate.of(1990, 12, 20))
    private val open = state(
        listOf(
            GiftPersonSection(meHere, isMe = true, keptByMe = true, wishes = wishes("a")),
            GiftPersonSection(member("b", "Inès"), isMe = false, keptByMe = false, wishes = wishes("b")),
        ),
        listOf(Birthday(meHere, LocalDate.of(2026, 12, 20), 36)),
    )
    private val meThere = member("x", "Camille", LocalDate.of(1990, 12, 20), "h9")
    private val cousin = member("y", "Léo", LocalDate.of(2000, 12, 10), "h9")
    private val other = state(
        listOf(
            GiftPersonSection(meThere, isMe = true, keptByMe = true, wishes = wishes("x")),
            GiftPersonSection(cousin, isMe = false, keptByMe = false, wishes = wishes("y"), ideas = wishes("y").copy(id = "ideas-y", kind = GiftListKind.Ideas)),
        ),
        listOf(Birthday(meThere, LocalDate.of(2026, 12, 20), 36), Birthday(cousin, LocalDate.of(2026, 12, 10), 26)),
    )

    @Test
    fun `a member of one family sees exactly what they saw`() {
        assertSame(open, withOtherFamilies(open, one, emptyList()))
        assertSame(open, withOtherFamilies(open, null, emptyList()))
        assertTrue(listsElsewhere(open, "racine").isEmpty())
    }

    @Test
    fun `the people of the other family come after, marked, never as me nor with their ideas`() {
        val merged = withOtherFamilies(open, one, listOf(two to other))
        assertEquals(listOf("a", "b", "x", "y"), merged.sections.map { it.member.id })
        assertEquals(listOf(one, one, two, two), merged.sections.map { it.family })
        // « Mes envies » stays the open family's: one « me » only.
        assertEquals(listOf("a"), merged.sections.filter { it.isMe }.map { it.member.id })
        assertNull(merged.sections.first { it.member.id == "y" }.ideas)
        assertFalse(merged.sections.first { it.member.id == "x" }.keptByMe)
    }

    @Test
    fun `a birthday shows once for a person in both families, in date order`() {
        val merged = withOtherFamilies(open, one, listOf(two to other))
        assertEquals(listOf("y", "a"), merged.birthdays.map { it.member.id })
    }

    @Test
    fun `a list of the other family opens that family`() {
        val merged = withOtherFamilies(open, one, listOf(two to other))
        assertEquals(mapOf("wishes-x" to "f2", "wishes-y" to "f2"), listsElsewhere(merged, "racine"))
    }
}
