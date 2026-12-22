package fr.familia.app.feature.tales

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleBallotEnd
import fr.familia.app.core.model.TaleLine
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.taleBallot
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.core.ui.checkAccessibility
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.TaleOpenFeedCard
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * « L'histoire sans fin » at 200 % and with TalkBack (audit design du 21/12, TRA-110): the menu, the
 * tiles of the gazette, the volet and the concours de fins, with the common check of
 * [checkAccessibility]. Fictional names and sentences.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h3000dp-xxhdpi", fontScale = 2f)
class TalesAccessibilityTest {

    @get:Rule
    val compose = createComposeRule()

    private val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val ines = Member("d", "Inès", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val jules = Member("c", "Jules", null, LocalDate.of(2019, 6, 1), "h2", MemberProfile.ChildWithoutApp, false, listOf("d"), null)
    private val family = Family(listOf(Household("h1", "Foyer Un"), Household("h2", "Foyer Deux")), listOf(camille, ines, jules))
    private val today = LocalDate.of(2026, 12, 27)
    private val started = Instant.parse("2026-12-20T09:00:00Z")
    private val tomorrow = Instant.parse("2026-12-28T08:00:00Z")
    private val last = "Alors Mamie a ouvert la fenêtre et lui a tendu le grand bol rouge des dimanches."

    private val ends = listOf(
        TaleBallotEnd("k1", "Le renne a tout bu, a remercié Mamie, puis s'est envolé."),
        TaleBallotEnd("k2", "Depuis, chaque 24 décembre, le bol rouge disparaît du placard."),
        TaleBallotEnd("k3", "Mamie a maintenant un renne comme voisin."),
    )

    private fun story(count: Int, status: TaleStatus = TaleStatus.Open) = Tale(
        "t1", false, count, last, started, revealAt = tomorrow,
        recent = listOf("Le renne refusait de redescendre.", last), status = status, endingAt = started, votingAt = tomorrow,
        ends = if (status == TaleStatus.Voting) ends else emptyList(),
    )

    private val revealed = Tale(
        "t0", true, 3, "", started, revealAt = tomorrow, revealedAt = tomorrow, starterId = "a", starterName = "Camille", authorCount = 3,
        status = TaleStatus.Revealed,
        lines = listOf(
            TaleLine("Un soir, un renne a atterri dans le jardin.", "a", "Camille"),
            TaleLine("Il portait une petite clochette.", "d", "Inès"),
            TaleLine("Le chat s'est caché sous le buffet.", "c", "Jules", byId = "d", byName = "Inès"),
        ),
        end = TaleLine(ends[1].text, "d", "Inès"),
        otherEnds = listOf(TaleLine(ends[0].text, "a", "Camille"), TaleLine(ends[2].text, "c", "Jules", byId = "d", byName = "Inès")),
    )

    private fun check(content: @Composable () -> Unit) = compose.checkAccessibility(content)

    private fun menu(state: TalesMenuState) = check { TalesMenuScreen(state, camille, family, today, false, null, {}, {}, {}) }

    @Test
    fun `the menu with a story being written`() = menu(TalesMenuState(story(4), TaleMine(lastAt = 2), listOf(revealed)))

    @Test
    fun `the menu with nothing being written`() = menu(TalesMenuState(null, null, listOf(revealed)))

    @Test
    fun `the menu the very first time`() = menu(TalesMenuState(null, null, emptyList()))

    private fun tile(tale: Tale, mine: TaleMine?) = check {
        TaleOpenFeedCard(tale, mine, null).Content(FeedContext(camille, family, today, false))
    }

    @Test
    fun `the tile of a story I can write`() = tile(story(4), null)

    @Test
    fun `the tile of a story I began`() = tile(story(4), TaleMine(started = true, lastAt = 1))

    @Test
    fun `the tile when everyone writes an end`() = tile(story(30, TaleStatus.Ending), null)

    @Test
    fun `the tile of the vote`() = tile(story(30, TaleStatus.Voting), TaleMine(endKey = "k2"))

    @Test
    fun `a revealed story, its sentences and its other ends opened`() = check {
        Column {
            TaleRevealedTile(
                revealed, family.members, today, inDetail = true, onReadAll = null,
                openedAtFirst = setOf(1, TALE_END_OPEN, TALE_OTHER_ENDS_OPEN),
            )
        }
    }

    @Test
    fun `a revealed story in the gazette`() = check {
        Column { TaleRevealedTile(revealed, family.members, today, inDetail = false, onReadAll = {}) }
    }

    @Test
    fun `the end of a story is only read after its last sentence`() {
        compose.setContent { PaperTheme { Column { TaleRevealedTile(revealed, family.members, today, inDetail = false, onReadAll = {}) } } }
        compose.onNodeWithText("Lire l’histoire et sa fin ›").assertExists()
        compose.onNodeWithText(revealed.end!!.text, substring = true).assertDoesNotExist()
    }

    @Test
    fun `the detail of a revealed story, for who can hide a sentence`() = check {
        Column { TaleRevealedTile(revealed, family.members, today, inDetail = true, onReadAll = null, onHide = {}, openedAtFirst = setOf(0)) }
    }

    @Test
    fun `the line of the story in Ma journée`() = check {
        TaleDayRow("L'histoire sans fin continue", "4 phrases · se dévoile dim. 27 déc.", onWrite = {}, onSkip = {})
    }

    @Test
    fun `the line of the story in Publier`() = check { TalePublishRow(TaleRowState(story(4), null), onClick = {}) }

    private fun sheet(me: Member, open: Tale?, mine: TaleMine? = null, text: String = "", children: List<Member> = emptyList(), picked: String? = null) = check {
        PaperTheme {
            TaleSheetScreen(
                me,
                TaleSheetUiState.Ready(
                    open = open, mine = mine, text = text,
                    starters = listOf("Un matin, le chat de Papy avait disparu…", "Ce Noël-là, il a neigé du chocolat…"),
                    chosen = null, children = children, forId = null, sending = false, moved = false, childWait = 0, emptyTouched = false, failed = false,
                    ballot = if (open?.status == TaleStatus.Voting) taleBallot(open, me.id) else emptyList(), picked = picked,
                ),
                TaleSheetActions(), onBackToPost = {}, onClose = {},
            )
        }
    }

    @Test
    fun `the volet to begin a story`() = sheet(camille, null)

    @Test
    fun `the volet to go on, for a child too`() = sheet(ines, story(4), text = "Le renne a dit merci.", children = listOf(jules))

    @Test
    fun `the volet to write an end`() = sheet(ines, story(30, TaleStatus.Ending), text = "Et il est resté.", children = listOf(jules))

    @Test
    fun `the volet to vote`() = sheet(ines, story(30, TaleStatus.Voting), mine = TaleMine(endKey = "k2"), children = listOf(jules), picked = "k3")
}
