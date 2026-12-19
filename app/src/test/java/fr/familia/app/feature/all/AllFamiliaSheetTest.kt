package fr.familia.app.feature.all

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The sheet « Tout Familia » (feuille v2, 19/12): open a module, search, what TalkBack reads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AllFamiliaSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun modules() = ModuleSpec.entries.map { spec ->
        AllModule(spec, badge = if (spec == ModuleSpec.Polls) 2 else 0) { events += "open ${spec.key}" }
    }

    private fun show(startSearch: String? = null) {
        compose.setContent {
            var open by remember { mutableStateOf(true) }
            FamiliaTheme {
                AllFamiliaSheet(
                    open = open,
                    modules = modules(),
                    onClose = {
                        events += "close"
                        open = false
                    },
                    barSpace = 72.dp,
                    startSearch = startSearch,
                )
            }
        }
    }

    @Test
    fun `debug bounds`() {
        show()
        val root = compose.onRoot().fetchSemanticsNode()
        println("DEBUG root=${root.boundsInRoot} size=${root.size}")
        listOf("Voyages", "Tout Familia", "Planning").forEach { text ->
            println("DEBUG $text=${compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot}")
        }
        println("DEBUG loupe=${compose.onNodeWithContentDescription("Chercher un module").fetchSemanticsNode().boundsInRoot}")
        println("DEBUG tree=" + compose.onRoot(useUnmergedTree = true).printToString(maxDepth = 6))
        compose.onNodeWithText("Voyages").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        println("DEBUG events after action=$events")
    }

    @Test
    fun `a module closes the sheet, then opens`() {
        show()
        compose.onNodeWithText("Voyages").performClick()
        compose.waitForIdle()
        assertEquals(listOf("close", "open trips"), events)
        compose.onNodeWithText("Voyages").assertDoesNotExist()
    }

    @Test
    fun `the magnifier opens the search, groups without a result go away`() {
        show()
        compose.onNodeWithContentDescription("Chercher un module").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("ca")
        compose.onNodeWithText("Cadeaux").assertExists()
        compose.onNodeWithText("Capsule").assertExists()
        compose.onNodeWithText("Voyages").assertDoesNotExist()
        compose.onNodeWithText("S’organiser").assertDoesNotExist()
        compose.onNodeWithText("Se faire plaisir").assertExists()
    }

    @Test
    fun `nothing found says so, and the cross empties and closes the search`() {
        show(startSearch = "zzz")
        compose.onNodeWithText("Aucun module ne porte ce nom.").assertExists()
        compose.onNodeWithContentDescription("Fermer la recherche").performClick()
        compose.onNodeWithText("Tout Familia").assertExists()
        compose.onNodeWithText("Voyages").assertExists()
    }

    @Test
    fun `TalkBack reads the news of a module`() {
        show()
        compose.onNodeWithText("Sondages").assert(
            SemanticsMatcher("« 2 nouveautés »") { node ->
                node.config.getOrElseNullable(SemanticsProperties.StateDescription) { null }?.contains("nouveautés") == true
            },
        )
    }

    @Test
    fun `« Qui est-ce ? » never breaks inside « est-ce »`() {
        show()
        compose.onNodeWithText("Qui est\u2011ce\u202F?").assertExists()
    }
}
