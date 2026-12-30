package fr.familia.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The faces of « Qui est-ce ? » (30/12), with fictional people. */
class WhoIsItFacesTest {

    private fun member(id: String, name: String, home: String, profile: MemberProfile = MemberProfile.Adult) =
        Member(id, name, null, null, home, profile, isAdmin = false, parentIds = emptyList(), uid = null)

    private val family = Family(
        listOf(Household("h2", "Les Martin"), Household("h1", "Les Bernard")),
        listOf(member("a", "Camille", "h2"), member("c", "Nina", "h2", MemberProfile.ChildWithApp), member("b", "Louis", "h1")),
    )
    private val kin = listOf(
        Kin("k2", "Rose", living = false, householdId = "h1"),
        Kin("k1", "Louis", lastName = "Petit", living = false, householdId = "h2"),
    )

    @Test
    fun `names are offered by household, mine first, then the relatives of the tree`() {
        val groups = whoIsItPeople(family, kin, firstHouseholdId = "h2", treeName = "Dans l’arbre")
        assertEquals(listOf("Les Martin", "Les Bernard", "Dans l’arbre"), groups.map { it.name })
        assertEquals(listOf("Camille", "Nina"), groups[0].people.map { it.name })
        // Two people of one first name: the last name tells the relative apart.
        assertEquals(listOf(WhoIsItName("Louis Petit", "k1"), WhoIsItName("Rose", "k2")), groups[2].people)
    }

    @Test
    fun `without a relative there is no group of the tree`() {
        assertEquals(2, whoIsItPeople(family, emptyList(), null, "Dans l’arbre").size)
    }

    @Test
    fun `a name typed as it is in the list points to that person, only when there is one`() {
        val groups = whoIsItPeople(family, kin, null, "Dans l’arbre")
        assertEquals(WhoIsItName("Rose", "k2"), whoIsItTyped("  rose ", groups))
        assertEquals(WhoIsItName("Le voisin"), whoIsItTyped("Le voisin\n", groups))
        val twins = listOf(WhoIsItPeople("", listOf(WhoIsItName("Louis", "x"), WhoIsItName("Louis", "y"))))
        assertEquals(WhoIsItName("Louis"), whoIsItTyped("Louis", twins))
        assertNull(whoIsItTyped("   ", groups))
    }

    @Test
    fun `a typed name keeps 80 characters`() {
        assertEquals(80, whoIsItTyped("x".repeat(100), emptyList())!!.name.length)
    }

    @Test
    fun `older apps read the names in one line of 80 characters at most`() {
        assertEquals("Mamie Jeanne, Papi Louis", whoIsItSummary(listOf(WhoIsItName("Mamie Jeanne", "k1"), WhoIsItName(""), WhoIsItName("Papi Louis"))))
        assertEquals("", whoIsItSummary(listOf(WhoIsItName(""), WhoIsItName(""))))
        val long = whoIsItSummary(List(20) { WhoIsItName("Prénom numéro $it") })
        assertEquals(80, long.length)
        assertTrue(long.endsWith("…"))
    }
}
