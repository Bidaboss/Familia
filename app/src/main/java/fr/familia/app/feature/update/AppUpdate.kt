package fr.familia.app.feature.update

import fr.familia.app.core.data.AppConfig
import fr.familia.app.core.whatsnew.WhatsNew
import fr.familia.app.core.whatsnew.WhatsNewRelease
import fr.familia.app.core.whatsnew.WhatsNewTarget

/**
 * A newer version than the one installed: [apk] is the file the app downloads and installs itself
 * (Firebase Storage). [versionCode] names the downloaded file and the silent install (0 when unknown).
 */
data class AppUpdate(val versionName: String, val apk: ApkFile? = null, val versionCode: Long = 0L)

/**
 * The APK as described in config/app; checked before it is installed. [storagePath] is its place in
 * Firebase Storage (releases/familia-<versionCode>.apk, mise à jour sans Drive, CADRAGE-1): the app
 * downloads it from there with the member's sign-in.
 */
data class ApkFile(val storagePath: String, val size: Long, val sha256: String)

/** Up to 200 MB: far above Familia, low enough to refuse a wrong value. */
private const val MAX_APK_SIZE = 200L * 1024 * 1024

/** The APK described by [config], or null when a field is missing or looks wrong. */
fun apkFile(config: AppConfig): ApkFile? {
    val path = config.apkStoragePath?.trim()?.takeIf { it.matches(Regex("releases/familia-[0-9]{1,7}[.]apk")) } ?: return null
    val size = config.apkSize?.takeIf { it in 1..MAX_APK_SIZE } ?: return null
    val sha = config.apkSha256?.trim()?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: return null
    return ApkFile(path, size, sha)
}

/**
 * The update to offer, or null. Only the family's app offers one ([familyRelease], BuildConfig.FAMILY_RELEASE,
 * set by « APK de publication »): a test APK or a local build never does. Without the APK details in
 * config/app, nothing is offered either, since there would be nothing to download. Android checks
 * the APK again, and refuses an update not signed with the same key as the installed app.
 */
fun availableUpdate(config: AppConfig, installedVersionCode: Int, familyRelease: Boolean): AppUpdate? {
    if (!familyRelease) return null
    val latest = config.latestVersionCode ?: return null
    if (latest <= installedVersionCode) return null
    val apk = apkFile(config) ?: return null
    return AppUpdate(config.latestVersionName?.trim()?.takeIf { it.isNotEmpty() } ?: latest.toString(), apk, latest.toLong())
}

/**
 * What « Retélécharger Familia » takes (30/12): the latest announced APK, even when it is the version
 * already installed, to put a fresh copy over an app that misbehaves. Null when nothing can be
 * downloaded, or when the announced version is older: Android refuses to go back.
 */
fun redownloadableVersion(config: AppConfig, installedVersionCode: Int, familyRelease: Boolean): AppUpdate? =
    availableUpdate(config, installedVersionCode - 1, familyRelease)

/**
 * True when this version can no longer work (maquette mise-a-jour v2, D): config/app names a
 * minimum above the installed version. Without a minimum, never.
 */
fun updateRequired(config: AppConfig?, installedVersionCode: Int): Boolean {
    val min = config?.minVersionCode ?: return false
    return installedVersionCode < min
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
