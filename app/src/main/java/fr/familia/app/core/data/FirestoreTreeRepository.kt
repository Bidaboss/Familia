package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.firestore.FirebaseFirestore
import fr.familia.app.core.model.FamilyTree
import fr.familia.app.core.model.ChallengeMeasure
import fr.familia.app.core.model.MonthChallenge
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.YearMonth

/** familyTree/current and challenges/{AAAA-MM}. See docs/data-model.md. */
class FirestoreTreeRepository(private val db: FamilyRoot) : TreeRepository {

    override fun observeTree(): Flow<FamilyTree> = callbackFlow {
        val registration = db.collection("familyTree").document("current").meteredListener("FirestoreTreeRepository:17") { snapshot, _ ->
            trySend(
                FamilyTree(
                    leaves = snapshot?.getLong("leaves")?.toInt() ?: 0,
                    bloomedMonths = (snapshot?.get("bloomedMonths") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                ),
            )
        }
        awaitClose { registration.remove() }
    }

    override fun observeChallenge(month: YearMonth): Flow<MonthChallenge?> = callbackFlow {
        val registration = db.collection("challenges").document(month.toString()).meteredListener("FirestoreTreeRepository:29") { snapshot, _ ->
            if (snapshot == null) {
                trySend(null)
                return@meteredListener
            }
            val title = snapshot.getString("title")
            val target = snapshot.getLong("target")?.toInt()
            trySend(
                if (title == null || target == null) {
                    null
                } else {
                    MonthChallenge(
                        month = month,
                        title = title,
                        emoji = snapshot.getString("emoji").orEmpty(),
                        target = target,
                        progress = snapshot.getLong("progress")?.toInt() ?: 0,
                        achieved = snapshot.get("achievedAt") != null,
                        choiceId = snapshot.getString("choiceId"),
                        hostHouseholdId = snapshot.getString("householdId")?.takeIf { snapshot.getString("measure") == "linked" },
                        measure = ChallengeMeasure.of(snapshot.getString("measure")) ?: ChallengeMeasure.GoodNews,
                    )
                },
            )
        }
        awaitClose { registration.remove() }
    }
}
