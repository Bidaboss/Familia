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
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.FakeRsvps
import fr.familia.app.feature.feed.AlbumFeedCard
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedAlbum
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.GazetteTileGap
import fr.familia.app.feature.feed.LocalFeedSocialEnv
import fr.familia.app.feature.feed.PollFeedCard
import fr.familia.app.feature.feed.PostFeedCard
import fr.familia.app.feature.feed.RecipeFeedCard
import fr.familia.app.feature.feed.WhoIsItFeedCard
import fr.familia.app.feature.feed.WishesDay
import fr.familia.app.feature.feed.WishesFeedCard
import fr.familia.app.feature.feed.YearTileFeedCard
import fr.familia.app.feature.polls.FakePolls
import fr.familia.app.feature.polls.poll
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
import java.time.LocalTime

/**
 * The thin band of the members' tiles (AUDIT-2 of 19/12, maquette gazette-allegee-reponse-FIGE-v2,
 * column « Après, v2 »): the gazette in the order of the maquette, a word of mine (with « ⋯ »), photos,
 * an event, an album, wishes, a date poll, a recipe, a Qui est-ce ?, and Notre année which keeps its
 * light band. At 100, 130 and 200 % on 360 dp, and at 100 % on 320 dp. The app is always light. No
 * image is loaded: the photos show their frame. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h4200dp-xxhdpi")
class GazetteBandeauFinScreenshotTest {

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val noe = Member("b", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, emptyList(), null)
    private val ines = Member("c", "Inès", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val theo = Member("d", "Théo", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un"), Household("h2", "Foyer Deux")), listOf(me, noe, ines, theo))
    private val today = LocalDate.of(2026, 12, 19)

    private fun at(hour: Int, minute: Int): Instant = today.atTime(hour, minute).atZone(java.time.ZoneId.of("Europe/Paris")).toInstant()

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

    private fun capture(name: String, scale: Float) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, scale),
                    LocalFeedSocialEnv provides FeedSocialEnv(Threads, null, me, false),
                ) {
                    val context = FeedContext(me, family, today, false)
                    val word = GazettePost("p1", "a", "Camille", "Premier bain de mer de l'hiver, l'eau était à 12 degrés et personne n'a reculé.", createdAt = at(18, 12))
                    val photos = GazettePost("p2", "b", "Noé", "Le sapin est prêt", photoIds = listOf("x1", "x2", "x3"), createdAt = at(17, 40))
                    val event = Event(
                        "e1", "Repas de fête", today.plusDays(1), LocalTime.of(19, 30), "Chez les grands-parents", null,
                        EventTarget.ForFamily, "c", "Inès", createdAt = at(16, 5),
                    )
                    val album = FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Event, "e0", "Repas de fête chez les grands-parents"), "events/e0", today)
                    val albumPhotos = (1..23).map { AlbumPhoto("events/e0", "a", "Camille", it, at(14, 30)) }
                    val wishes = WishesDay("l1", "b", today, listOf("Fusée en briques", "Toupie lumineuse", "Camion de pompiers", "Bateau pirate"), at(15, 48))
                    val dates = poll("d1", authorId = "d", askedIds = listOf("a", "b", "c", "d"), kind = Poll.Kind.Date, options = listOf("2027-01-03", "2027-01-10"))
                        .copy(question = "Galette des rois : quel dimanche ?", authorName = "Théo", createdAt = at(11, 20))
                    val recipe = Recipe("r1", "Tarte aux pommes", "Mamie", null, 6, "", "", emptyList(), "a", "Camille", at(10, 2), minutes = 45)
                    val whoIsIt = WhoIsItPost("w1", "b", "Noé", "Un mariage, au printemps", at(9, 30), revealAt = Instant.parse("2099-12-05T10:00:00Z"))
                    Column(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(GazetteTileGap),
                    ) {
                        PostFeedCard(word, posts = null).Content(context)
                        PostFeedCard(photos, posts = null).Content(context)
                        EventFeedCard(event, canAnswer = true, rsvps = FakeRsvps(), comments = null).Content(context)
                        AlbumFeedCard(album, today, albumPhotos).Content(context)
                        WishesFeedCard(wishes).Content(context)
                        PollFeedCard(dates, FakePolls(listOf(dates))).Content(context)
                        RecipeFeedCard(recipe, FakeRecipes(), null).Content(context)
                        WhoIsItFeedCard(whoIsIt).Content(context)
                        // A tile made by Familia keeps its light band (rule 3).
                        YearTileFeedCard(2026).Content(context)
                    }
                }
            }
        }
    }

    @Test
    fun light() = capture("gazette_bandeau_fin_100", scale = 1f)

    @Test
    fun bigFont() = capture("gazette_bandeau_fin_130", scale = 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h7600dp-xxhdpi")
    fun hugeFont() = capture("gazette_bandeau_fin_200", scale = 2f)

    @Test
    @Config(qualifiers = "w320dp-h4600dp-xxhdpi")
    fun narrow() = capture("gazette_bandeau_fin_320dp", scale = 1f)
}
