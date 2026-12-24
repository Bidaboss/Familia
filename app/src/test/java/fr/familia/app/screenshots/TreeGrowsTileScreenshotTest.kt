package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Reaction
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedNavigation
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.GazetteTileGap
import fr.familia.app.feature.feed.LocalFeedMember
import fr.familia.app.feature.feed.LocalFeedNavigation
import fr.familia.app.feature.feed.LocalFeedSocialEnv
import fr.familia.app.feature.feed.OneComment
import fr.familia.app.feature.feed.TreeGrowsFeedCard
import fr.familia.app.feature.goodnews.FakeGoodNews
import fr.familia.app.feature.goodnews.goodNews
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** « L'arbre grandit »: in its month, then liked and once the month is over. Fictional family. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h700dp-xxhdpi")
class TreeGrowsTileScreenshotTest {
    private val news = goodNews("challenge-2026-12", TestFamily.adult).copy(
        text = "🎄 L'arbre grandit grâce au défi\u00A0: Le mois de Noël. Chacun peut encore participer\u00A0!",
        photoIds = emptyList(), authorId = "familia", authorName = "Familia", challengeMonth = "2026-12",
    )

    private object NoThreads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(GazetteThread())
        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    private fun capture(name: String, scale: Float) {
        val me = TestFamily.adult
        val month = YearMonth.of(2026, 12)
        val liked = news.copy(reactions = mapOf(me.id to Reaction.Heart, TestFamily.kid.id to Reaction.Party))
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, scale),
                    LocalFeedNavigation provides FeedNavigation(onOpenDefi = {}),
                    LocalFeedSocialEnv provides FeedSocialEnv(NoThreads, null, me, readOnly = false),
                    LocalFeedMember provides { id -> TestFamily.family.members.firstOrNull { it.id == id } },
                ) {
                    Column(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(GazetteTileGap),
                    ) {
                        TreeGrowsFeedCard(news, month, FakeGoodNews(), OneComment())
                            .Content(FeedContext(me, TestFamily.family, LocalDate.of(2026, 12, 24), false))
                        TreeGrowsFeedCard(liked, month, FakeGoodNews(), OneComment())
                            .Content(FeedContext(me, TestFamily.family, LocalDate.of(2027, 1, 2), false))
                    }
                }
            }
        }
    }

    @Test
    fun normal() = capture("arbre_grandit_tuile_100", 1f)

    @Test
    @Config(qualifiers = "w360dp-h900dp-xxhdpi")
    fun bigFont() = capture("arbre_grandit_tuile_130", 1.3f)

    @Test
    @Config(qualifiers = "w320dp-h1200dp-xxhdpi")
    fun hugeFontSmallPhone() = capture("arbre_grandit_tuile_200_320dp", 2f)
}
