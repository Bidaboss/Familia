package fr.familia.app.core.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiParticipation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.YearMonth

/** defiList/{id}. See docs/data-model.md, « Les défis du mois ». */
class FirestoreDefiRepository(private val db: FirebaseFirestore) : DefiRepository {

    private val list get() = db.collection("defiList")

    override fun observeList(): Flow<List<DefiItem>> = callbackFlow {
        val registration = list.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(
                snapshot?.documents.orEmpty().mapNotNull { d ->
                    val title = d.getString("title") ?: return@mapNotNull null
                    DefiItem(
                        id = d.id,
                        draft = DefiDraft(
                            emoji = d.getString("emoji").orEmpty(),
                            title = title,
                            sentence = d.getString("sentence").orEmpty(),
                            button = d.getString("button").orEmpty(),
                            color = DefiColor.of(d.getString("color")),
                            participation = DefiParticipation.of(d.getString("participation")),
                        ),
                        rank = d.getLong("rank")?.toInt() ?: 0,
                        proposedMonth = d.getString("proposedMonth")?.let { runCatching { YearMonth.parse(it) }.getOrNull() },
                    )
                },
            )
        }
        awaitClose { registration.remove() }
    }

    private fun fields(draft: DefiDraft): Map<String, Any> = draft.trimmed().let {
        mapOf(
            "emoji" to it.emoji,
            "title" to it.title,
            "sentence" to it.sentence,
            "button" to it.button,
            "color" to it.color.key,
            "participation" to it.participation.key,
        )
    }

    override suspend fun add(draft: DefiDraft, rank: Int) {
        list.document().set(fields(draft) + mapOf("rank" to rank, "proposedMonth" to null, "createdAt" to FieldValue.serverTimestamp())).await()
    }

    override suspend fun update(id: String, draft: DefiDraft) {
        list.document(id).update(fields(draft) + mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
    }

    override suspend fun delete(id: String) {
        list.document(id).delete().await()
    }

    override suspend fun setRanks(ranks: Map<String, Int>) {
        if (ranks.isEmpty()) return
        val batch = db.batch()
        ranks.forEach { (id, rank) -> batch.update(list.document(id), mapOf("rank" to rank, "updatedAt" to FieldValue.serverTimestamp())) }
        batch.commit().await()
    }

    override suspend fun putBack(ranks: Map<String, Int>) {
        if (ranks.isEmpty()) return
        val batch = db.batch()
        ranks.forEach { (id, rank) ->
            batch.update(list.document(id), mapOf("rank" to rank, "proposedMonth" to null, "updatedAt" to FieldValue.serverTimestamp()))
        }
        batch.commit().await()
    }
}
