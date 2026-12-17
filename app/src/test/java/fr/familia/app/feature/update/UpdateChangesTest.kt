package fr.familia.app.feature.update

import fr.familia.app.core.whatsnew.WhatsNewCard
import fr.familia.app.core.whatsnew.WhatsNewRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** « Voir ce qui change » in the pop-up (maquette mise-a-jour v2, A bis). */
class UpdateChangesTest {

    private fun release(code: Long, vararg cards: WhatsNewCard) = WhatsNewRelease("v$code", code, "1.0.$code", cards.toList())

    private val releases = listOf(
        release(10, WhatsNewCard("old", "Ancien", "Déjà installé.")),
        release(11, WhatsNewCard("gazette", "Gazette", "La gazette te prévient.", open = "home")),
        release(12, WhatsNewCard("coeur", "Cœur", "Un cœur.", childBody = "Un cœur pour toi."), WhatsNewCard("fix", "Corrigé", "• un bug", fixes = true)),
        release(13, WhatsNewCard("later", "Plus tard", "Pas encore publié.")),
        release(12, WhatsNewCard("adultes", "Adultes", "Pour les grands.", adultsOnly = true)),
    )

    @Test
    fun `only the versions after the installed one, up to the offered one, most recent first`() {
        val changes = updateChanges(releases, installedVersionCode = 10, latestVersionCode = 12, child = false)
        assertEquals(listOf("Un cœur.", "Pour les grands.", "La gazette te prévient."), changes.lines.map { it.text })
        assertFalse(changes.lines.any { it.text == "• un bug" })
        assertTrue(changes.fixes)
    }

    @Test
    fun `a child reads its sentence and never a card for adults`() {
        val changes = updateChanges(releases, installedVersionCode = 11, latestVersionCode = 12, child = true)
        assertEquals(listOf("Un cœur pour toi."), changes.lines.map { it.text })
    }

    @Test
    fun `the emoji comes from the screen of the card, ✨ otherwise`() {
        val changes = updateChanges(releases, installedVersionCode = 10, latestVersionCode = 11, child = false)
        assertEquals(1, changes.lines.size)
        assertFalse(changes.fixes)
        val none = updateChanges(releases, installedVersionCode = 11, latestVersionCode = 11, child = false)
        assertTrue(none.isEmpty)
        assertEquals("✨", updateChanges(releases, 11, 12, child = false).lines.first().emoji)
    }

    @Test
    fun `nothing without the offered version`() {
        assertTrue(updateChanges(releases, 10, null, child = false).isEmpty)
    }
}
