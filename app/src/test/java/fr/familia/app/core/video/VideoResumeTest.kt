package fr.familia.app.core.video

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.photo.PhotoStorage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.PostFeedCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Instant
import java.time.LocalDate

/** The phone turned while a video plays (retour d'essai du 01/01): it goes on, it does not start again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class VideoResumeTest {

    @get:Rule
    val compose = createComposeRule()

    private val storage = object : PhotoStorage {
        override suspend fun upload(path: String, jpeg: ByteArray) = Unit
        override suspend fun delete(path: String) = Unit
        override suspend fun downloadUrl(path: String): String = "file:///nowhere/$path"
    }

    private fun View.playerView(): PlayerView? = when (this) {
        is PlayerView -> this
        is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).playerView() }
        else -> null
    }

    /** The player on the screen now, null when no video is open. */
    private fun shownPlayer(): Player? = compose.runOnIdle {
        ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView?.playerView()?.player
    }

    private fun openSheet(path: () -> String = { "a.mp4" }): StateRestorationTester {
        val turn = StateRestorationTester(compose)
        turn.setContent {
            FamiliaTheme {
                CompositionLocalProvider(LocalPhotoStorage provides storage) { VideoPlayerSheet(path(), onClose = {}) }
            }
        }
        return turn
    }

    @Test
    fun `the video goes on at the same place`() {
        val turn = openSheet()
        val before = shownPlayer()!!
        compose.runOnIdle { before.seekTo(7_000) }
        turn.emulateSavedInstanceStateRestore()
        val after = shownPlayer()!!
        assertNotSame(before, after)
        compose.runOnIdle {
            assertEquals(7_000, after.currentPosition)
            assertTrue(after.playWhenReady)
        }
    }

    @Test
    fun `a paused video stays paused, turned twice`() {
        val turn = openSheet()
        val first = shownPlayer()!!
        compose.runOnIdle {
            first.seekTo(7_000)
            first.pause()
        }
        turn.emulateSavedInstanceStateRestore()
        turn.emulateSavedInstanceStateRestore()
        val after = shownPlayer()!!
        compose.runOnIdle {
            assertEquals(7_000, after.currentPosition)
            assertFalse(after.playWhenReady)
        }
    }

    @Test
    fun `another video starts at its beginning`() {
        var path by mutableStateOf("a.mp4")
        openSheet { path }
        val first = shownPlayer()!!
        compose.runOnIdle {
            first.seekTo(7_000)
            first.pause()
            path = "b.mp4"
        }
        val second = shownPlayer()!!
        assertNotSame(first, second)
        compose.runOnIdle {
            assertEquals(0, second.currentPosition)
            assertTrue(second.playWhenReady)
        }
    }

    /** Lying down, the screen is low: the tile of the video is under it, its video stays open. */
    @Test
    fun `in the gazette, the video stays open when its tile leaves the screen`() {
        var high by mutableStateOf(700.dp)
        val at = Instant.parse("2026-12-04T17:12:00Z")
        val long = GazettePost("p2", "a", "Camille", "Un long mot\n".repeat(12), createdAt = at.plusSeconds(60))
        val video = GazettePost("p1", "a", "Camille", "", videoIds = listOf("v1"), createdAt = at)
        val state = FeedState(
            cards = listOf(PostFeedCard(long, posts = null), PostFeedCard(video, posts = null)),
            context = FeedContext(TestFamily.adult, TestFamily.family, LocalDate.of(2026, 12, 4), false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
        )
        val turn = StateRestorationTester(compose)
        turn.setContent {
            FamiliaTheme {
                CompositionLocalProvider(LocalPhotoStorage provides storage) { Box(Modifier.height(high)) { FeedList(state) } }
            }
        }
        compose.onAllNodesWithContentDescription("Lire la vidéo").onFirst().performClick()
        val before = shownPlayer()!!
        compose.runOnIdle {
            before.seekTo(7_000)
            high = 150.dp
        }
        turn.emulateSavedInstanceStateRestore()
        compose.onAllNodesWithContentDescription("Lire la vidéo").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        val after = shownPlayer()
        assertNotNull(after)
        compose.runOnIdle { assertEquals(7_000, after!!.currentPosition) }
    }
}
