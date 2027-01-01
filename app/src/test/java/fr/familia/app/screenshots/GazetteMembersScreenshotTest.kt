package fr.familia.app.screenshots

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.AlbumFeedCard
import fr.familia.app.feature.feed.FeedAlbum
import fr.familia.app.feature.feed.FeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.PostFeedCard
import fr.familia.app.feature.feed.RecipeFeedCard
import fr.familia.app.feature.feed.WhoIsItFeedCard
import fr.familia.app.feature.feed.WishesDay
import fr.familia.app.feature.feed.WishesFeedCard
import fr.familia.app.feature.recipes.FakeRecipes
import fr.familia.app.feature.yearago.MemoryAlbum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * The publications of the members as « tickets » v2 (spec-tuiles-gazette-v2, lot 2): a word, photos,
 * an album, wishes, a recipe and a Qui est-ce ?, in light, in dark and with the font at 130 %. No
 * image is loaded: the photos show their frame. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h2400dp-xxhdpi")
class GazetteMembersScreenshotTest {

    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("b", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(adult, child))
    private val today = LocalDate.of(2026, 12, 4)

    private fun feed(): FeedState {
        val word = GazettePost(
            "p1", "a", "Camille", "Premier bain de mer de l'hiver, l'eau était à 12 degrés et personne n'a reculé.",
            createdAt = Instant.parse("2026-12-04T17:12:00Z"),
        )
        val photos = GazettePost("p2", "b", "Noé", "Le sapin est prêt", photoIds = listOf("x1", "x2", "x3"), createdAt = Instant.parse("2026-12-04T16:40:00Z"))
        val album = FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Event, "e1", "Repas de fête chez les grands-parents"), "events/e1", today)
        val albumPhotos = (1..23).map { AlbumPhoto("events/e1", "a", "Camille", it, Instant.parse("2026-12-04T15:54:00Z")) }
        val wishes = WishesDay(
            "l1", "b", today,
            listOf("Fusée en briques", "Toupie lumineuse", "Camion de pompiers", "Bateau pirate"),
            Instant.parse("2026-12-04T14:48:00Z"),
        )
        val recipe = Recipe("r1", "Tarte aux pommes", "Mamie", null, 6, "", "", emptyList(), "a", "Camille", Instant.parse("2026-12-04T12:00:00Z"), minutes = 45)
        val whoIsIt = WhoIsItPost("w1", "b", "Noé", "Un mariage, au printemps", Instant.parse("2026-12-04T10:00:00Z"), revealAt = Instant.parse("2099-12-05T10:00:00Z"), guessers = listOf("c", "d"))
        return stateOf(
            listOf(
                PostFeedCard(word, posts = null),
                PostFeedCard(photos, posts = null),
                AlbumFeedCard(album, today, albumPhotos),
                WishesFeedCard(wishes),
                RecipeFeedCard(recipe, FakeRecipes(), null),
                WhoIsItFeedCard(whoIsIt),
            ),
        )
    }

    private fun stateOf(cards: List<FeedCard>): FeedState =
        FeedState(
            cards = cards,
            context = FeedContext(adult, family, today, false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(Threads, null, adult, false),
        )

    private object Threads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(
            GazetteThread(
                reactions = mapOf("a" to "❤️", "b" to "😮", "c" to "❤️", "d" to "❤️"),
                commentCount = 2,
                last = listOf(GazetteLastComment("c1", "b", "Noé", "Trop beau !", null)),
            ),
        )

        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    @Test
    fun light() = capture("gazette_v2_membres_clair", dark = false, scale = 1f)

    @Test
    fun dark() = capture("gazette_v2_membres_sombre", dark = true, scale = 1f)

    @Test
    fun bigFont() = capture("gazette_v2_membres_police_130", dark = false, scale = 1.3f)

    @Test
    fun hugeFont() = capture("gazette_v2_membres_police_200", dark = false, scale = 2f)

    /** A photo to guess back up at its reveal: « dévoile son Qui est-ce ? » (CADRAGE-1, 01/01). */
    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun revealedWhoIsIt() = capture("gazette_v2_qui_est_ce_devoile", dark = false, scale = 1f, state = revealed())

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun revealedWhoIsItBigFont() = capture("gazette_v2_qui_est_ce_devoile_police_130", dark = false, scale = 1.3f, state = revealed())

    private fun revealed(): FeedState {
        val at = Instant.parse("2026-12-04T17:00:00Z")
        val post = WhoIsItPost("w2", "b", "Noé", "Un mariage, au printemps", Instant.parse("2026-12-01T10:00:00Z"), revealAt = at, guessers = listOf("c", "d"))
        return stateOf(listOf(WhoIsItFeedCard(post, at)))
    }

    private fun capture(name: String, dark: Boolean, scale: Float, state: FeedState = feed()) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = dark) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { FeedList(state, onPublish = {}) }
            }
        }
    }
}
