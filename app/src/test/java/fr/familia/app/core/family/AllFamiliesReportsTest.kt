package fr.familia.app.core.family

import fr.familia.app.core.crash.PendingCrash
import fr.familia.app.core.data.CrashRepository
import fr.familia.app.core.data.FeedbackRepository
import fr.familia.app.core.model.CrashReport
import fr.familia.app.core.model.Feedback
import fr.familia.app.core.model.FeedbackContext
import fr.familia.app.core.model.FeedbackOrigin
import fr.familia.app.core.model.Member
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AllFamiliesReportsTest {

    private class Feedbacks(vararg items: Feedback) : FeedbackRepository {
        val items = MutableStateFlow(items.toList())
        val answered = mutableListOf<String>()
        val deleted = mutableListOf<String>()
        override suspend fun send(kind: Feedback.Kind, text: String, me: Member, context: FeedbackContext, screenshot: ByteArray?) = Unit
        override fun observeAll(): Flow<List<Feedback>> = items
        override fun observeMine(memberId: String): Flow<List<Feedback>> = items
        override suspend fun setStatus(id: String, status: Feedback.Status, note: String?) {
            answered += id
        }
        override suspend fun delete(id: String, screenshot: String?) {
            deleted += id
        }
    }

    private class Broken : FeedbackRepository {
        override suspend fun send(kind: Feedback.Kind, text: String, me: Member, context: FeedbackContext, screenshot: ByteArray?) = Unit
        override fun observeAll(): Flow<List<Feedback>> = flow { error("refused") }
        override fun observeMine(memberId: String): Flow<List<Feedback>> = observeAll()
        override suspend fun setStatus(id: String, status: Feedback.Status, note: String?) = Unit
        override suspend fun delete(id: String, screenshot: String?) = Unit
    }

    private class Crashes(vararg reports: CrashReport) : CrashRepository {
        val reports = MutableStateFlow(reports.toList())
        val settled = mutableListOf<String>()
        override suspend fun send(memberId: String, crash: PendingCrash) = Unit
        override fun observeAll(): Flow<List<CrashReport>> = reports
        override suspend fun settle(signature: String) {
            settled += signature
        }
    }

    private val context = FeedbackContext("1.0", "14", "Téléphone", FeedbackOrigin.Family)

    private fun feedback(id: String, second: Long) =
        Feedback(id, Feedback.Kind.Idea, "Texte $id", "m-$id", "Prénom", context, Instant.ofEpochSecond(second))

    private fun crash(id: String, signature: String) =
        CrashReport(id, "m", "1.0", 1, "14", "Téléphone", "Home", "trace", signature, Instant.EPOCH)

    @Test
    fun `every family's requests in one list, newest first, each answer going back to its family`() = runTest {
        val un = Feedbacks(feedback("a", 10), feedback("c", 30))
        val deux = Feedbacks(feedback("b", 20))
        val all = AllFamiliesFeedback(un) { listOf(un, deux) }
        assertEquals(listOf("c", "b", "a"), all.observeAll().first().map { it.id })
        all.setStatus("b", Feedback.Status.Done, null)
        all.delete("a", null)
        assertEquals(listOf("b"), deux.answered)
        assertEquals(listOf("a"), un.deleted)
    }

    @Test
    fun `a family that cannot be read leaves the others on screen`() = runTest {
        val un = Feedbacks(feedback("a", 10))
        val all = AllFamiliesFeedback(un) { listOf(un, Broken()) }
        assertEquals(listOf("a"), all.observeAll().first().map { it.id })
    }

    @Test
    fun `with one family only, the open family as before`() = runTest {
        val un = Feedbacks(feedback("a", 10))
        val all = AllFamiliesFeedback(un) { emptyList() }
        assertEquals(listOf("a"), all.observeAll().first().map { it.id })
    }

    @Test
    fun `every family's crashes, and settling a kind settles it everywhere`() = runTest {
        val un = Crashes(crash("1", "s1"))
        val deux = Crashes(crash("2", "s1"), crash("3", "s2"))
        val all = AllFamiliesCrashes(un) { listOf(un, deux) }
        assertEquals(listOf("1", "2", "3"), all.observeAll().first().map { it.id })
        all.settle("s1")
        assertEquals(listOf("s1"), un.settled)
        assertEquals(listOf("s1"), deux.settled)
    }
}
