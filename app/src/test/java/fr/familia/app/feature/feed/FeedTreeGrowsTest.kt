package fr.familia.app.feature.feed

import fr.familia.app.core.data.CommentPage
import fr.familia.app.core.data.EventCommentRepository
import fr.familia.app.core.model.EventComment
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Reaction
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.goodnews.FakeGoodNews
import fr.familia.app.feature.goodnews.goodNews
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** « L'arbre grandit », the announcement of the défi of the month, as a tile of the gazette. */
class FeedTreeGrowsTest {
    private val news = goodNews("challenge-2026-12", TestFamily.adult).copy(
        text = "🎄 L'arbre grandit grâce au défi\u00A0: Le mois de Noël. Chacun peut encore participer\u00A0!",
        photoIds = emptyList(), authorId = "familia", authorName = "Familia", challengeMonth = "2026-12",
    )

    @Test
    fun `the sentence of the server is cut in emoji, défi and invitation`() {
        assertEquals(TreeGrowsText("🎄", "Le mois de Noël", "Chacun peut encore participer\u00A0!"), treeGrowsText(news.text))
    }

    @Test
    fun `the sentence of before the 24th December is read too`() {
        val before = "🏖️ Défi réussi\u00A0: Le mois des vacances, la suite. Bravo à toute la famille\u00A0!"
        assertEquals(TreeGrowsText("🏖️", "Le mois des vacances, la suite", "Bravo à toute la famille\u00A0!"), treeGrowsText(before))
    }

    @Test
    fun `a title with a full stop stays whole`() {
        val text = "🎲 L'arbre grandit grâce au défi\u00A0: Jouer. Encore. Chacun peut encore participer\u00A0!"
        assertEquals("Jouer. Encore", treeGrowsText(text).title)
    }

    @Test
    fun `another sentence shows whole, never lost`() {
        assertEquals(TreeGrowsText("🏆", "Bravo", null), treeGrowsText("Bravo"))
    }

    @Test
    fun `its J'aime are the ones already given on the announcement`() = runTest {
        val repository = FakeGoodNews(listOf(news))
        val given = news.copy(reactions = mapOf("adult1" to Reaction.Heart, "kid1" to Reaction.ThumbsUp))
        val thread = GoodNewsThreads(given, repository, null).observe("x").first()
        assertEquals(mapOf("adult1" to "❤️", "kid1" to "👏"), thread.reactions)

        GoodNewsThreads(news, repository, null).react("x", "adult1", "🎉")
        assertEquals(mapOf("adult1" to Reaction.Party), repository.posts.value.single().reactions)
        GoodNewsThreads(news, repository, null).react("x", "adult1", null)
        assertTrue(repository.posts.value.single().reactions.isEmpty())
    }

    @Test
    fun `only the reactions the announcement can keep are offered`() {
        assertEquals(listOf("❤️", "😂", "👏", "😮", "🎉"), goodNewsReactions)
    }

    @Test
    fun `its comments are the ones already there, read only when there are some`() = runTest {
        val comments = OneComment()
        assertEquals(FeedCommentsState(0, emptyList()), GoodNewsOwnComments(news, comments).observe().first())
        assertEquals(0, comments.reads)
        val commented = news.copy(commentCount = 3)
        val state = GoodNewsOwnComments(commented, comments).observe().first()
        assertEquals(FeedCommentsState(3, listOf(FeedCommentLine("Camille", "Bravo"))), state)
        val thread = GoodNewsThreads(commented, FakeGoodNews(), comments).observe("x").first()
        assertTrue(thread.commentedBy("adult1"))
        assertFalse(thread.commentedBy("kid1"))
    }

    @Test
    fun `only the announcement of the défi becomes this tile`() {
        assertTrue(goodNewsCard(news, null, null) is TreeGrowsFeedCard)
        assertTrue(goodNewsCard(goodNews("n1", TestFamily.adult), null, null) is GoodNewsFeedCard)
    }
}

/** One comment, by « Camille »; counts how often it is read. */
internal class OneComment : EventCommentRepository {
    var reads = 0

    override fun observe(eventId: String, limit: Int): Flow<CommentPage> {
        reads++
        return flowOf(CommentPage(listOf(EventComment("c1", "Bravo", "adult1", "Camille", null)), hasMore = true))
    }

    override suspend fun add(eventId: String, text: String, me: Member, mentionIds: List<String>) = Unit
    override suspend fun edit(eventId: String, commentId: String, text: String, mentionIds: List<String>) = Unit
    override suspend fun delete(eventId: String, commentId: String) = Unit
    override fun observeMuted(eventId: String, memberId: String): Flow<Boolean> = flowOf(false)
    override suspend fun setMuted(eventId: String, memberId: String, muted: Boolean) = Unit
}
