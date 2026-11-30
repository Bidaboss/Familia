package fr.familia.app.core.model

import fr.familia.app.feature.events.TestFamily
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudienceTest {

    private val family = TestFamily.family
    private val me = TestFamily.adult // adult1, household h1, parent of kid1

    @Test
    fun `an event for the whole family concerns everyone`() {
        assertTrue(concerns(EventTarget.ForFamily, me, family))
        assertTrue(concerns(EventTarget.ForFamily, TestFamily.otherAdult, family))
    }

    @Test
    fun `my household, its members and its children are in my scope`() {
        assertTrue(concerns(EventTarget.ForSelf("adult1"), me, family))
        assertTrue(concerns(EventTarget.ForSelf("admin1"), me, family))
        assertTrue(concerns(EventTarget.ForHousehold("h1"), me, family))
        assertTrue(concerns(EventTarget.ForChild("kid1"), me, family))
    }

    @Test
    fun `another household is not`() {
        assertFalse(concerns(EventTarget.ForHousehold("h2"), me, family))
        assertFalse(concerns(EventTarget.ForSelf("adult2"), me, family))
        assertFalse(concerns(EventTarget.ForChild("kid2"), me, family))
    }

    @Test
    fun `a child I am responsible for counts, even in another household`() {
        val stepParent = TestFamily.otherAdult
        val withStepParent = family.copy(
            members = family.members.map { if (it.id == "kid1") it.copy(parentIds = listOf("adult1", "adult2")) else it },
        )
        assertTrue(concerns(EventTarget.ForChild("kid1"), stepParent, withStepParent))
        assertFalse(concerns(EventTarget.ForHousehold("h1"), stepParent, withStepParent))
    }

    @Test
    fun `a member who left the family is in nobody's scope but their own`() {
        assertFalse(concerns(EventTarget.ForSelf("ghost"), me, family))
    }

    @Test
    fun `an event for a few members concerns them and the parents of a child named, not their household`() {
        assertTrue(concerns(EventTarget.ForMembers(listOf("adult1", "adult2")), me, family))
        assertTrue(concerns(EventTarget.ForMembers(listOf("kid1")), me, family))
        // admin1 is in my household, but it is for them alone.
        assertFalse(concerns(EventTarget.ForMembers(listOf("admin1")), me, family))
        assertFalse(concerns(EventTarget.ForMembers(listOf("adult2")), me, family))
    }

    private fun event(target: EventTarget, author: String = "adult2") =
        Event("e", "Repas", java.time.LocalDate.of(2026, 12, 24), null, null, null, target, author, author)

    @Test
    fun `an event is seen only by those it concerns and its author, whatever the list (l'admin, 30-11)`() {
        val help = EventTarget.ForMembers(listOf("adult2"))
        assertFalse(canSee(event(help), me, family))
        // The admin principal too: only those concerned.
        assertFalse(canSee(event(help), TestFamily.admin, family))
        assertTrue(canSee(event(EventTarget.ForMembers(listOf("kid1"))), me, family))
        assertFalse(canSee(event(help), null, family))
        assertTrue(canSee(event(EventTarget.ForFamily), me, family))
        // The event of another household stays in that household...
        assertFalse(canSee(event(EventTarget.ForHousehold("h2")), me, family))
        assertTrue(canSee(event(EventTarget.ForHousehold("h1")), me, family))
        assertFalse(canSee(event(EventTarget.ForSelf("adult2")), me, family))
        // ...but its author still finds it, to change or delete it.
        assertTrue(canSee(event(EventTarget.ForHousehold("h2"), author = "adult1"), me, family))
    }

    @Test
    fun `an event for a child named also concerns the chef de famille of the child's household`() {
        // admin1 is chef of h1, where kid1 lives; the parent of kid1 is adult1.
        assertTrue(concerns(EventTarget.ForMembers(listOf("kid1")), TestFamily.admin, family))
        assertFalse(concerns(EventTarget.ForMembers(listOf("kid2")), TestFamily.admin, family))
    }
}
