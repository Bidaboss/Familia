package fr.familia.app.core.family

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plusieurs familles (récit 145): a notification opens the family it comes from. */
class FamilySwitchNoticeTest {
    @Test
    fun `a member of one family never switches`() {
        assertFalse(mustSwitchFor(noticeFamilyId = null, openFamily = null))
    }

    @Test
    fun `a notice of another family opens it, one of today's family comes back to it`() {
        assertTrue(mustSwitchFor(noticeFamilyId = "f2", openFamily = null))
        assertTrue(mustSwitchFor(noticeFamilyId = null, openFamily = "f2"))
        assertTrue(mustSwitchFor(noticeFamilyId = "f3", openFamily = "f2"))
    }

    @Test
    fun `a notice of the open family stays`() {
        assertFalse(mustSwitchFor(noticeFamilyId = "f2", openFamily = "f2"))
        assertFalse(mustSwitchFor(noticeFamilyId = FamilyRoot.ROOT_FAMILY, openFamily = null))
    }
}
