package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import fr.familia.app.core.whatsnew.WhatsNew
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreAppConfigRepository(private val db: FamilyRoot) : AppConfigRepository {

    override fun observeAppConfig(): Flow<AppConfig> = callbackFlow {
        val registration = db.collection("config").document("app").meteredListener("FirestoreAppConfigRepository:20") { snapshot, error ->
            if (error != null) {
                close(error)
            } else {
                trySend(toConfig(snapshot))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun fetchAppConfig(): AppConfig = try {
        toConfig(db.collection("config").document("app").get(Source.SERVER).metered("FirestoreAppConfigRepository:31").await())
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) throw AppConfigOfflineException(e) else throw e
    }

    override suspend fun setDiscoverOrder(keys: List<String>) {
        db.collection("config").document("app").set(mapOf("discoverOrder" to keys), SetOptions.merge()).await()
    }

    override suspend fun hideMemory(key: String) {
        db.collection("config").document("app").set(mapOf("memoriesHidden" to FieldValue.arrayUnion(key)), SetOptions.merge()).await()
    }

    override suspend fun setShakeShow(key: String) {
        db.collection("config").document("app").set(mapOf("shakeShow" to key), SetOptions.merge()).await()
    }

    private fun toConfig(snapshot: DocumentSnapshot?) = AppConfig(
        latestVersionCode = snapshot?.getLong("latestVersionCode"),
        latestVersionName = snapshot?.getString("latestVersionName"),
        apkFileId = snapshot?.getString("apkFileId"),
        apkStoragePath = snapshot?.getString("apkStoragePath"),
        apkSize = snapshot?.getLong("apkSize"),
        apkSha256 = snapshot?.getString("apkSha256"),
        whatsNew = WhatsNew.parse(snapshot?.get("whatsNew")),
        discoverOrder = (snapshot?.get("discoverOrder") as? List<*>).orEmpty().filterIsInstance<String>(),
        memoriesHidden = (snapshot?.get("memoriesHidden") as? List<*>).orEmpty().filterIsInstance<String>(),
        minVersionCode = snapshot?.getLong("minVersionCode"),
        minVersionName = snapshot?.getString("minVersionName"),
        shakeShow = snapshot?.getString("shakeShow"),
    )
}
