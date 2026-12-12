package fr.familia.app.feature.trips.guest

import fr.familia.app.core.model.MemberProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuestPeopleTest {
    @Test
    fun `the participants of a shared trip come without address, a broken line is left out`() {
        val people = guestPeopleOf(
            listOf(
                mapOf("id" to "x1", "firstName" to "Ali", "nickname" to "Papi", "colorIndex" to 3L, "profile" to "adult", "householdId" to "h1"),
                mapOf("id" to "x2", "firstName" to "Lou", "profile" to "childWithApp"),
                mapOf("firstName" to "Sans id"),
            ),
        )
        assertEquals(listOf("Ali", "Lou"), people.map { it.firstName })
        assertEquals(3, people[0].colorIndex)
        assertEquals("Papi", people[0].nickname)
        assertNull(people[0].email)
        assertEquals(MemberProfile.ChildWithApp, people[1].profile)
    }
}
