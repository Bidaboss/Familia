package fr.familia.app.feature.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Installs a downloaded APK over the app with PackageInstaller (PRD, récit 6 quater). From Android 12
 * the app updates itself without asking (mise à jour silencieuse, CADRAGE-1 du 20/12): it declares
 * UPDATE_PACKAGES_WITHOUT_USER_ACTION and says no confirmation is needed. Android may still ask
 * (Android 11 and below, or a condition it does not meet): then its confirmation opens, as before.
 * Some phones (Xiaomi, 30/12) refuse the session itself when it says so, before any question: see
 * [refusesSilent].
 * Android always refuses an APK that is not signed with the key of the installed app.
 */
object ApkInstaller {

    /** True when the member already allowed Familia to install apps (asked once, in the settings). */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /**
     * True when this phone can update Familia without any question: Android 12 or later, the
     * permission « Installer des applis inconnues » already given, and no refusal of its maker.
     */
    fun canInstallSilently(context: Context): Boolean =
        silentPossible(Build.VERSION.SDK_INT) && canInstall(context) && !refusesSilent(context)

    /**
     * True when the maker of this phone refused an install « without user action »
     * ([UpdateRefusal.byMaker]). It would refuse every version, also when the member asks: the
     * sessions then ask for Android's question. Forgotten when the system of the phone is updated.
     */
    internal fun refusesSilent(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(REFUSES_SILENT_KEY, null) == Build.FINGERPRINT

    internal fun noteRefusesSilent(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(REFUSES_SILENT_KEY, Build.FINGERPRINT) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    internal fun userAction(context: Context): Int =
        if (refusesSilent(context)) PackageInstaller.SessionParams.USER_ACTION_REQUIRED else PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED

    /** Android 12 (API 31) brought the install without user action; below, Android always asks. */
    internal fun silentPossible(sdk: Int): Boolean = sdk >= Build.VERSION_CODES.S

    /** Opens the setting « Installer des applis inconnues » for Familia. */
    fun openInstallSetting(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private val _failed = MutableStateFlow<UpdateRefusal?>(null)

    /** Why Android refused or cancelled the install, or null: the screen says it and offers « Réessayer ». */
    val failed: StateFlow<UpdateRefusal?> = _failed.asStateFlow()

    fun failureShown() {
        _failed.value = null
    }

    /**
     * « Installer autrement »: opens [apk] with the installer of the phone, as a file received from
     * someone. It does not go through a session of the app, and says itself what it refuses. False
     * when the phone cannot open it.
     */
    fun openWithPhoneInstaller(context: Context, apk: File): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }.isSuccess

    /**
     * Streams [apk] into an install session; the result comes back to [InstallResultReceiver]. With
     * [silent] (the app is in the background, nobody asked), a question or a failure from Android is
     * never shown: [SilentUpdate] notes it and the update is offered on screen instead.
     */
    fun install(context: Context, apk: File, silent: Boolean = false, versionCode: Long = 0L) {
        if (!silent) _failed.value = null
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(userAction(context))
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("familia.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
                .putExtra(EXTRA_SILENT, silent)
                .putExtra(EXTRA_VERSION_CODE, versionCode)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, sessionId, intent, flags).intentSender)
        }
    }

    internal fun reportFailure(refusal: UpdateRefusal) {
        _failed.value = refusal
    }

    private const val PREFS = "familia"
    private const val REFUSES_SILENT_KEY = "silentInstallRefusedBySystem"
    internal const val EXTRA_SILENT = "fr.familia.app.update.SILENT"
    internal const val EXTRA_VERSION_CODE = "fr.familia.app.update.VERSION_CODE"
}

/**
 * Receives the install result: asks Android for its confirmation screen, or reports a failure. After
 * a silent attempt, neither: the version is noted so the app offers it on screen next time.
 */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val versionCode = intent.getLongExtra(ApkInstaller.EXTRA_VERSION_CODE, 0L)
        val silent = intent.getBooleanExtra(ApkInstaller.EXTRA_SILENT, false)
        val refusal = UpdateRefusal.of(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        // A question of Android is not a refusal: nothing to report.
        if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            UpdateReports.installRefused(context, refusal, versionCode, silent)
        }
        if (refusal.byMaker) ApkInstaller.noteRefusesSilent(context)
        if (silent) {
            if (status != PackageInstaller.STATUS_SUCCESS) SilentUpdate.noteRefused(context, versionCode)
            return
        }
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return ApkInstaller.reportFailure(refusal)
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { ApkInstaller.reportFailure(refusal) }
            }
            // On success Android restarts nothing: the new version opens next time, with « C'est à jour ».
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> ApkInstaller.reportFailure(refusal)
        }
    }
}
