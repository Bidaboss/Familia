package fr.familia.app.core.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.model.Member
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * « Partager Familia » (PRD, récit 1 bis bis, rév. 229): only the admin principal sends the whole
 * family the app itself, from the sheet of the avatar and from Administration. Since the Drive is
 * gone (CADRAGE-1, 20/12), the message carries the APK file installed on the admin's phone, not a
 * link: it adds nobody, the admin principal still enters each address. Only the family's app
 * ([familyRelease], BuildConfig.FAMILY_RELEASE) offers it: a test APK must never reach the family.
 */
fun canShareApp(me: Member?, ownerId: String?, familyRelease: Boolean = BuildConfig.FAMILY_RELEASE): Boolean =
    me != null && ownerId != null && me.id == ownerId && familyRelease

/**
 * The message, ready and still editable in the app chosen. [ownerFirstName] is read from the
 * family, never written in the code; without it the message names « l'admin de la famille ».
 */
fun shareAppMessage(context: Context, ownerFirstName: String?): String {
    val owner = ownerOr(ownerFirstName, context.getString(R.string.share_app_owner_unknown))
    return context.getString(R.string.share_app_message, owner)
}

/**
 * A copy of the APK installed on this phone, in the cache folder shares/ (FileProvider « photos »),
 * named Familia.apk, for the other app: the file of the app itself, signed with the family's key.
 * Kept while it matches the installed APK; null if it cannot be copied (no space).
 */
fun installedApkUri(context: Context): Uri? = try {
    val source = File(context.applicationInfo.sourceDir)
    val folder = File(context.cacheDir, "shares").apply { mkdirs() }
    val copy = File(folder, "Familia.apk")
    if (!copy.exists() || copy.length() != source.length() || copy.lastModified() < source.lastModified()) {
        source.inputStream().use { input -> copy.outputStream().use { input.copyTo(it) } }
    }
    FileProvider.getUriForFile(context, "${context.packageName}.photos", copy)
} catch (e: Exception) {
    null
}

/** What the share sheet sends: the APK with [text], or the text alone when there is no file. */
internal fun sendWithApk(text: String, apk: Uri?): Intent = Intent(Intent.ACTION_SEND).apply {
    type = if (apk != null) APK_TYPE else "text/plain"
    putExtra(Intent.EXTRA_TEXT, text)
    if (apk != null) {
        putExtra(Intent.EXTRA_STREAM, apk)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

private const val APK_TYPE = "application/vnd.android.package-archive"

internal fun ownerOr(ownerFirstName: String?, fallback: String): String = ownerFirstName?.trim()?.takeIf { it.isNotEmpty() } ?: fallback

/** The image of « Partager Familia » (récit 141, carte 5): the tree, « La famille a son appli », « Installe Familia ». */
fun inviteShareContent(context: Context): ShareContent = ShareContent(
    title = context.getString(R.string.share_app_card_title),
    lines = emptyList(),
    text = "",
    link = "",
    square = SquareCard(
        tag = "",
        icon = "🌳",
        body = context.getString(R.string.share_app_card_line),
        button = context.getString(R.string.share_app_card_button),
        look = SquareLook.Invite,
    ),
)

/** Opens the Android share sheet, WhatsApp first when it is installed, with the app file and the message. */
fun shareApp(context: Context, ownerFirstName: String?) {
    val send = sendWithApk(shareAppMessage(context, ownerFirstName), installedApkUri(context))
    val chooser = Intent.createChooser(send, context.getString(R.string.share_app_chooser))
    whatsApp(context)?.let { pkg ->
        val first = Intent(send).setPackage(pkg)
        chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(first))
    }
    try {
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        // No app can send it: nothing to open.
    }
}

/** WhatsApp, then WhatsApp Business; declared in the manifest's <queries> to be seen. */
private fun whatsApp(context: Context): String? = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
    try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
