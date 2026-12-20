package fr.familia.app.feature.update

import fr.familia.app.core.ui.FamConfirmDialog
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import fr.familia.app.core.theme.Fam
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
import fr.familia.app.core.data.MemberPhotoRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.rememberMemberPhotos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    /** The download, the checks or the install failed: « Réessayer » is offered. */
    data class Failed(val update: AppUpdate) : UpdateStep
}

/**
 * « Mettre à jour » without leaving the app: downloads the APK from Firebase Storage (CADRAGE-1, or
 * the Drive file for a version published before), checks its size and SHA-256, then hands it to
 * Android's installer. After a failure, « Réessayer ». Only without any APK details in config/app
 * does it still open the Drive folder.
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

    fun start(update: AppUpdate) {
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
        val apk = update.apk
        if (apk == null) {
            openDownload(context, update.downloadUrl)
            return
        }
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
                val url = apk.storagePath?.let { storageUrl(it) } ?: apk.driveUrl ?: throw ApkDownloadException("No source")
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
                if (inBackground) {
                    step = UpdateStep.Downloaded(update, file)
                    return@launch
                }
                withContext(Dispatchers.IO) { ApkInstaller.install(context, file, versionCode = update.versionCode) }
                step = UpdateStep.Idle
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // Nobody asked for a silent download: no failure dialog, the next opening tries again.
                step = if (silent) UpdateStep.Idle else UpdateStep.Failed(update)
            }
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
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ApkInstaller.install(context, ready.file, versionCode = ready.update.versionCode) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                step = UpdateStep.Failed(ready.update)
            }
        }
    }

    internal fun openSetting() = ApkInstaller.openInstallSetting(context)

    /** Back from the settings: goes on if the permission was given. */
    internal fun resumeAfterSetting() {
        val asked = step as? UpdateStep.AskPermission ?: return
        if (ApkInstaller.canInstall(context)) start(asked.update)
    }

    /** « Réessayer » after a failure: the download starts again from the beginning. */
    internal fun retry(update: AppUpdate) {
        step = UpdateStep.Idle
        start(update)
    }

    internal fun installFailed(update: AppUpdate?) {
        ApkInstaller.failureShown()
        step = if (update != null) UpdateStep.Failed(update) else UpdateStep.Idle
    }

    fun dismiss() {
        inBackground = false
        silent = false
        step = UpdateStep.Idle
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
 * [photoRepository] make the round of the family while it downloads.
 */
@Composable
fun InAppUpdateDialogs(
    updater: InAppUpdater,
    lastUpdate: AppUpdate?,
    family: Family? = null,
    me: Member? = null,
    photoRepository: MemberPhotoRepository? = null,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updater.resumeAfterSetting() }
    val installFailed by ApkInstaller.failed.collectAsState()
    LaunchedEffect(installFailed) { if (installFailed) updater.installFailed(lastUpdate) }

    when (val step = updater.step) {
        UpdateStep.Idle -> Unit
        is UpdateStep.AskPermission -> AlertDialog(
            onDismissRequest = updater::dismiss,
            title = { Text(stringResource(R.string.update_permission_title)) },
            text = { Text(stringResource(R.string.update_permission_body)) },
            confirmButton = {
                TextButton(onClick = updater::openSetting, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.update_permission_open))
                }
            },
            dismissButton = {
                TextButton(onClick = updater::dismiss, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.update_later))
                }
            },
        )
        is UpdateStep.Downloaded -> Unit
        is UpdateStep.Downloading -> if (!updater.inBackground) AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = {
                Text(
                    stringResource(R.string.update_downloading_title),
                    style = TextStyle(fontFamily = titleFontFamily, fontWeight = FontWeight.SemiBold, fontSize = FamSize.Heading),
                )
            },
            text = { DownloadingContent(step.progress, family, me, photoRepository, onContinue = updater::continueInApp) },
            confirmButton = {},
        )
        is UpdateStep.Failed -> FamConfirmDialog(
            title = stringResource(R.string.update_failed_title),
            body = stringResource(R.string.update_failed_body),
            confirm = stringResource(R.string.action_retry),
            onConfirm = { updater.retry(step.update) },
            onDismiss = updater::dismiss,
        )
    }
}

/**
 * « Mise à jour en cours » (spec DESIGN « la ronde de la famille », choisie par l'admin le 18/11): a
 * line, the round of the family, the real percentage and its bar, then what Android asks next.
 */
@Composable
private fun DownloadingContent(
    progress: Float,
    family: Family?,
    me: Member?,
    photoRepository: MemberPhotoRepository?,
    onContinue: () -> Unit,
) {
    val photos by rememberMemberPhotos(photoRepository)
    val percent = (progress * 100).toInt()
    val read = stringResource(R.string.update_downloading_progress, percent)
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.update_downloading_line),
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
            color = Color(0xFF1F5C3C),
            trackColor = Color(0xFFEDF7F0),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(
            stringResource(R.string.update_downloading_help),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = FamSize.Note),
            modifier = Modifier.fillMaxWidth(),
        )
        // Maquette mise-a-jour v2 (C): the download goes on while the member uses the app.
        OutlinedButton(
            onClick = onContinue,
            border = BorderStroke(1.5.dp, Fam.Edge),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp),
        ) {
            Text(stringResource(R.string.update_continue_in_app), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        }
    }
}
