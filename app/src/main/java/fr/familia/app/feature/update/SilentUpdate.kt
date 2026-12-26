package fr.familia.app.feature.update

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import fr.familia.app.BuildConfig
import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.feature.trips.trace.DayTraceService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Mise à jour silencieuse (CADRAGE-1, 20/12): on Android 12 and later, once the permission « Installer
 * des applis inconnues » is given, a new version downloads by itself on Wi-Fi (on mobile data after 3
 * days without Wi-Fi) while the app is open,
 * then installs without any question [INSTALL_DELAY_MINUTES] minutes after the member left the app.
 * Coming back before cancels it, so a photo being chosen or a form being filled is never cut.
 * If Android still asks or refuses, the version is noted and offered on screen as before.
 */
object SilentUpdate {

    /** Long enough to choose a photo or take a picture in another app and come back. */
    const val INSTALL_DELAY_MINUTES = 5L

    private const val WORK_NAME = "silent-update"
    private const val PREFS = "familia"
    private const val REFUSED_KEY = "silentUpdateRefused"
    private const val SEEN_VERSION_KEY = "silentUpdateSeenVersion"
    private const val SEEN_AT_KEY = "silentUpdateSeenAt"
    private const val INSTALLED_FROM_KEY = "silentUpdateInstalledFrom"

    /** Without Wi-Fi for 3 days, the silent download goes over mobile data too. */
    const val MOBILE_DATA_AFTER_MS = 3L * 24 * 60 * 60 * 1000
    internal const val KEY_FILE = "file"
    internal const val KEY_VERSION_CODE = "versionCode"

    private val refused = MutableStateFlow<Long?>(null)
    private var refusedLoaded = false

    /** The version Android refused to install silently on this phone, or null. */
    fun refusedVersion(context: Context): StateFlow<Long?> {
        if (!refusedLoaded) {
            refusedLoaded = true
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            refused.value = prefs.getLong(REFUSED_KEY, 0L).takeIf { it > 0L }
        }
        return refused.asStateFlow()
    }

    /** Android asked for a confirmation, or refused, for [versionCode]: offered on screen instead. */
    internal fun noteRefused(context: Context, versionCode: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putLong(REFUSED_KEY, versionCode)
            // Not installed: a later update by hand must not be announced as a silent one.
            remove(INSTALLED_FROM_KEY)
        }
        refusedLoaded = true
        refused.value = versionCode
    }

    /** True when [update] goes the silent way on this phone. */
    fun applies(context: Context, update: AppUpdate?, refusedVersion: Long?): Boolean =
        update?.apk != null && update.versionCode > 0L &&
            refusedVersion != update.versionCode &&
            ApkInstaller.canInstallSilently(context)

    /** Where the APK of [versionCode] is kept until it is installed. */
    fun fileFor(context: Context, versionCode: Long): File = File(context.cacheDir, "updates/familia-$versionCode.apk")

    /** Deletes the APKs of versions already installed (or older): they would only take room. */
    fun cleanUp(context: Context) = cleanUpDir(File(context.cacheDir, "updates"), BuildConfig.VERSION_CODE.toLong())

    internal fun cleanUpDir(dir: File, installedVersionCode: Long) {
        dir.listFiles()?.forEach { file ->
            val code = Regex("familia-([0-9]+)[.]apk").matchEntire(file.name)?.groupValues?.get(1)?.toLongOrNull()
            if (code == null || code <= installedVersionCode) file.delete()
        }
    }

    /** True on a network that costs nothing by the megabyte (Wi-Fi, mostly): the APK is about 35 MB. */
    fun onFreeNetwork(context: Context): Boolean = network(context).let { (online, free) -> online && free }

    /** (online, free) of the network in use. */
    private fun network(context: Context): Pair<Boolean, Boolean> {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false to false
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false to false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) to
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /**
     * True when the silent download of [versionCode] may start now: on Wi-Fi, or on mobile data once
     * the version has waited [MOBILE_DATA_AFTER_MS] without Wi-Fi (the admin, 20/12: a phone never on
     * Wi-Fi still updates by itself). The first time a version is seen on this phone is noted here.
     */
    fun mayDownload(context: Context, versionCode: Long, now: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(SEEN_VERSION_KEY, 0L) != versionCode) {
            prefs.edit {
                putLong(SEEN_VERSION_KEY, versionCode)
                putLong(SEEN_AT_KEY, now)
            }
        }
        val (online, free) = network(context)
        return downloadAllowed(online, free, prefs.getLong(SEEN_AT_KEY, now), now)
    }

    internal fun downloadAllowed(online: Boolean, free: Boolean, firstSeenAt: Long, now: Long): Boolean =
        online && (free || now - firstSeenAt >= MOBILE_DATA_AFTER_MS)

    /** The member left the app: the downloaded [file] installs after the delay, unless they come back. */
    fun scheduleInstall(context: Context, file: File, versionCode: Long) {
        val request = OneTimeWorkRequestBuilder<SilentInstallWorker>()
            .setInitialDelay(INSTALL_DELAY_MINUTES, TimeUnit.MINUTES)
            .setInputData(workDataOf(KEY_FILE to file.absolutePath, KEY_VERSION_CODE to versionCode))
            .build()
        // Without WorkManager (screen tests), nothing to schedule.
        runCatching { WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request) }
    }

    /** Noted just before a silent install: the next start says « Familia a été mise à jour » (REG-101). */
    internal fun noteInstalling(context: Context, fromVersionCode: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putLong(INSTALLED_FROM_KEY, fromVersionCode) }
    }

    /**
     * True once, at the first start after a silent install: the app restarted by itself, the member
     * is told why. A refused install (same version still here) says nothing.
     */
    fun justUpdated(context: Context, installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong()): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val from = prefs.getLong(INSTALLED_FROM_KEY, 0L)
        if (from == 0L) return false
        if (!updatedSince(from, installedVersionCode)) return false
        prefs.edit { remove(INSTALLED_FROM_KEY) }
        return true
    }

    internal fun updatedSince(from: Long, installed: Long): Boolean = from > 0L && installed > from

    /** The member is back in the app: nothing installs under their fingers. */
    fun cancelInstall(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
    }
}

/** True when [file] is exactly the announced APK (size and SHA-256), so it need not be downloaded again. */
internal fun apkMatches(file: File, apk: ApkFile): Boolean {
    if (!file.isFile || file.length() != apk.size) return false
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) } == apk.sha256
}

/**
 * Installs the downloaded APK while the app is in the background. Waits (retries later) while
 * something else of Familia is running: a photo or a video being sent, a day trace being recorded,
 * a form being filled.
 */
class SilentInstallWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val path = inputData.getString(SilentUpdate.KEY_FILE) ?: return Result.success()
        val versionCode = inputData.getLong(SilentUpdate.KEY_VERSION_CODE, 0L)
        val file = File(path)
        if (versionCode <= BuildConfig.VERSION_CODE || !file.isFile) {
            file.delete()
            return Result.success()
        }
        if (!ApkInstaller.canInstallSilently(applicationContext)) return Result.success()
        if (busy()) return Result.retry()
        return try {
            SilentUpdate.noteInstalling(applicationContext, BuildConfig.VERSION_CODE.toLong())
            withContext(Dispatchers.IO) { ApkInstaller.install(applicationContext, file, silent = true, versionCode = versionCode) }
            Result.success()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            UpdateReports.installRefused(applicationContext, UpdateRefusal.of(e), versionCode, silent = true)
            SilentUpdate.noteRefused(applicationContext, versionCode)
            Result.success()
        }
    }

    /**
     * Another work of Familia running (gazette, good news, videos), the day trace on, or a form left
     * with something typed in it (REG-101: the update would restart the app and lose it).
     */
    private suspend fun busy(): Boolean {
        val others = withContext(Dispatchers.IO) {
            runCatching {
                val running: List<WorkInfo> = WorkManager.getInstance(applicationContext)
                    .getWorkInfos(WorkQuery.fromStates(WorkInfo.State.RUNNING))
                    .get()
                running.any { info -> info.id != id }
            }.getOrDefault(false)
        }
        return others || traceRecording() || UnsavedWork.active(applicationContext)
    }

    private fun traceRecording(): Boolean {
        val manager = applicationContext.getSystemService(ActivityManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        return manager.getRunningServices(Int.MAX_VALUE).any { it.service.className == DayTraceService::class.java.name }
    }
}
