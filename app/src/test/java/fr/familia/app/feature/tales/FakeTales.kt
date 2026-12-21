package fr.familia.app.feature.tales

import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** A story for the tests, fictional texts only. */
fun tale(
    id: String = "t1",
    count: Int = 4,
    last: String = "Alors le facteur a sorti une boussole.",
    revealed: Boolean = false,
    startedAt: Instant = Instant.parse("2026-12-20T09:00:00Z"),
    revealAt: Instant = Instant.parse("2026-12-27T08:00:00Z"),
) = Tale(id, revealed, count, last, startedAt, revealAt)

/** In memory: [latest] and [mine] can be changed by a test; [next] is what the function answers. */
class FakeTales(
    val latest: MutableStateFlow<List<Tale>> = MutableStateFlow(emptyList()),
    val mine: MutableStateFlow<TaleMine?> = MutableStateFlow(null),
) : TaleRepository {
    var next: TaleResult = TaleResult.Done("t1")
    var fails = false
    val calls = mutableListOf<String>()

    override fun observeLatest(count: Int): Flow<List<Tale>> = latest.map { it.take(count) }

    override fun observeSouvenirs(since: Instant): Flow<List<Tale>> =
        latest.map { list -> list.filter { it.souvenirAt?.isBefore(since) == false }.sortedByDescending { it.souvenirAt } }

    override fun observeTale(id: String): Flow<Tale?> = latest.map { list -> list.firstOrNull { it.id == id } }

    override fun observeMine(taleId: String, memberId: String): Flow<TaleMine?> = mine

    private fun answer(call: String): TaleResult {
        calls += call
        if (fails) error("offline")
        return next
    }

    override suspend fun start(text: String) = answer("start:$text")

    override suspend fun write(taleId: String, text: String, seen: Int, forId: String?) = answer("write:$taleId:$text:$seen:$forId")

    override suspend fun writeEnd(taleId: String, text: String, forId: String?) = answer("writeEnd:$taleId:$text:$forId")

    override suspend fun vote(taleId: String, key: String, forId: String?) = answer("vote:$taleId:$key:$forId")

    override suspend fun skipToEnd(taleId: String) = answer("skipToEnd:$taleId")

    override suspend fun skip(taleId: String) = answer("skip:$taleId")

    override suspend fun bringBack(taleId: String) = answer("bringBack:$taleId")

    override suspend fun hide(taleId: String, index: Int) = answer("hide:$taleId:$index")
}
