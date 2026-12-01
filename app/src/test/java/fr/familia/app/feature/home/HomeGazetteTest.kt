package fr.familia.app.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.FeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/**
 * Back from a wish list (a page drawing its own photo), the gazette is on the card that was touched
 * (retour du 01/12): the photo of the Accueil goes and comes back around such a page, and the gazette
 * must keep its place through it. Fictional first names only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class HomeGazetteTest {

    @get:Rule
    val compose = createComposeRule()

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(me))

    private class TestCard(n: Int) : FeedCard {
        private val label = "Carte $n"
        override val key = "test:$n"
        override val at: Instant = Instant.parse("2026-11-30T20:00:00Z").minusSeconds(n * 60L)
        override val authorId: String? = null

        @Composable
        override fun Content(context: FeedContext) {
            Text(label, Modifier.height(120.dp))
        }
    }

    @Test
    fun `the gazette keeps its card when the photo of the Accueil goes and comes back`() {
        val state = FeedState(
            cards = (1..30).map(::TestCard),
            context = FeedContext(me, family, LocalDate.of(2026, 12, 1), false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
        )
        var photo by mutableStateOf(true)
        val header: @Composable (summary: (@Composable () -> Unit)?) -> Unit = { summary ->
            Column {
                Text("Bonjour")
                summary?.invoke()
            }
        }
        compose.setContent {
            FamiliaTheme {
                HomeGazette(state, if (photo) header else null, { Text("Ma journée") }, onPublish = null, pinned = null)
            }
        }
        compose.onNode(hasScrollToKeyAction()).performScrollToKey("test:20")
        compose.waitForIdle()
        compose.onNodeWithText("Carte 20").assertExists()

        // A wish list opens: the Accueil loses its photo, then finds it again on the way back.
        photo = false
        compose.waitForIdle()
        compose.onNodeWithText("Carte 20").assertExists()
        compose.onNodeWithText("Ma journée").assertDoesNotExist()
        photo = true
        compose.waitForIdle()
        compose.onNodeWithText("Carte 20").assertExists()
        compose.onNodeWithText("Bonjour").assertDoesNotExist()
    }
}
