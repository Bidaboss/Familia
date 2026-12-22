package fr.familia.app.feature.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import fr.familia.app.core.data.CommentPage
import fr.familia.app.core.data.EventCommentRepository
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * « Lui souhaiter » on the birthday tile (19/12): it opens the field of a comment on the tile, the
 * same as Commenter, and the comment goes to the thread of the tile. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class BirthdayWishTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 19)
    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val child = Member("s", "Sam", null, null, "h1", MemberProfile.ChildWithoutApp, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(me, child))

    private object Threads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(GazetteThread())
        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    private class Comments : EventCommentRepository {
        val added = mutableListOf<Pair<String, String>>()
        override fun observe(eventId: String, limit: Int): Flow<CommentPage> = emptyFlow()
        override suspend fun add(eventId: String, text: String, me: Member, mentionIds: List<String>) {
            added += eventId to text
        }
        override suspend fun edit(eventId: String, commentId: String, text: String, mentionIds: List<String>) = Unit
        override suspend fun delete(eventId: String, commentId: String) = Unit
        override fun observeMuted(eventId: String, memberId: String): Flow<Boolean> = flowOf(false)
        override suspend fun setMuted(eventId: String, memberId: String, muted: Boolean) = Unit
    }

    @Test
    fun `Lui souhaiter opens the field of a comment on the tile`() {
        val comments = Comments()
        val card = BirthdayFeedCard(Birthday(child, today, 11), wishes = true)
        val state = FeedState(
            cards = listOf(card),
            context = FeedContext(me, family, today, false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(Threads, comments, me, false),
        )
        compose.setContent { FamiliaTheme { FeedList(state, onPublish = {}) } }
        compose.onNodeWithText("Écrire un commentaire…").assertDoesNotExist()
        compose.onNodeWithText("Lui souhaiter").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Écrire un commentaire…", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `my own birthday has no Lui souhaiter`() {
        val card = BirthdayFeedCard(Birthday(me, today, 40), wishes = true)
        val state = FeedState(
            cards = listOf(card),
            context = FeedContext(me, family, today, false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(Threads, Comments(), me, false),
        )
        compose.setContent { FamiliaTheme { FeedList(state, onPublish = {}) } }
        compose.onNodeWithText("Lui souhaiter").assertDoesNotExist()
        assertTrue(card.key.startsWith("birthday:a:"))
        assertEquals(40, card.pinRank)
    }

    @Test
    fun `what is written stays when the tile leaves the screen and comes back, an unused field closes`() {
        val request = FeedWriteRequest()
        var shown by mutableStateOf(true)
        compose.setContent {
            FamiliaTheme {
                val kept = rememberSaveableStateHolder()
                if (shown) {
                    kept.SaveableStateProvider("tile") {
                        FeedSocialBar(FeedSocial("t1"), FeedSocialEnv(Threads, Comments(), me, false), onOpen = null, writeRequest = request)
                    }
                }
            }
        }
        fun away() {
            shown = false
            compose.waitForIdle()
            shown = true
            compose.waitForIdle()
        }
        request.pending = true
        compose.waitForIdle()
        away()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()

        request.pending = true
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("Bon anniversaire")
        away()
        compose.onNodeWithText("Bon anniversaire").assertIsDisplayed()
    }
}
