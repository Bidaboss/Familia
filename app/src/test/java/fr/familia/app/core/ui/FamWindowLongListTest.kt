package fr.familia.app.core.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.families.AddExistingMemberDialog
import fr.familia.app.feature.families.ExistingCandidate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A window longer than the screen: its last choice is whole, seen after a scroll, and can be
 * touched, in normal and in very large text (a height limit of the content gave it 0 dp).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h800dp-xhdpi")
class FamWindowLongListTest {

    @get:Rule
    val rule = createComposeRule()

    private var chosen: String? = null

    private fun show(window: @Composable () -> Unit) = rule.setContent { FamiliaTheme { window() } }

    private fun assertWholeAfterScroll(text: String) {
        rule.onNodeWithText(text).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(56.dp)
    }

    private fun longChoice() {
        show { FamChoiceDialog("Voir comme", {}) { (1..20).forEach { n -> FamChoiceRow("Membre $n.", { chosen = "Membre $n." }) } } }
        (1..20).forEach { assertWholeAfterScroll("Membre $it.") }
        rule.onNodeWithText("Membre 20.").performClick()
        assertEquals("Membre 20.", chosen)
        rule.onNodeWithText("Annuler").assertIsDisplayed()
    }

    @Test
    fun `the last of 20 choices is seen and touched`() = longChoice()

    @Test
    @Config(fontScale = 2f)
    fun `the last of 20 choices is seen and touched at 200 percent`() = longChoice()

    private fun existingMembers() {
        fun member(n: Int) = Member("m$n", "Membre $n.", null, null, "h0", MemberProfile.Adult, false, emptyList(), null)
        val households = listOf(Household("h1", "Foyer Un"), Household("h2", "Foyer Deux"))
        show {
            AddExistingMemberDialog("Famille B", (1..12).map { ExistingCandidate("a", "Famille A", member(it)) }, households, emptyList(), { c, h, _ -> chosen = "${c.member.id} $h" }, {})
        }
        assertWholeAfterScroll("Membre 12.")
        rule.onNodeWithText("Membre 12.").performClick()
        assertWholeAfterScroll("Foyer Un")
        assertWholeAfterScroll("Foyer Deux")
        rule.onNodeWithText("Foyer Deux").performClick()
        rule.onNodeWithText("Ajouter").assertIsDisplayed().performClick()
        assertEquals("m12 h2", chosen)
    }

    @Test
    fun `an existing member and the household under a long list can be chosen`() = existingMembers()

    @Test
    @Config(fontScale = 2f)
    fun `an existing member and the household under a long list can be chosen at 200 percent`() = existingMembers()

    /** A lazy list with a height of its own, as in the recipe picker (whose text field never lets this test rest). */
    private fun lazyList() {
        show {
            FamChoiceDialog("Choisir une recette", {}) {
                LazyColumn(Modifier.heightIn(max = 360.dp)) { items(30) { n -> FamChoiceRow("Recette ${n + 1}.", { chosen = "Recette ${n + 1}." }) } }
            }
        }
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Recette 30."))
        assertWholeAfterScroll("Recette 30.")
        rule.onNodeWithText("Recette 30.").performClick()
        assertEquals("Recette 30.", chosen)
    }

    @Test
    fun `the last line of a lazy list is seen and touched`() = lazyList()

    @Test
    @Config(fontScale = 2f)
    fun `the last line of a lazy list is seen and touched at 200 percent`() = lazyList()
}
