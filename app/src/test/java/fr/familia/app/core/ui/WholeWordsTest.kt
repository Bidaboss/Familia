package fr.familia.app.core.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.a11y.VoyageScreens
import fr.familia.app.feature.events.edit.EventEditScreen
import fr.familia.app.feature.events.edit.previewEventState
import fr.familia.app.feature.feed.BirthdayFeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.YearTileFeedCard
import fr.familia.app.feature.gifts.GiftsScreen
import fr.familia.app.feature.gifts.previewGifts
import fr.familia.app.feature.members.MembersUiState
import fr.familia.app.feature.members.edit.BirthDateField
import fr.familia.app.feature.members.manage.ManageFamilyScreen
import fr.familia.app.feature.members.previewGroups
import fr.familia.app.feature.polls.detail.PollDetailScreen
import fr.familia.app.feature.polls.detail.previewPollDetail
import fr.familia.app.feature.polls.edit.PollEditScreen
import fr.familia.app.feature.polls.edit.previewPollEdit
import fr.familia.app.feature.trips.detail.TimelineActions
import fr.familia.app.feature.trips.detail.TripTimelineSection
import fr.familia.app.feature.trips.detail.previewTripDetail
import fr.familia.app.feature.trips.step.StepEditScreen
import fr.familia.app.feature.trips.step.previewStepEditState
import fr.familia.app.screenshots.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/**
 * A name beside a button or a pill keeps its words whole, in every text size and on a small phone
 * (DEV-2, 22/12): it was written letter by letter, « In / è / s », the pill having taken the line.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class WholeWordsTest {

    @Test
    fun `the name of someone with new wishes`() = assertWhole("Inès", "Aucune envie", "nouvelles") {
        Surface { GiftsScreen(previewGifts().copy(newWishes = mapOf("w-b" to 2)), {}, {}) }
    }

    @Test
    fun `an invitation of Gérer la famille`() = assertWhole("Camille", "Adresse Google à ajouter") {
        Surface { ManageFamilyScreen(MembersUiState.Success(previewGroups(), "a", ownerId = "a", isOwner = true), {}, {}, {}, {}) }
    }

    @Test
    fun `the birth date of a fiche`() = assertWhole("1990", "Changer", "Effacer") {
        Surface { Column(Modifier.padding(24.dp)) { BirthDateField(LocalDate.of(1990, 5, 4), false, LocalDate.of(2026, 12, 22)) {} } }
    }

    @Test
    fun `the answers of a poll, its dates and its result`() {
        val open = previewPollDetail()
        val chosen = open.copy(
            poll = open.poll.copy(closed = true, chosen = 0), isOpen = false, answers = emptyList(),
            results = open.results.map { it.copy(isChosen = it.index == 0) },
        )
        listOf(open to "Peut-être", chosen to "décembre").forEach { (state, text) ->
            assertWhole(text) { Surface { PollDetailScreen(state, { _, _, _ -> }, { _, _ -> }, {}, {}, { _, _ -> }, {}, {}, {}, {}, today = pollDay) } }
        }
        assertWhole("déc.") { Surface { PollEditScreen(previewPollEdit(), {}, {}, {}, {}, {}, {}, {}, today = pollDay) } }
    }

    @Test
    fun `the hour of an event`() = assertWhole("Repas de Noël", "19\u00A0h\u00A030") {
        Surface { EventEditScreen(previewEventState(), {}, {}, {}, {}) }
    }

    @Test
    fun `the kinds and the dates of a step`() = assertWhole("Destination", "2\u00A0août\u00A02027") {
        Surface { StepEditScreen(previewStepEditState(), {}, {}, {}, {}) }
    }

    @Test
    fun `the dates and the accommodation of a destination`() = assertWhole("2\u00A0août", "9\u00A0août", "Hébergement", "Gîte des Pins", "Spot") {
        Surface { VoyageScreens.screen("the page of a destination")() }
    }

    @Test
    fun `a birthday and the year in the Gazette`() {
        val sam = Member("s", "Sam", null, null, "h1", MemberProfile.ChildWithoutApp, false, emptyList(), null)
        val me = sam.copy(id = "a", firstName = "Camille", profile = MemberProfile.Adult)
        val today = LocalDate.of(2026, 12, 19)
        val cards = listOf(BirthdayFeedCard(Birthday(sam, today, 11), wishes = true), YearTileFeedCard(2026))
        val state = FeedState(cards, FeedContext(me, Family(emptyList(), listOf(me, sam)), today, false), 0, canLoadMore = false, onMore = {}, onSeen = {})
        assertWhole("19\u00A0décembre", "2026") { Surface { FeedList(state, onPublish = {}) } }
    }

    private val pollDay = LocalDate.of(2026, 11, 20)

    /** « À caser », whose « Choisir le jour » is under the name, and a place with its hour. */
    @Test
    fun `the places of a destination`() {
        val trip = previewTripDetail().trip
        val places = listOf(
            TripPlace("p2", "s2", TripPlaceKind.Spot, "Phare de la Pointe", null, null, null, LocalTime.of(14, 30), null, day = trip.startDate),
            TripPlace("p3", "s2", TripPlaceKind.Restaurant, "Crêperie du Port", null, null, null, null, null),
        )
        val actions = TimelineActions(onPlaceDay = { _, _ -> }, places = mapOf("s2" to places))
        assertWhole("Crêperie du Port", "Restaurant", "Phare de la Pointe") {
            Surface { Column(Modifier.padding(16.dp)) { TripTimelineSection(trip, previewTripDetail().steps, actions, today = trip.startDate) } }
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun assertWhole(vararg texts: String, looks: List<Look> = Look.entries, content: @Composable () -> Unit) {
        val cut = mutableListOf<String>()
        looks.forEach { look ->
            look.apply(2400)
            runAndroidComposeUiTest<ComponentActivity> {
                setContent { FamiliaTheme(darkTheme = false) { content() } }
                texts.forEach { text ->
                    val nodes = onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                    assertTrue("« $text » absent (${look.name})", nodes.isNotEmpty())
                    nodes.forEach { node ->
                        val layouts = mutableListOf<TextLayoutResult>()
                        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                        layouts.forEach { layout -> brokenWord(layout)?.let { cut += "${look.name} : $it" } }
                    }
                }
            }
        }
        assertEquals("Mots coupés", emptyList<String>(), cut)
    }

    /** The text with « / » where a line ends inside a word, « (…) » when it is cut short, or null when every word is there. */
    private fun brokenWord(layout: TextLayoutResult): String? {
        val text = layout.layoutInput.text.text
        val breaks = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
            .filter { it in 1 until text.length && text[it - 1].isLetterOrDigit() && text[it].isLetterOrDigit() }
        if (breaks.isEmpty()) return if ((0 until layout.lineCount).any(layout::isLineEllipsized)) "$text (…)" else null
        return breaks.reversed().fold(text) { cut, at -> cut.substring(0, at) + " / " + cut.substring(at) }
    }
}
