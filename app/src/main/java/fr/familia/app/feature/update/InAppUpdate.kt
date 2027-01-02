package fr.familia.app.feature.update

import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.FamWindow
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamDialogAction
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.R
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import fr.familia.app.core.data.AppConfigOfflineException
import fr.familia.app.core.data.MemberPhotoRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.rememberMemberPhotos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.tasks.await
import com.google.firebase.storage.FirebaseStorage
import java.io.File

/** Where the in-app update stands (PRD, récit 6 quater). */
sealed interface UpdateStep {
    data object Idle : UpdateStep
    /** Familia may not install apps yet: the setting is opened once, then the update goes on. */
    data class AskPermission(val update: AppUpdate) : UpdateStep
    data class Downloading(val progress: Float) : UpdateStep
    /** Downloaded and checked while the member went on in the app: the band « Installer » waits. */
    data class Downloaded(val update: AppUpdate, val file: File) : UpdateStep
    /** The download failed ([refusal] null, or a full phone), or Android refused the install: « Réessayer » is offered. */
    data class Failed(val update: AppUpdate, val refusal: UpdateRefusal? = null) : UpdateStep
    /** « Retélécharger Familia » (30/12), before the download: the question, then the latest version is read. */
    data class Redownload(val state: RedownloadState) : UpdateStep
}

enum class RedownloadState { Confirm, Checking, Offline, Failed }

/**
 * « Mettre à jour » without leaving the app: downloads the APK from Firebase Storage (CADRAGE-1),
 * checks its size and SHA-256, then hands it to Android's installer. After a failure, « Réessayer ».
 */
@Stable
class InAppUpdater internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    /** The download link of a Storage path, with the member's sign-in (rules: releases/, get only). */
    private val storageUrl: suspend (String) -> String = { path ->
        FirebaseStorage.getInstance().reference.child(path).downloadUrl.await().toString()
    },
) {
    var step: UpdateStep by mutableStateOf(UpdateStep.Idle)
        private set

    /**
     * « Continuer dans l'appli » (maquette mise-a-jour v2, C): the dialog is closed, the download goes
     * on in the scope of the app, the ring of my photo shows it, and the band « Installer » ends it.
     */
    var inBackground: Boolean by mutableStateOf(false)
        private set

    /**
     * Mise à jour silencieuse (CADRAGE-1, 20/12): the download was started by the app itself, on
     * Wi-Fi, and nothing of it shows (no ring, no band); it installs once the member left the app.
     */
    var silent: Boolean by mutableStateOf(false)
        private set

    /**
     * « Retélécharger Familia » (30/12): the version taken again may be the one installed, so the
     * dialogs do not speak of a new version.
     */
    var redownloading: Boolean by mutableStateOf(false)
        private set

    /** What the question of « Retélécharger Familia » covered: given back when it is refused. */
    private var beforeRedownload: UpdateStep = UpdateStep.Idle

    /** Last handed to Android, whose answer comes later: a version taken again is no offered update. */
    private var handedOver: AppUpdate? = null

    /** « Retélécharger Familia » of my account: asks first, nothing is downloaded yet. */
    fun askRedownload() {
        // Already on its way: the dialog of the download shows again.
        if (step is UpdateStep.Downloading) {
            inBackground = false
            silent = false
            return
        }
        beforeRedownload = step as? UpdateStep.Downloaded ?: UpdateStep.Idle
        step = UpdateStep.Redownload(RedownloadState.Confirm)
    }

    /** The question is refused, or the wait for the latest version is given up. */
    internal fun leaveRedownload() {
        step = beforeRedownload
    }

    /**
     * Yes: reads the latest version on the server ([latest], null when there is none to take), forgets
     * the file kept on the phone and downloads it anew, then installs it over the app.
     */
    internal fun redownload(latest: suspend () -> AppUpdate?) {
        val checking = UpdateStep.Redownload(RedownloadState.Checking)
        step = checking
        scope.launch {
            var failure = RedownloadState.Failed
            val update = try {
                withTimeout(LATEST_TIMEOUT_MS) { latest() }
            } catch (e: TimeoutCancellationException) {
                failure = RedownloadState.Offline
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppConfigOfflineException) {
                failure = RedownloadState.Offline
                null
            } catch (e: Exception) {
                null
            }
            // Given up meanwhile.
            if (step !== checking) return@launch
            if (update == null) {
                step = UpdateStep.Redownload(failure)
                return@launch
            }
            withContext(Dispatchers.IO) { SilentUpdate.fileFor(context, update.versionCode).delete() }
            if (step !== checking) return@launch
            step = UpdateStep.Idle
            start(update, again = true)
        }
    }

    fun start(update: AppUpdate) = start(update, again = false)

    private fun start(update: AppUpdate, again: Boolean) {
        when (step) {
            // Already on its way: « Mettre à jour » shows the dialog again.
            is UpdateStep.Downloading -> {
                inBackground = false
                silent = false
                return
            }
            is UpdateStep.Downloaded -> return installDownloaded()
            else -> Unit
        }
        inBackground = false
        silent = false
        redownloading = again
        val apk = update.apk ?: return
        if (!ApkInstaller.canInstall(context)) {
            step = UpdateStep.AskPermission(update)
            return
        }
        download(update, apk)
    }

    /**
     * Mise à jour silencieuse: downloads [update] in the background (Wi-Fi, or mobile data after 3 days), without
     * any dialog. Already downloaded and intact, it is kept. A failure stays silent: the next opening
     * tries again.
     */
    fun prepareSilently(update: AppUpdate) {
        val apk = update.apk ?: return
        if (step != UpdateStep.Idle) return
        if (!SilentUpdate.mayDownload(context, update.versionCode)) return
        silent = true
        inBackground = true
        redownloading = false
        scope.launch {
            val file = SilentUpdate.fileFor(context, update.versionCode)
            val intact = withContext(Dispatchers.IO) { runCatching { apkMatches(file, apk) }.getOrDefault(false) }
            if (!silent || step != UpdateStep.Idle) return@launch
            if (intact) step = UpdateStep.Downloaded(update, file) else download(update, apk)
        }
    }

    /** Android refused the silent way, or the phone no longer allows it: the update shows again. */
    fun leaveSilent() {
        silent = false
    }

    private fun download(update: AppUpdate, apk: ApkFile) {
        step = UpdateStep.Downloading(0f)
        scope.launch {
            val file = SilentUpdate.fileFor(context, update.versionCode)
            try {
                // Refused by Android after a complete download: « Réessayer » installs the same file.
                val intact = withContext(Dispatchers.IO) { runCatching { apkMatches(file, apk) }.getOrDefault(false) }
                if (!intact) {
                    val url = storageUrl(apk.storagePath)
                    withContext(Dispatchers.IO) {
                        var shown = -1
                        downloadApk(url, apk, file) { progress ->
                            // Compose state may be written from another thread; one update per percent is enough.
                            val percent = (progress * 100).toInt()
                            if (percent != shown) {
                                shown = percent
                                step = UpdateStep.Downloading(progress)
                            }
                        }
                    }
                }
                if (inBackground) {
                    step = UpdateStep.Downloaded(update, file)
                    return@launch
                }
                install(update, file)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                UpdateReports.downloadFailed(context, e, update.versionCode)
                // Nobody asked for a silent download: no failure dialog, the next opening tries again.
                val refusal = if (e is ApkDownloadException && e.noSpace) UpdateRefusal(UpdateRefusal.Kind.NoSpace, message = e.message) else null
                step = if (silent) UpdateStep.Idle else UpdateStep.Failed(update, refusal)
            }
        }
    }

    /** Hands [file] to Android; the answer comes later, unless the session could not even be opened. */
    private suspend fun install(update: AppUpdate, file: File) {
        handedOver = update
        try {
            withContext(Dispatchers.IO) { ApkInstaller.install(context, file, versionCode = update.versionCode) }
            step = UpdateStep.Idle
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val refusal = UpdateRefusal.of(e)
            UpdateReports.installRefused(context, refusal, update.versionCode, silent = false)
            step = UpdateStep.Failed(update, refusal)
        }
    }

    /** « Continuer dans l'appli »: closes the dialog, the download goes on. */
    fun continueInApp() {
        if (step is UpdateStep.Downloading) inBackground = true
    }

    /** « Installer » of the band: hands the downloaded file to Android's installer. */
    fun installDownloaded() {
        val ready = step as? UpdateStep.Downloaded ?: return
        inBackground = false
        silent = false
        step = UpdateStep.Idle
        scope.launch { install(ready.update, ready.file) }
    }

    internal fun openSetting() = ApkInstaller.openInstallSetting(context)

    /** Back from the settings: goes on if the permission was given. */
    internal fun resumeAfterSetting() {
        val asked = step as? UpdateStep.AskPermission ?: return
        if (ApkInstaller.canInstall(context)) start(asked.update, again = redownloading)
    }

    /** « Réessayer » after a failure: a file already complete is installed again, not downloaded again. */
    internal fun retry(update: AppUpdate) {
        step = UpdateStep.Idle
        start(update, again = redownloading)
    }

    /** « Installer autrement »: the installer of the phone takes the file and says itself what it refuses. */
    internal fun installOtherwise(update: AppUpdate) {
        val file = SilentUpdate.fileFor(context, update.versionCode)
        if (file.isFile && ApkInstaller.openWithPhoneInstaller(context, file)) step = UpdateStep.Idle else retry(update)
    }

    internal fun installFailed(update: AppUpdate?, refusal: UpdateRefusal?) {
        ApkInstaller.failureShown()
        val refused = handedOver ?: update
        step = if (refused != null) UpdateStep.Failed(refused, refusal) else UpdateStep.Idle
    }

    fun dismiss() {
        inBackground = false
        silent = false
        redownloading = false
        step = UpdateStep.Idle
    }

    private companion object {
        const val LATEST_TIMEOUT_MS = 8_000L
    }
}

/** The app-wide updater, provided by FamiliaApp, so every « Mettre à jour » shares the same dialogs. */
val LocalInAppUpdater = staticCompositionLocalOf<InAppUpdater?> { null }

@Composable
fun rememberInAppUpdater(): InAppUpdater {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return remember(context, scope) { InAppUpdater(context, scope) }
}

/**
 * The dialogs of [updater]: the permission explanation, the progress, the failure with « Réessayer ».
 * [lastUpdate] is offered again when Android refuses the install. [family], [me] and the photos of
 * [photoRepository] make the round of the family while it downloads. [latest] reads the version
 * « Retélécharger Familia » takes.
 */
@Composable
fun InAppUpdateDialogs(
    updater: InAppUpdater,
    lastUpdate: AppUpdate?,
    family: Family? = null,
    me: Member? = null,
    photoRepository: MemberPhotoRepository? = null,
    latest: suspend () -> AppUpdate? = { null },
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updater.resumeAfterSetting() }
    val installFailed by ApkInstaller.failed.collectAsState()
    LaunchedEffect(installFailed) { installFailed?.let { updater.installFailed(lastUpdate, it) } }

    val again = updater.redownloading
    when (val step = updater.step) {
        UpdateStep.Idle -> Unit
        is UpdateStep.Redownload -> FamConfirmDialog(
            title = stringResource(R.string.redownload_title),
            body = stringResource(
                when (step.state) {
                    RedownloadState.Confirm -> R.string.redownload_body
                    RedownloadState.Checking -> R.string.redownload_checking
                    RedownloadState.Offline -> R.string.redownload_offline
                    RedownloadState.Failed -> R.string.redownload_failed
                },
            ),
            confirm = stringResource(
                if (step.state == RedownloadState.Offline || step.state == RedownloadState.Failed) R.string.action_retry else R.string.redownload_action,
            ),
            confirmEnabled = step.state != RedownloadState.Checking,
            onConfirm = { updater.redownload(latest) },
            onDismiss = updater::leaveRedownload,
        )
        is UpdateStep.AskPermission -> FamConfirmDialog(
            title = stringResource(R.string.update_permission_title),
            body = stringResource(R.string.update_permission_body),
            confirm = stringResource(R.string.update_permission_open),
            onConfirm = updater::openSetting,
            onDismiss = updater::dismiss,
            dismiss = stringResource(R.string.update_later),
        )
        is UpdateStep.Downloaded -> Unit
        is UpdateStep.Downloading -> if (!updater.inBackground) FamWindow(
            stringResource(if (again) R.string.redownload_downloading_title else R.string.update_downloading_title),
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            // Maquette mise-a-jour v2 (C): the download goes on while the member uses the app.
            buttons = {
                FamButton(stringResource(R.string.update_continue_in_app), updater::continueInApp, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
            },
            content = { DownloadingContent(step.progress, again, family, me, photoRepository) },
        )
        is UpdateStep.Failed -> FamConfirmDialog(
            title = stringResource(if (again) R.string.redownload_failed_title else R.string.update_failed_title),
            body = stringResource(failureBody(step.refusal)),
            confirm = stringResource(R.string.action_retry),
            onConfirm = { updater.retry(step.update) },
            onDismiss = updater::dismiss,
            // Without a complete file, or without room for it, the installer of the phone would do no better.
            other = if (step.refusal == null || step.refusal.kind == UpdateRefusal.Kind.NoSpace) null else {
                FamDialogAction(stringResource(R.string.update_install_otherwise), { updater.installOtherwise(step.update) })
            },
        )
    }
}

/** What went wrong and what to do: the connection only when the download itself failed. */
@StringRes
internal fun failureBody(refusal: UpdateRefusal?): Int = when (refusal?.kind) {
    null -> R.string.update_failed_body
    UpdateRefusal.Kind.Cancelled -> R.string.update_failed_cancelled
    UpdateRefusal.Kind.NoSpace -> R.string.update_failed_no_space
    UpdateRefusal.Kind.Blocked -> R.string.update_failed_blocked
    UpdateRefusal.Kind.Unverified -> R.string.update_failed_unverified
    UpdateRefusal.Kind.Other -> R.string.update_failed_refused
}

/**
 * « Mise à jour en cours » (spec DESIGN « la ronde de la famille », choisie par l'admin le 18/11): a
 * line, the round of the family, the real percentage and its bar, then what Android asks next.
 */
@Composable
private fun DownloadingContent(
    progress: Float,
    again: Boolean,
    family: Family?,
    me: Member?,
    photoRepository: MemberPhotoRepository?,
) {
    val photos by rememberMemberPhotos(photoRepository)
    val percent = (progress * 100).toInt()
    val read = stringResource(R.string.update_downloading_progress, percent)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (again) R.string.redownload_downloading_line else R.string.update_downloading_line),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = FamSize.Text, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        FamilyRound(family, me, photos, modifier = Modifier.clearAndSetSemantics {})
        Text(
            stringResource(R.string.update_downloading_percent, percent),
            style = TextStyle(fontFamily = titleFontFamily, fontWeight = FontWeight.SemiBold, fontSize = FamSize.Display),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { contentDescription = read },
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
            color = Fam.Success,
            trackColor = Color(0xFFEDF7F0),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(
            stringResource(if (again) R.string.redownload_downloading_help else R.string.update_downloading_help),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = FamSize.Note),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
