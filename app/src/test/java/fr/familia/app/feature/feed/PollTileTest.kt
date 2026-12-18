package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Poll
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.polls.FakePolls
import fr.familia.app.feature.polls.poll
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * La tuile sondage de la gazette (maquette tuile-sondage-v1, DESIGN-1 du 17/12): one touch answers,
 * the dates leave once each has its answer, « ⋯ » only for its author. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class PollTileTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 20)
    private val choice = poll("c1", kind = Poll.Kind.Choice).copy(question = "Pour le réveillon, punch ou kir ?", options = listOf("Punch", "Kir"))
    private val dates = poll("d1", kind = Poll.Kind.Date).copy(question = "Quand fait-on la galette ?")

    private fun show(polls: FakePolls, vararg tiles: Poll, me: Member = TestFamily.otherAdult) {
        compose.setContent {
            FamiliaTheme {
                Column(Modifier.padding(14.dp)) {
                    tiles.forEach { PollFeedCard(it, polls).Content(FeedContext(me, TestFamily.family, today, readOnly = false)) }
                }
            }
        }
    }

    @Test
    fun `one touch on a free answer sends it`() {
        val polls = FakePolls(listOf(choice))
        show(polls, choice)
        compose.onNodeWithText("Kir").performClick()
        compose.waitForIdle()
        assertEquals(listOf(1), polls.votes.value["c1"]?.single()?.choices)
        compose.onNodeWithText("✓ Réponse envoyée · touche une autre réponse pour changer").assertIsDisplayed()
    }

    @Test
    fun `a date poll leaves once each date has its answer`() {
        val polls = FakePolls(listOf(dates))
        show(polls, dates)
        compose.onAllNodesWithContentDescription("Oui")[0].performClick()
        compose.waitForIdle()
        assertEquals(null, polls.votes.value["d1"])
        compose.onAllNodesWithContentDescription("Peut-être")[1].performClick()
        compose.waitForIdle()
        assertEquals(listOf(DateAnswer.Yes, DateAnswer.Maybe), polls.votes.value["d1"]?.single()?.answers)
    }

    @Test
    fun `a child with the app is « pas concerné » in one touch, then changes it`() {
        val polls = FakePolls(listOf(dates))
        show(polls, dates, me = TestFamily.kid)
        compose.onNodeWithText("Pas concerné", substring = true).performClick()
        compose.waitForIdle()
        val vote = polls.votes.value["d1"]?.single()
        assertEquals(true, vote?.out)
        assertEquals("kid1", vote?.memberId)
        compose.onNodeWithText("🙅 Tu n’es pas concerné").assertIsDisplayed()
        compose.onNodeWithText("0\u00A0sur 4\u00A0ont répondu · 1\u00A0pas concerné").assertIsDisplayed()
        compose.onNodeWithText("Changer").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Oui")[0].assertIsDisplayed()
    }

    @Test
    fun `an adult has no « pas concerné »`() {
        show(FakePolls(listOf(dates)), dates)
        compose.onNodeWithText("Pas concerné", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the three dots are not for those who only answer`() {
        show(FakePolls(listOf(choice)), choice, me = TestFamily.otherAdult)
        assertEquals(0, compose.onAllNodesWithContentDescription("Options de la publication").fetchSemanticsNodes().size)
    }

    @Test
    fun `its author has the three dots, to modify, end or delete`() {
        show(FakePolls(listOf(choice)), choice, me = TestFamily.adult)
        compose.onNodeWithContentDescription("Options de la publication").performClick()
        compose.onNodeWithText("Modifier le sondage", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Supprimer le sondage", substring = true).assertIsDisplayed()
    }
}
