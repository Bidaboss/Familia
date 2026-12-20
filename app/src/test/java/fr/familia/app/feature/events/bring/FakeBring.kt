package fr.familia.app.feature.events.bring

import fr.familia.app.core.data.BringRepository
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.BringList
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** « À apporter » in memory, like Firestore offline: the cache changes at once. Fictional data only. */
class FakeBring(initial: List<BringItem> = emptyList(), private val failWith: Exception? = null) : BringRepository {
    val items = MutableStateFlow(initial)
    val lists = MutableStateFlow<List<BringList>>(emptyList())
    private var next = 0
    override fun observe(eventId: String): Flow<List<BringItem>> = items
    override suspend fun add(eventId: String, label: String, authorId: String, authorName: String, take: Boolean, recipeId: String?, many: Boolean) {
        failWith?.let { throw it }
        items.value = items.value + BringItem(
            "n${next++}", label, authorId,
            if (take && !many) authorId else null, if (take && !many) authorName else null, recipeId,
            many = many, takerIds = if (many && take) listOf(authorId) else emptyList(),
        )
    }
    override suspend fun take(eventId: String, itemId: String, memberId: String, firstName: String) =
        change(itemId) { it.copy(takerId = memberId, takerName = firstName) }
    override suspend fun release(eventId: String, itemId: String) = change(itemId) { it.copy(takerId = null, takerName = null) }
    override suspend fun join(eventId: String, itemId: String, memberId: String) = change(itemId) { it.copy(takerIds = it.takerIds + memberId) }
    override suspend fun leave(eventId: String, itemId: String, memberId: String) = change(itemId) { it.copy(takerIds = it.takerIds - memberId) }
    override suspend fun delete(eventId: String, itemId: String) {
        failWith?.let { throw it }
        items.value = items.value.filter { it.id != itemId }
    }
    val outs = MutableStateFlow<Set<String>>(emptySet())
    override fun observeOut(eventId: String): Flow<Set<String>> = outs
    override suspend fun setOut(eventId: String, memberId: String, saidBy: String, out: Boolean) {
        failWith?.let { throw it }
        outs.value = if (out) outs.value + memberId else outs.value - memberId
    }
    override fun observeLists(from: LocalDate): Flow<List<BringList>> = lists.map { all -> all.filter { !it.date.isBefore(from) } }
    private fun change(id: String, block: (BringItem) -> BringItem) {
        failWith?.let { throw it }
        items.value = items.value.map { if (it.id == id) block(it) else it }
    }
}
