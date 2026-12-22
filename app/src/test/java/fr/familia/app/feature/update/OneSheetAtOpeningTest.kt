package fr.familia.app.feature.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import fr.familia.app.core.data.AppConfig
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.whatsnew.OpeningSheet
import fr.familia.app.core.whatsnew.OpeningSheetTurn
import fr.familia.app.core.whatsnew.TellShown
import fr.familia.app.core.whatsnew.WhatsNewCard
import fr.familia.app.core.whatsnew.WhatsNewHost
import fr.familia.app.core.whatsnew.WhatsNewRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** « Quoi de neuf » and the new version, both ready at the opening: one after the other (ACC-23). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class OneSheetAtOpeningTest {

    @get:Rule
    val compose = createComposeRule()

    private val turn = OpeningSheetTurn()
    private val changes = mutableListOf<Pair<OpeningSheet, Boolean>>()

    @Composable
    private fun Sheet(sheet: OpeningSheet) {
        if (turn.mustWait(sheet)) return
        TellShown { shown ->
            changes += sheet to shown
            turn.tell(sheet, shown)
        }
        Text(sheet.name)
    }

    private fun bothAtOnce(first: OpeningSheet, second: OpeningSheet) {
        compose.setContent {
            Sheet(first)
            Sheet(second)
        }
        // waitForIdle never returns if the two keep giving way to each other.
        compose.waitForIdle()
        compose.onNodeWithText(first.name).assertExists()
        compose.onNodeWithText(second.name).assertDoesNotExist()
        assertEquals(listOf(first to true, second to true, second to false), changes)
        compose.runOnIdle { turn.tell(first, false) }
        compose.onNodeWithText(second.name).assertExists()
    }

    @Test
    fun `both ready in the same frame, the news first`() = bothAtOnce(OpeningSheet.News, OpeningSheet.NewVersion)

    @Test
    fun `both ready in the same frame, the new version first`() = bothAtOnce(OpeningSheet.NewVersion, OpeningSheet.News)

    @Test
    fun `the real sheets, ready at the first composition, come one after the other`() {
        val me = Member("m1", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
        val config = AppConfig(
            latestVersionCode = 99_999_999L,
            latestVersionName = "9.9.9",
            whatsNew = listOf(WhatsNewRelease("r1", 1L, "1.0.1", listOf(WhatsNewCard("c1", "Une nouveauté", "Sa phrase")))),
        )
        compose.setContent {
            FamiliaTheme {
                Box(Modifier.fillMaxSize()) {
                    WhatsNewHost(
                        config, me, installedVersion = 1L, freshInstall = false, owner = false, onOpen = {},
                        waiting = turn.mustWait(OpeningSheet.News), onShown = { turn.tell(OpeningSheet.News, it) },
                    )
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val updater = remember { InAppUpdater(context, scope) }
                    UpdateOffers(
                        config, AppUpdate("9.9.9"), updater, silentNow = false, onTab = true, me = me, openedAt = 1_000L,
                        waiting = turn.mustWait(OpeningSheet.NewVersion), onShown = { turn.tell(OpeningSheet.NewVersion, it) },
                    )
                }
            }
        }
        compose.waitForIdle()
        assertTrue(shown("Une nouvelle version est prête") != shown("Une nouveauté"))
        val newsFirst = shown("Une nouveauté")
        compose.onNodeWithText("Plus tard").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(newsFirst, shown("Une nouvelle version est prête"))
        assertEquals(!newsFirst, shown("Une nouveauté"))
    }

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
}
