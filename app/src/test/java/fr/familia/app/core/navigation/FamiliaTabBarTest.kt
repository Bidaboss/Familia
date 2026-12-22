package fr.familia.app.core.navigation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** DEV-1 (22/12): the pictos of the bar were cut at the top as soon as the names no longer fitted. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class FamiliaTabBarTest {

    @get:Rule
    val compose = createComposeRule()

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun showBar() = compose.setContent {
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
    fun `at 130 percent no picto is cut and TalkBack still says each name`() = assertPictosAlone()

    @Test
    @Config(fontScale = 2f)
    fun `at 200 percent no picto is cut and TalkBack still says each name`() = assertPictosAlone()

    private fun assertPictosAlone() {
        showBar()
        assertNoPictoCut()
        listOf("Accueil", "Cadeaux", "Voyages", "Famille").forEach { name ->
            compose.onNode(tab and (hasContentDescription(name) or hasText(name))).assertExists()
        }
    }
}
