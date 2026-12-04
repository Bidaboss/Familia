package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.AlbumFeedCard
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedAlbum
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.LocalFeedGlass
import fr.familia.app.feature.feed.WishesDay
import fr.familia.app.feature.feed.WishesFeedCard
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
 * Les tuiles photos et envies (maquettes tuiles-membres-v2 et tuiles-envies-v4, 04/12), on the photo
 * of the Accueil and on the cream. No image is loaded: the mosaic shows its frame and its veil.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h900dp-xxhdpi")
class FeedTilesScreenshotTest {

    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("b", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(adult, child))
    private val today = LocalDate.of(2026, 12, 4)

    private fun feed(): FeedState {
        val album = FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Event, "e1", "Repas de fête"), "events/e1", today)
        val photos = (1..23).map { AlbumPhoto("events/e1", "a", "Camille", it, Instant.parse("2026-12-04T18:54:00Z")) }
        val many = WishesDay(
            "l1", "b", today,
            listOf("Fusée en briques", "Toupie lumineuse", "Camion de pompiers", "Ambulance avec son hélicoptère de secours", "Bateau pirate", "Casque de vélo"),
            Instant.parse("2026-12-04T17:48:00Z"),
        )
        val two = WishesDay("l1", "b", today.minusDays(1), listOf("Fusée en briques", "Toupie lumineuse"), Instant.parse("2026-12-03T17:48:00Z"))
        return FeedState(
            cards = listOf(
                EventFeedCard(
                    Event(
                        "e2", "Goûter du dimanche", today.plusDays(2), LocalTime.of(15, 30), null, null,
                        EventTarget.ForFamily, "b", "Noé", createdAt = Instant.parse("2026-12-04T21:59:00Z"),
                    ),
                    canAnswer = false, rsvps = null, comments = null,
                ),
                AlbumFeedCard(album, today, photos),
                WishesFeedCard(many),
                WishesFeedCard(two),
            ),
            context = FeedContext(adult, family, today, false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(Threads, null, adult, false),
        )
    }

    private object Threads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(GazetteThread(reactions = mapOf("a" to "🎉", "b" to "🥳"), commentCount = 1))
        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    @Test
    fun tilesOnPhoto() = capture("gazette_tuiles_photo") {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF4A5A4A), Color(0xFF2E3A30))))) {
            CompositionLocalProvider(LocalFeedGlass provides true) { FeedList(feed(), onPublish = {}) }
        }
    }

    @Test
    fun tilesOnCream() = capture("gazette_tuiles_creme") { FeedList(feed(), onPublish = {}) }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme(darkTheme = false) { content() } }
    }
}
