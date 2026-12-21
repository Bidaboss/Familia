package fr.familia.app.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.HelpAsk
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.HelpPollFeedCard
import fr.familia.app.feature.polls.FakePolls
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The tile « Coup de main » in the style of the others (maquette coup-de-main-FIGE-v1, DESIGN-1 of 21/12),
 * through FeedList to have the foot: A to answer, B I said yes, C I said no (any day), D complete (my yes,
 * the track at 45 %), E my own demand (« Voir les réponses », « ⋯ »). At 100, 130 and 200 % on 360 dp,
 * and at 100 % on 320 dp. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h3400dp-xxhdpi")
class HelpPollTileScreenshotTest {

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val jules = Member("b", "Jules", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val alix = Member("c", "Alix", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val theo = Member("d", "Théo", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un"), Household("h2", "Foyer Deux")), listOf(me, jules, alix, theo))
    private val today = LocalDate.of(2026, 12, 21)
    private val everyone = listOf("a", "b", "c", "d")

    private fun at(hour: Int, minute: Int): Instant = today.atTime(hour, minute).atZone(ZoneId.of("Europe/Paris")).toInstant()

    private fun help(
        id: String,
        question: String,
        author: Member,
        day: String,
        wanted: Int,
        createdAt: Instant,
        closed: Boolean = false,
        chosen: Int? = null,
    ) = Poll(
        id, Poll.Kind.Help, question, listOf(day), false, everyone - author.id, everyone, null, null, closed, chosen, null,
        author.id, author.firstName, createdAt, HelpAsk(wanted = wanted, endTime = LocalTime.of(23, 0)),
    )

    private object Threads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(
            GazetteThread(
                reactions = mapOf("b" to "❤️"),
                commentCount = 1,
                last = listOf(GazetteLastComment("c1", "b", "Jules", "Je regarde mon planning !", null)),
            ),
        )

        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    private fun capture(name: String, scale: Float) {
        val toAnswer = help("hA", "Qui peut garder Noé vendredi soir ?", alix, "2027-01-08 19:00", 2, at(9, 40))
        val saidYes = help("hB", "Qui peut garder Noé vendredi soir ?", alix, "2027-01-08 19:00", 2, at(9, 41))
        val saidNo = help("hC", "Est-ce que quelqu'un a des affaires de ski à me prêter ?", theo, Poll.HELP_ANY_DAY, 1, at(10, 8))
        val complete = help("hD", "Qui peut garder Noé vendredi soir ?", alix, "2027-01-08 19:00", 2, at(9, 42), closed = true, chosen = 0)
        val mine = help("hE", "Qui peut garder Noé vendredi soir ?", me, "2027-01-08 19:00", 2, at(9, 43))
        val polls = FakePolls(listOf(toAnswer, saidYes, saidNo, complete, mine))
        fun yes(id: String) = PollVote(id, listOf(DateAnswer.Yes), votedBy = id)
        polls.votes.value = mapOf(
            "hB" to listOf(yes("a")),
            "hC" to listOf(PollVote("a", listOf(DateAnswer.No), votedBy = "a")),
            "hD" to listOf(yes("a"), yes("b")),
            "hE" to listOf(yes("b")),
        )
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    val state = FeedState(
                        cards = listOf(toAnswer, saidYes, saidNo, complete, mine).map { HelpPollFeedCard(it, polls) },
                        context = FeedContext(me, family, today, false),
                        unseen = 0,
                        canLoadMore = false,
                        onMore = {},
                        onSeen = {},
                        social = FeedSocialEnv(Threads, null, me, false),
                    )
                    FeedList(state, onPublish = {})
                }
            }
        }
    }

    @Test
    fun light() = capture("coup_de_main_tuile_100", scale = 1f)

    @Test
    @Config(qualifiers = "w360dp-h4400dp-xxhdpi")
    fun bigFont() = capture("coup_de_main_tuile_130", scale = 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h7600dp-xxhdpi")
    fun hugeFont() = capture("coup_de_main_tuile_200", scale = 2f)

    @Test
    @Config(qualifiers = "w320dp-h3800dp-xxhdpi")
    fun narrow() = capture("coup_de_main_tuile_320dp", scale = 1f)
}
