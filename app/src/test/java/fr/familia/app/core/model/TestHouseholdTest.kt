package fr.familia.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The foyer de test (households/{id}.isTest, AUDIT-2 of 22/12) stays out of the family. Fictional members only. */
class TestHouseholdTest {

    private fun m(id: String, household: String, email: String? = "$id@example.com") =
        Member(id, id, email, null, household, MemberProfile.Adult, false, emptyList(), null)

    private val home = Household("h1", "Martin")
    private val test = Household("ht", "Foyer de test", isTest = true)
    private val camille = m("camille", "h1")
    private val alone = m("alone", "")
    private val controle = m("controle", "ht")

    private fun seenBy(email: String?) = familySeenBy(email, listOf(home, test), listOf(camille, alone, controle), "camille")

    @Test
    fun `the family never sees the foyer de test nor its members`() {
        val family = seenBy("camille@example.com")
        assertEquals(listOf(home), family.households)
        assertEquals(listOf(camille, alone), family.members)
        assertEquals("camille", family.ownerId)
        assertFalse(householdGroups(family).toString().contains("controle"))
    }

    @Test
    fun `what is hidden is kept apart, for Administration`() {
        val family = seenBy("camille@example.com")
        assertEquals(listOf(test), family.testHouseholds)
        assertEquals(listOf(controle), family.testMembers)
    }

    @Test
    fun `a trip edited by the family keeps its follower of the foyer de test`() {
        assertEquals(listOf("controle"), seenBy("camille@example.com").testMembersAmong(listOf("camille", "controle", "gone")))
        assertEquals(emptyList<String>(), seenBy("camille@example.com").testMembersAmong(listOf("camille")))
    }

    @Test
    fun `it stays hidden while the account is not known`() {
        assertEquals(listOf(camille, alone), seenBy(null).members)
    }

    @Test
    fun `a member without an address never opens the foyer de test`() {
        val family = familySeenBy(null, listOf(home, test), listOf(camille, m("controle", "ht", email = null)), "camille")
        assertEquals(listOf(camille), family.members)
    }

    @Test
    fun `its own member finds themselves in the family, whatever the case of the address`() {
        val family = seenBy("Controle@Example.com")
        assertTrue(family.members.contains(controle))
        assertTrue(family.households.contains(test))
        assertTrue(family.testHouseholds.isEmpty())
    }

    @Test
    fun `without a foyer de test nothing changes`() {
        assertEquals(Family(listOf(home), listOf(camille), "camille"), familySeenBy("camille@example.com", listOf(home), listOf(camille), "camille"))
    }
}
