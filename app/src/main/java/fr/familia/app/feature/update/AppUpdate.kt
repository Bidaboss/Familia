package fr.familia.app.feature.update

import fr.familia.app.core.data.AppConfig
import fr.familia.app.core.whatsnew.WhatsNew
import fr.familia.app.core.whatsnew.WhatsNewRelease
import fr.familia.app.core.whatsnew.WhatsNewTarget
import java.net.URI

/**
 * A newer version than the one installed, and where to download it: [downloadUrl] is the Drive
 * folder (first install and fallback), [apk] the file the app can download and install itself.
 * [versionCode] names the downloaded file and the silent install (0 when unknown).
 */
data class AppUpdate(val versionName: String, val downloadUrl: String, val apk: ApkFile? = null, val versionCode: Long = 0L)

/**
 * The APK as described in config/app; checked before it is installed. [storagePath] is its place in
 * Firebase Storage (releases/familia-<versionCode>.apk, mise à jour sans Drive, CADRAGE-1): the app
 * downloads it from there with the member's sign-in. Without it (a version published before),
 * [driveFileId] is the file of the Drive folder, as before.
 */
data class ApkFile(val driveFileId: String?, val size: Long, val sha256: String, val storagePath: String? = null) {
    /** Direct download of the Drive file shared « à tous ceux qui ont le lien », or null. */
    val driveUrl: String? get() = driveFileId?.let { "https://drive.usercontent.google.com/download?id=$it&export=download&confirm=t" }
}

/** Up to 200 MB: far above Familia, low enough to refuse a wrong value. */
private const val MAX_APK_SIZE = 200L * 1024 * 1024

/** The APK described by [config], or null when a field is missing or looks wrong. */
fun apkFile(config: AppConfig): ApkFile? {
    val path = config.apkStoragePath?.trim()?.takeIf { it.matches(Regex("releases/familia-[0-9]{1,7}[.]apk")) }
    val id = config.apkFileId?.trim()?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{10,200}")) }
    if (path == null && id == null) return null
    val size = config.apkSize?.takeIf { it in 1..MAX_APK_SIZE } ?: return null
    val sha = config.apkSha256?.trim()?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: return null
    return ApkFile(id, size, sha, path)
}

/**
 * The update to offer, or null. [downloadUrl] is the Drive folder fixed in the app. Only an HTTPS
 * link is ever opened: the APK itself is checked by Android, which refuses an update not signed
 * with the same key as the installed app.
 */
fun availableUpdate(config: AppConfig, installedVersionCode: Int, downloadUrl: String): AppUpdate? {
    val latest = config.latestVersionCode ?: return null
    if (latest <= installedVersionCode) return null
    val url = downloadUrl.trim().takeIf(::isHttpsUrl) ?: return null
    return AppUpdate(config.latestVersionName?.trim()?.takeIf { it.isNotEmpty() } ?: latest.toString(), url, apkFile(config), latest.toLong())
}

/**
 * True when this version can no longer work (maquette mise-a-jour v2, D): config/app names a
 * minimum above the installed version. Without a minimum, never.
 */
fun updateRequired(config: AppConfig?, installedVersionCode: Int): Boolean {
    val min = config?.minVersionCode ?: return false
    return installedVersionCode < min
}

internal fun isHttpsUrl(value: String): Boolean = try {
    val uri = URI(value)
    uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
} catch (e: Exception) {
    false
}

/**
 * What « Voir ce qui change » unfolds in the pop-up (maquette mise-a-jour v2, A bis): one line per
 * new feature of the versions after the installed one, up to [latestVersionCode], with the emoji of
 * its card. The corrections are never listed for the family (AUDIT-10): [fixes] only says there
 * are some, for the line « Des corrections pour que tout marche mieux. »
 */
data class UpdateChanges(val lines: List<UpdateChangeLine>, val fixes: Boolean) {
    val isEmpty: Boolean get() = lines.isEmpty()
}

data class UpdateChangeLine(val emoji: String, val text: String)

/** At most this many lines in the pop-up; it stays a pop-up. */
private const val MAX_CHANGE_LINES = 5

fun updateChanges(
    releases: List<WhatsNewRelease>,
    installedVersionCode: Long,
    latestVersionCode: Long?,
    child: Boolean,
): UpdateChanges {
    val latest = latestVersionCode ?: return UpdateChanges(emptyList(), fixes = false)
    val cards = releases
        .filter { it.versionCode in (installedVersionCode + 1)..latest }
        .sortedByDescending { it.versionCode }
        .flatMap { it.cards }
    val lines = cards
        .filter { !it.fixes && WhatsNew.concerns(it, child) }
        .take(MAX_CHANGE_LINES)
        .map { card -> UpdateChangeLine(card.target?.emoji ?: WhatsNewTarget.DEFAULT_EMOJI, card.bodyFor(child)) }
    return UpdateChanges(lines, fixes = cards.any { it.fixes })
}
