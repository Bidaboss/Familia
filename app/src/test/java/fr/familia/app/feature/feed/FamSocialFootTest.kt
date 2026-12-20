package fr.familia.app.feature.feed

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.Picto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Le pied commun J'aime / Commenter (récit 157): the fixed words, « déjà fait » spoken, the closed
 * and read-only states really off, the summary that opens who reacted and the comments, the icons
 * alone for the whole phone. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class FamSocialFootTest {

    @get:Rule
    val compose = createComposeRule()

    private val base = FootState(null, false, listOf("❤️", "😮"), "Noé et 3 autres", 4, 2, FootComments.Open, readOnly = false)

    /** The state read by TalkBack, spaces of any kind taken as one (the French texts use non-breaking ones). */
    private fun stateIs(text: String) = SemanticsMatcher("state « $text »") { node ->
        val state = node.config.getOrElse(SemanticsProperties.StateDescription) { "" }
        state.replace(Regex("\\s|\u00A0|\u202F"), " ") == text
    }

    private fun foot(
        state: FootState,
        scale: Float = 1f,
        onReact: (String?) -> Unit = {},
        onComment: () -> Unit = {},
        onWho: () -> Unit = {},
        onComments: () -> Unit = {},
    ) {
        compose.setContent {
            FamiliaTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    FamSocialFoot(state, onReact, onComment, onWho, onComments)
                }
            }
        }
    }

    @Test
    fun `the words stay J aime and Commenter, whatever was done`() {
        foot(base.copy(mine = "😂", commented = true))
        compose.onNodeWithText("J’aime", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Commenter", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("Tu as réagi", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `my reaction and my comment are spoken as states`() {
        foot(base.copy(mine = "😂", commented = true))
        compose.onNodeWithContentDescription("J’aime").assert(stateIs("Ta réaction : Rire. Touche pour la retirer"))
        compose.onNodeWithContentDescription("Commenter").assert(stateIs("Déjà commenté"))
    }

    @Test
    fun `a touch gives a heart`() {
        val given = mutableListOf<String?>()
        foot(base, onReact = { given += it })
        compose.onNodeWithContentDescription("J’aime").performClick()
        assertEquals(listOf<String?>("❤️"), given)
    }

    @Test
    fun `a touch on my reaction takes it back`() {
        val given = mutableListOf<String?>()
        foot(base.copy(mine = "😂"), onReact = { given += it })
        compose.onNodeWithContentDescription("J’aime").performClick()
        assertEquals(listOf<String?>(null), given)
    }

    @Test
    fun `the summary opens who reacted and the comments already written`() {
        var who = 0
        var comments = 0
        var field = 0
        foot(base, onWho = { who++ }, onComments = { comments++ }, onComment = { field++ })
        compose.onNodeWithText("Noé et 3 autres", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Qui a réagi", substring = true).performClick()
        compose.onNodeWithContentDescription("Ouvrir les commentaires", substring = true).performClick()
        compose.onNodeWithContentDescription("Commenter").performClick()
        assertEquals(listOf(1, 1, 1), listOf(who, comments, field))
    }

    @Test
    fun `nothing reacted nor commented, no summary`() {
        foot(base.copy(reactions = emptyList(), reactors = "", reactionCount = 0, commentCount = 0))
        assertEquals(0, compose.onAllNodesWithContentDescription("Qui a réagi", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithContentDescription("Ouvrir les commentaires", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `closed comments, Commenter is really off and the summary says why`() {
        var field = 0
        foot(base.copy(comments = FootComments.Closed), onComment = { field++ })
        compose.onNodeWithContentDescription("Commenter").assertIsNotEnabled()
            .assert(stateIs("Désactivé, réponds d’abord"))
        compose.onNodeWithText("Réponds d’abord", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithContentDescription("Ouvrir les commentaires", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Commenter").performClick()
        assertEquals(0, field)
    }

    @Test
    fun `read only, both buttons are off`() {
        val given = mutableListOf<String?>()
        foot(base.copy(readOnly = true), onReact = { given += it })
        compose.onNodeWithContentDescription("J’aime").assertIsNotEnabled().performClick()
        compose.onNodeWithContentDescription("Commenter").assertIsNotEnabled()
        assertEquals(emptyList<String?>(), given)
    }

    @Test
    fun `a tile without comments keeps J aime alone`() {
        foot(base.copy(comments = FootComments.None, commentCount = 0))
        compose.onNodeWithContentDescription("J’aime").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithContentDescription("Commenter").fetchSemanticsNodes().size)
    }

    @Test
    fun `at 200 percent the words go, their names stay spoken, the count becomes the bubble`() {
        foot(base, scale = 2f)
        assertEquals(0, compose.onAllNodesWithText("Commenter", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Commenter").assertIsDisplayed()
        compose.onNodeWithContentDescription("J’aime").assertIsDisplayed()
        compose.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        // Audit design 20/12 (P1): the icons alone keep their 56 dp, the emoji whole.
        compose.onNodeWithContentDescription("Commenter").assertHeightIsAtLeast(56.dp)
        compose.onNodeWithContentDescription("J’aime").assertHeightIsAtLeast(56.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp-xxhdpi")
    fun `on 320 dp the words stay while they fit, at 130 percent the icons stay alone`() {
        foot(base, scale = 1.3f)
        assertEquals(0, compose.onAllNodesWithText("J’aime", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("J’aime").assertIsDisplayed()
    }

    @Test
    fun `every reaction, the bubble and the lock are drawn by the app`() {
        (GazetteReactions + listOf("💬", "🔒")).forEach { assertNotNull(it, Picto.of(it)) }
    }
}
