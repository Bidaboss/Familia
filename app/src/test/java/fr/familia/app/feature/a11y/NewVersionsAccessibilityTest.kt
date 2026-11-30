package fr.familia.app.feature.a11y

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyConfig
import fr.familia.app.core.model.CustodyDays
import fr.familia.app.core.model.Event
import fr.familia.app.feature.custody.CustodyFicheContent
import fr.familia.app.feature.planning.PlanningCustody
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.ui.checkAccessibility
import fr.familia.app.feature.feed.BirthdayFeedCard
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.GoodNewsFeedCard
import fr.familia.app.feature.feed.HelpFeedCard
import fr.familia.app.feature.home.MyDayBanner
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.home.MyDayPill
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import fr.familia.app.feature.goodnews.previewGoodNewsItems
import fr.familia.app.feature.helprequests.helpRequest
import fr.familia.app.feature.planning.PlanningMode
import fr.familia.app.feature.planning.PlanningV2
import fr.familia.app.feature.planning.previewPlanning
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * AVIS-22: the new versions the family discovers on the 21st pass the same checks as the old
 * screens. Police 200 % and TalkBack on the new Planning (week and month, adult and child) and on
 * the fil d'actualité of the Accueil, with the common check of [checkAccessibility]: everything one
 * can touch is read by TalkBack and is big enough. The same screens read only (« Voir comme », Mode
 * présentation) are checked too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi", fontScale = 2f)
class NewVersionsAccessibilityTest {

    @get:Rule
    val compose = createComposeRule()

    private fun check(content: @Composable () -> Unit) = compose.checkAccessibility(content)

    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("c", "Noé", null, LocalDate.of(2015, 11, 18), "h1", MemberProfile.ChildWithApp, false, listOf("a"), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(adult, child))
    private val today = LocalDate.of(2026, 11, 18)

    @Test
    fun `the new Planning by week`() = check { PlanningV2(previewPlanning(), adult, {}, {}, onShareBirthday = {}) }

    @Test
    fun `the new Planning by month`() = check {
        PlanningV2(previewPlanning(), adult, {}, {}, onShareBirthday = null, initialMode = PlanningMode.Month)
    }

    @Test
    fun `the new Planning of a child`() = check { PlanningV2(previewPlanning(), child, {}, {}, onShareBirthday = null) }

    // Récit 135: the golden days and the band of custody, then the page seen from another household.
    private val custody = Custody(
        CustodyConfig("Enfants Camille", "Le Val-de-Brume", "Port-Joie", "papa", "h1", "a"),
        CustodyDays((16..20).map { LocalDate.of(2026, 12, it) }.toSet(), hasUrl = true, readAt = Instant.EPOCH, found = 2, error = null),
    )

    @Test
    fun `the Planning with the days of custody`() = check {
        PlanningV2(previewPlanning(), adult, {}, {}, onShareBirthday = null, custody = PlanningCustody(custody, family))
    }

    @Test
    fun `the place on the page, seen from another household`() = check {
        CustodyFicheContent(custody, family, LocalDate.of(2026, 12, 19), isMe = false, otherHousehold = true)
    }

    @Test
    fun `the place on my own page`() = check {
        CustodyFicheContent(custody, family, LocalDate.of(2026, 12, 19), isMe = true, otherHousehold = false)
    }

    private val bannerAnswers = listOf(MyDayLine("a", "🤝", "Une cousine cherche un coup de main", "Garder les enfants samedi", "Répondre") {})
    private val bannerOthers = listOf(MyDayLine("e", "📅", "Judo · 18 h", "Demain", "Ouvrir") {})

    @Test
    fun `the banner Ma journée folded`() = check {
        MyDayBanner(bannerAnswers, bannerOthers, calm = "Rien d'urgent", open = false, onToggle = {}, onOpenPlanning = {})
    }

    @Test
    fun `the banner Ma journée unfolded`() = check {
        MyDayBanner(bannerAnswers, bannerOthers, calm = "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
    }

    @Test
    fun `the pill of Ma journée at the top of the gazette`() = check { MyDayPill(3, onClick = {}) }

    @Test
    fun `the day pill of the gazette that opens the Planning`() = check {
        fr.familia.app.feature.feed.FeedDayHeader("Aujourd'hui · dim. 29 nov.", "☀️", onOpen = {}, spoken = "Ouvrir le Planning : dimanche 29 novembre")
    }

    @Test
    fun `the fil d'actualité`() = check { FeedList(feed(readOnly = false)) }

    @Test
    fun `the fil d'actualité read only, in Voir comme`() = check { FeedList(feed(readOnly = true)) }

    private fun feed(readOnly: Boolean): FeedState {
        val event = Event(
            "e1", "Repas de famille", today.plusDays(3), LocalTime.of(12, 30), "Chez Inès", null,
            EventTarget.ForFamily, "a", "Camille", createdAt = Instant.parse("2026-11-18T09:00:00Z"),
        )
        val cards = listOf(
            EventFeedCard(event, canAnswer = true, rsvps = null, comments = null),
            BirthdayFeedCard(Birthday(child, today, 11), wishes = true),
            GoodNewsFeedCard(previewGoodNewsItems().first().news, goodNews = null, comments = null),
            HelpFeedCard(helpRequest("h1", adult, listOf("a2")), requests = null),
        )
        return FeedState(
            cards = cards,
            context = FeedContext(adult, family, today, readOnly),
            unseen = 2,
            canLoadMore = true,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(FakeThreads, null, adult, readOnly),
        )
    }

    /** Two J'aime and one comment on every card (récit 115). */
    private object FakeThreads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(
            GazetteThread(
                reactions = mapOf("a" to "💛", "b" to "🎉"),
                commentCount = 3,
                last = listOf(GazetteLastComment("c1", "b", "Noé", "Trop bien, on vient !", null)),
            ),
        )

        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }
}
