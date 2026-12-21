package fr.familia.app.core.data

import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleResult
import kotlinx.coroutines.flow.Flow

/**
 * « L'histoire sans fin » (récits 158, 158 bis, 158 ter). The phone reads `tales/{id}` and its own
 * `tales/{id}/mine/{memberId}`; every action goes through the function « tale », so the hidden
 * sentences never reach it. See docs/data-model.md.
 */
interface TaleRepository {
    /** The latest stories (the one being written and the revealed ones), newest first, live. */
    fun observeLatest(count: Int): Flow<List<Tale>>

    /** One story; null once gone (a story of a single sentence at its date). */
    fun observeTale(id: String): Flow<Tale?>

    /** The stories put back in the gazette since [since] (« Remettre dans la gazette », X), newest first. */
    fun observeSouvenirs(since: java.time.Instant): Flow<List<Tale>>

    /** What [memberId] reads of their own part in [taleId]; null before they took part, or when unreadable. */
    fun observeMine(taleId: String, memberId: String): Flow<TaleMine?>

    /** « Commencer l'histoire »: the first sentence. */
    suspend fun start(text: String): TaleResult

    /** « Envoyer ma phrase » after the sentence number [seen] shown; [forId]: a child I write for. */
    suspend fun write(taleId: String, text: String, seen: Int, forId: String?): TaleResult

    /** « Envoyer ma fin » (or « Modifier ma fin »); [forId]: a child I write for. */
    suspend fun writeEnd(taleId: String, text: String, forId: String?): TaleResult

    /** « Voter pour cette fin » (or « Changer mon vote »): the [key] of an end; [forId]: a child I vote for. */
    suspend fun vote(taleId: String, key: String, forId: String?): TaleResult

    /** « Passer à la fin »: the admin principal alone, from 2 sentences; the ends are written at once. */
    suspend fun skipToEnd(taleId: String): TaleResult

    /** « Pas cette fois » of Ma journée. */
    suspend fun skip(taleId: String): TaleResult

    /** « Remettre dans la gazette » (158 bis). */
    suspend fun bringBack(taleId: String): TaleResult

    /** The admin principal hides the sentence [index] of a revealed story. */
    suspend fun hide(taleId: String, index: Int): TaleResult
}

/** The answer of the function « tale » as a [TaleResult]. Pure, tested on the JVM. */
fun taleResultOf(data: Map<String, Any?>?): TaleResult {
    if (data?.get("ok") == true) return TaleResult.Done(data["taleId"] as? String ?: "")
    return when (val reason = data?.get("reason") as? String) {
        "moved" -> TaleResult.Moved((data["count"] as? Number)?.toInt() ?: 0, data["last"] as? String ?: "")
        "wait" -> TaleResult.Wait((data["missing"] as? Number)?.toInt() ?: Tale.WAIT)
        else -> TaleResult.Refused(reason ?: "unknown")
    }
}
