package fr.familia.app.core.navigation

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** DEV-1 (22/12): the pictos of the bar were cut at the top as soon as the names no longer fitted; and with a big text the names were gone (retour d'essai, 26/12). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class FamiliaTabBarTest {

    @get:Rule
    val compose = createComposeRule()

    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("c", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, listOf("a"), null)

    private fun showBar(me: Member = adult) = compose.setContent {
        FamiliaTheme(darkTheme = false) {
            FamiliaTabBar(TopLevelDestination.TABS, me, selected = { it == TopLevelDestination.Home }, onTab = {})
        }
    }

    /** Each picto of 32 dp is whole inside the bar, which clips what goes over its top. */
    private fun assertNoPictoCut() {
        val pictos = compose.onAllNodesWithTag(TAB_PICTO_TAG, useUnmergedTree = true)
        pictos.assertCountEquals(4)
        repeat(4) { i ->
            val top = pictos[i].getUnclippedBoundsInRoot().top
            assertTrue("picto $i starts at $top", top >= 0.dp)
        }
    }

    @Test
    fun `the names show at the normal size and no picto is cut`() {
        showBar()
        assertNoPictoCut()
        compose.onNodeWithText("Voyages").assertExists()
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `at 130 percent the names still show and no picto is cut`() = assertNamesShown()

    @Test
    @Config(fontScale = 2f)
    fun `at 200 percent the names still show and no picto is cut`() = assertNamesShown()

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi", fontScale = 1.3f)
    fun `on a Pixel 10 at 130 percent the names still show`() = assertNamesShown()

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi", fontScale = 2f)
    fun `on a Pixel 10 at 200 percent the names still show`() = assertNamesShown()

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi", fontScale = 2f)
    fun `on a Pixel 10 at 200 percent a child still reads Mes envies`() =
        assertNamesShown(child, listOf("Accueil", "Mes envies", "Voyages", "Famille"))

    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2f)
    fun `on a narrow phone at 200 percent the names still show`() = assertNamesShown()

    /** Each name is drawn whole, inside the bar, never smaller than at the normal text size (14 dp). */
    private fun assertNamesShown(me: Member = adult, names: List<String> = listOf("Accueil", "Cadeaux", "Voyages", "Famille")) {
        showBar(me)
        assertNoPictoCut()
        val bar = compose.onRoot().getUnclippedBoundsInRoot()
        val sizes = names.map { name ->
            val node = compose.onNodeWithText(name, useUnmergedTree = true).assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue("$name ends at ${bounds.bottom}, under the bar", bounds.bottom <= bar.bottom)
            val layouts = mutableListOf<TextLayoutResult>()
            node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            assertTrue("$name is cut", layout.size.width >= layout.multiParagraph.maxIntrinsicWidth)
            assertTrue("$name is wider than its tab", bounds.width <= bar.width / 5)
            with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toDp() }
        }
        assertEquals("the four names have one size", 1, sizes.distinct().size)
        assertTrue("the names are at ${sizes.first()}", sizes.first() >= 13.9.dp)
    }
}
