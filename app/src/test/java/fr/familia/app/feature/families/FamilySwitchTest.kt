package fr.familia.app.feature.families

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.core.family.FamilyCard
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.home.PhotoHomeHeader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Changing family from the tree or the menu (AUDIT-39, FAM-28). Fictional families. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class FamilySwitchTest {

    @get:Rule
    val compose = createComposeRule()

    private val martin = FamilyCard("racine", "Famille Martin", 3)
    private val bernard = FamilyCard("f2", "Famille Bernard", 9)
    private val petit = FamilyCard("f3", "Famille Petit", 6)

    @Test
    fun `the tree goes through the families in their order, then back to the first`() {
        val all = listOf(martin, bernard, petit)
        assertEquals(bernard, FamilySwitch(martin, all) {}.next)
        assertEquals(petit, FamilySwitch(bernard, all) {}.next)
        assertEquals(martin, FamilySwitch(petit, all) {}.next)
    }

    @Test
    fun `« Revenir » is offered only for a family left, still mine and not open`() {
        val switch = FamilySwitch(bernard, listOf(martin, bernard)) {}
        assertEquals(martin, leftFamily(switch, "racine"))
        assertNull(leftFamily(switch, null))
        assertNull(leftFamily(switch, "f2"))
        assertNull(leftFamily(switch, "gone"))
    }

    @Test
    fun `the family left is told once, the bubble shows once per member`() {
        val memory = FamilySwitchMemory(ApplicationProvider.getApplicationContext())
        memory.leave("racine")
        assertEquals("racine", memory.takeLeft())
        assertNull(memory.takeLeft())
        assertTrue(memory.isFirstTime("uid1"))
        assertFalse(memory.isFirstTime("uid1"))
        assertTrue(memory.isFirstTime("uid2"))
    }

    private fun header(switch: FamilySwitch?) = compose.setContent {
        FamiliaTheme {
            Column(Modifier.fillMaxSize()) { PhotoHomeHeader("Camille", LocalDate.of(2026, 12, 4), avatar = {}, summary = {}, familySwitch = switch) }
        }
    }

    @Test
    fun `the tree opens the next family, and the bubble leaves with « J’ai compris »`() {
        val opened = mutableListOf<String>()
        header(FamilySwitch(martin, listOf(martin, bernard), firstTime = true) { opened += it })
        compose.onNodeWithText("Tu as deux familles").assertIsDisplayed()
        compose.onNodeWithText("J’ai compris").performClick()
        compose.onNodeWithText("Tu as deux familles").assertDoesNotExist()
        compose.onNodeWithContentDescription("Ouvrir la gazette de Famille Bernard").performClick()
        assertEquals(listOf("f2"), opened)
    }

    @Test
    fun `« Revenir » opens the family before, not the next one, and the message leaves by itself`() {
        val opened = mutableListOf<String>()
        compose.mainClock.autoAdvance = false
        compose.setContent { FamiliaTheme { FamilyOpenedMessage(FamilySwitch(bernard, listOf(martin, bernard, petit), left = martin) { opened += it }) } }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Famille Bernard est ouverte").assertIsDisplayed()
        compose.onNodeWithText("Revenir").performClick()
        assertEquals(listOf("racine"), opened)
    }

    /** The message is told at the first Accueil after the change, never again at a return on it. */
    private fun returnsHome(stay: Long) {
        val onHome = mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent { FamiliaTheme { FamilyOpenedMessage(FamilySwitch(bernard, listOf(martin, bernard), left = martin) {}, onHome = onHome.value) } }
        fun go(home: Boolean, millis: Long) {
            compose.runOnUiThread {
                onHome.value = home
                Snapshot.sendApplyNotifications()
            }
            compose.mainClock.advanceTimeBy(millis)
        }
        compose.onNodeWithText("Famille Bernard est ouverte").assertDoesNotExist()
        go(home = true, stay)
        if (stay < 3_000) compose.onNodeWithText("Famille Bernard est ouverte").assertIsDisplayed()
        repeat(2) {
            go(home = false, 500)
            compose.onNodeWithText("Famille Bernard est ouverte").assertDoesNotExist()
            go(home = true, 500)
            compose.onNodeWithText("Famille Bernard est ouverte").assertDoesNotExist()
        }
    }

    @Test
    fun `the message does not come back at a return on the Accueil`() = returnsHome(stay = 4_000)

    @Test
    fun `the message does not come back when the Accueil was left before its end`() = returnsHome(stay = 1_000)

    @Test
    fun `the message leaves after 3 seconds`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { FamiliaTheme { FamilyOpenedMessage(FamilySwitch(bernard, listOf(martin, bernard), left = martin) {}) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Famille Bernard est ouverte").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(2_500)
        compose.onNodeWithText("Famille Bernard est ouverte").assertDoesNotExist()
    }
}
