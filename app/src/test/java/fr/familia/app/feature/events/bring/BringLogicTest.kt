package fr.familia.app.feature.events.bring

import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.feature.events.TestFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** « À apporter » (récit 155): what the card of the gazette and the event share. Fictional data. */
class BringLogicTest {

    private val free = BringItem("b1", "Le pain", "admin1", null, null)
    private val mine = BringItem("b2", "Le dessert", "admin1", "adult1", "Adult1")
    private val many = BringItem("b3", "Les boissons", "admin1", null, null, many = true, takerIds = listOf("adult2"))
    private val manyFree = BringItem("b4", "Les chips", "admin1", null, null, many = true)

    @Test
    fun `the free lines come first, then the taken ones, each in the order added`() {
        val rows = bringOrder(bringRows(listOf(mine, free, many, manyFree), "adult1", canManage = false))
        assertEquals(listOf("b1", "b4", "b2", "b3"), rows.map { it.item.id })
    }

    @Test
    fun `a line « plusieurs possibles » counts as taken from its first taker`() {
        assertEquals(2, bringTaken(listOf(free, mine, many, manyFree)))
        assertTrue(many.isTaken)
        assertFalse(manyFree.isTaken)
    }

    @Test
    fun `I answer first, « Non » and « Voir comme » only read, the organizer always takes`() {
        assertEquals(BringAccess.AnswerFirst, bringAccess(null, isOrganizer = false, readOnly = false))
        assertEquals(BringAccess.Open, bringAccess(RsvpStatus.Yes, isOrganizer = false, readOnly = false))
        assertEquals(BringAccess.Open, bringAccess(RsvpStatus.Maybe, isOrganizer = false, readOnly = false))
        assertEquals(BringAccess.ReadOnly, bringAccess(RsvpStatus.No, isOrganizer = false, readOnly = false))
        assertEquals(BringAccess.Open, bringAccess(null, isOrganizer = true, readOnly = false))
        assertEquals(BringAccess.ReadOnly, bringAccess(RsvpStatus.Yes, isOrganizer = true, readOnly = true))
    }

    @Test
    fun `each line shows its one button`() {
        val rows = bringRows(listOf(free, mine, many, manyFree), "adult1", canManage = false).associateBy { it.item.id }
        assertEquals(BringLineAction.Take, bringLineAction(rows.getValue("b1"), emptySet(), open = true))
        assertEquals(BringLineAction.LetGo, bringLineAction(rows.getValue("b2"), emptySet(), open = true))
        assertEquals(BringLineAction.Join, bringLineAction(rows.getValue("b3"), emptySet(), open = true))
        assertNull(bringLineAction(rows.getValue("b1"), emptySet(), open = false))
        val joined = bringRows(listOf(many.copy(takerIds = listOf("adult2", "adult1"))), "adult1", canManage = false).single()
        assertEquals(BringLineAction.Leave, bringLineAction(joined, emptySet(), open = true))
        val others = bringRows(listOf(mine), "adult2", canManage = false).single()
        assertNull(bringLineAction(others, emptySet(), open = true))
    }

    @Test
    fun `« Pour qui ? » offers my children without the app who come`() {
        val rsvps = listOf(Rsvp("kid2", RsvpStatus.Yes, "adult2"), Rsvp("kid1", RsvpStatus.Yes, "adult1"))
        assertEquals(listOf("kid2"), bringCareChildren(TestFamily.otherAdult, TestFamily.family, rsvps).map { it.id })
        assertTrue(bringCareChildren(TestFamily.otherAdult, TestFamily.family, listOf(Rsvp("kid2", RsvpStatus.No, "adult2"))).isEmpty())
        assertTrue(bringCareChildren(TestFamily.adult, TestFamily.family, rsvps).isEmpty())
    }

    @Test
    fun `the names of those who bring a line`() {
        val names = mapOf("adult2" to "Lou", "kid1" to "Jules")
        assertEquals("Lou, Jules", bringTakerNames(many.copy(takerIds = listOf("adult2", "kid1")), names))
        assertEquals("Adult1", bringTakerNames(mine, names))
        assertEquals("", bringTakerNames(free, names))
    }
}
