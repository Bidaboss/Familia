package fr.familia.app.core.data

import fr.familia.app.core.whatsnew.WhatsNewRelease
import kotlinx.coroutines.flow.Flow

/**
 * `config/app`, written by the « APK de publication » workflow once the new APK is in the Drive
 * folder (docs/mise-a-jour.md). Null fields mean the document is missing or incomplete. The folder
 * link is not here: it is fixed in the app (BuildConfig.DOWNLOAD_URL). [apkFileId], [apkSize] and
 * [apkSha256] describe the APK itself, so the app can download and check it (PRD, récit 6 quater).
 */
data class AppConfig(
    val latestVersionCode: Long?,
    val latestVersionName: String?,
    val apkFileId: String? = null,
    /** releases/familia-<versionCode>.apk in Firebase Storage (CADRAGE-1); preferred to the Drive. */
    val apkStoragePath: String? = null,
    val apkSize: Long? = null,
    val apkSha256: String? = null,
    /** « Quoi de neuf ? » of every version (config/app.whatsNew, written by the workflow). */
    val whatsNew: List<WhatsNewRelease> = emptyList(),
    /** The order of « À découvrir » chosen by the admin principal (config/app.discoverOrder, AVIS-19). */
    val discoverOrder: List<String> = emptyList(),
    /** The souvenirs of « Il y a N ans » the admin principal took away for everyone (récit 36). */
    val memoriesHidden: List<String> = emptyList(),
    /**
     * The oldest version that still works (maquette mise-a-jour v2, D): written only when the admin
     * ticks « Mise à jour obligatoire » in « APK de publication ». Absent, nobody is ever blocked.
     */
    val minVersionCode: Long? = null,
    val minVersionName: String? = null,
    /** What a shake of the Accueil plays, chosen by the admin principal (récit 159 ter); null: the default. */
    val shakeShow: String? = null,
)

interface AppConfigRepository {
    /** Read each time the app comes on screen, then kept up to date. */
    fun observeAppConfig(): Flow<AppConfig>

    /**
     * Reads the document from the server, never from the cache, for the "Vérifier les mises à
     * jour" button. Throws [AppConfigOfflineException] when the server cannot be reached.
     */
    suspend fun fetchAppConfig(): AppConfig

    /** The admin principal sets the order of « À découvrir » (the module keys; the rules check it). */
    suspend fun setDiscoverOrder(keys: List<String>)

    /** The admin principal takes a souvenir of « Il y a N ans » away for everyone (the rules check it). */
    suspend fun hideMemory(key: String) = Unit

    /** The admin principal chooses what a shake of the Accueil plays (the rules check the key). */
    suspend fun setShakeShow(key: String) = Unit
}

class AppConfigOfflineException(cause: Throwable? = null) : Exception(cause)
