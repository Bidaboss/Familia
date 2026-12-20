package fr.familia.app.core.family

import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.CrashRepository
import fr.familia.app.core.data.FeedbackRepository
import fr.familia.app.core.model.CrashReport
import fr.familia.app.core.model.Feedback
import fr.familia.app.core.model.FeedbackContext
import fr.familia.app.core.model.Member
import fr.familia.app.core.crash.PendingCrash
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * Plusieurs familles (l'admin, 20/12): « Retours » and « Plantages » of every family in one list,
 * without changing family. Only the admin principal lists the families; for anyone else, or with
 * one family, everything goes to the open family's repository ([open]), as before.
 */
@OptIn(ExperimentalCoroutinesApi::class)
private fun <R, T> everyFamily(
    families: suspend () -> List<R>,
    open: R,
    read: (R) -> Flow<List<T>>,
): Flow<List<Pair<R, List<T>>>> =
    flow { emit(families()) }.flatMapLatest { repositories ->
        if (repositories.size <= 1) {
            read(open).map { listOf(open to it) }
        } else {
            // One family that cannot be read leaves the others on screen.
            combine(repositories.map { repo -> read(repo).catch { emit(emptyList()) }.map { repo to it } }) { it.toList() }
        }
    }

/** « Retours » of every family; an answer or a removal goes to the family the request came from. */
class AllFamiliesFeedback(
    private val open: FeedbackRepository,
    /** Each family's repository, the open one included; empty: the open family alone. */
    private val families: suspend () -> List<FeedbackRepository>,
) : FeedbackRepository {

    private val home = ConcurrentHashMap<String, FeedbackRepository>()

    override suspend fun send(kind: Feedback.Kind, text: String, me: Member, context: FeedbackContext, screenshot: ByteArray?) =
        open.send(kind, text, me, context, screenshot)

    override fun observeAll(): Flow<List<Feedback>> =
        everyFamily(families, open) { it.observeAll() }
            .onEach { lists -> lists.forEach { (repo, items) -> items.forEach { home[it.id] = repo } } }
            .map { lists -> lists.flatMap { it.second }.sortedByDescending { it.createdAt ?: Instant.MIN } }

    override fun observeMine(memberId: String): Flow<List<Feedback>> = open.observeMine(memberId)

    override suspend fun setStatus(id: String, status: Feedback.Status, note: String?) =
        (home[id] ?: open).setStatus(id, status, note)

    override suspend fun delete(id: String, screenshot: String?) = (home[id] ?: open).delete(id, screenshot)
}

/** « Plantages » of every family; « Marquer comme réglé » settles that kind in every family. */
class AllFamiliesCrashes(
    private val open: CrashRepository,
    /** Each family's repository, the open one included; empty: the open family alone. */
    private val families: suspend () -> List<CrashRepository>,
) : CrashRepository {

    private val all = ConcurrentHashMap.newKeySet<CrashRepository>()

    override suspend fun send(memberId: String, crash: PendingCrash) = open.send(memberId, crash)

    override fun observeAll(): Flow<List<CrashReport>> =
        everyFamily(families, open) { it.observeAll() }
            .onEach { lists -> lists.forEach { (repo, _) -> all.add(repo) } }
            .map { lists -> lists.flatMap { it.second } }

    override suspend fun settle(signature: String) {
        (all.ifEmpty { setOf(open) }).forEach { it.settle(signature) }
    }
}

/** « Retours » for Administration: every family for the admin principal. */
fun AppContainer.allFamiliesFeedback(): FeedbackRepository? =
    feedbackRepository?.let { open -> AllFamiliesFeedback(open) { allFamilies(this).mapNotNull { it.container.feedbackRepository } } }

/** « Plantages » for Administration: every family for the admin principal. */
fun AppContainer.allFamiliesCrashes(): CrashRepository? =
    crashRepository?.let { open -> AllFamiliesCrashes(open) { allFamilies(this).mapNotNull { it.container.crashRepository } } }
