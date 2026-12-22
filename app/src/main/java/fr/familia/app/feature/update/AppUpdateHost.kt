package fr.familia.app.feature.update

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.data.AppConfig
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.whatsnew.TellShown
import fr.familia.app.core.whatsnew.WhatsNew
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/*
 * The update of the app as FamiliaApp hosts it (audit technique du 21/12, brief B): the offer read in
 * config/app, the silent way, the screen of a required update, the pop-up and the banner above the
 * tabs. Moved out of FamiliaApp.kt as it was, without any change of behaviour.
 */

/** The update offered by [appConfig] to this app, or null (nothing newer, test APK, no config yet). */
fun offeredUpdate(appConfig: AppConfig?): AppUpdate? =
    appConfig?.let { availableUpdate(it, BuildConfig.VERSION_CODE, BuildConfig.FAMILY_RELEASE) }

/**
 * Mise à jour silencieuse (CADRAGE-1, 20/12): Android 12+, permission given, on Wi-Fi (mobile data
 * after 3 days without Wi-Fi). The APK downloads without a word and installs a few minutes after the
 * member left the app. Returns true when this version downloads silently now: nothing is announced;
 * otherwise the pop-up, as before.
 */
@Composable
fun silentUpdateEffects(update: AppUpdate?, updater: InAppUpdater): Boolean {
    val appContext = LocalContext.current.applicationContext
    val silentRefused by remember(appContext) { SilentUpdate.refusedVersion(appContext) }.collectAsState()
    val silentUpdate = SilentUpdate.applies(appContext, update, silentRefused)
    // Decided once per version: downloading silently now (Wi-Fi, or mobile data after 3 days without
    // Wi-Fi), nothing is announced; otherwise the pop-up, as before.
    val silentNow = remember(update?.versionCode, silentUpdate) {
        silentUpdate && update != null && SilentUpdate.mayDownload(appContext, update.versionCode)
    }
    LaunchedEffect(appContext) { withContext(Dispatchers.IO) { SilentUpdate.cleanUp(appContext) } }
    LaunchedEffect(silentUpdate, update?.versionCode) {
        if (silentUpdate && update != null) updater.prepareSilently(update) else updater.leaveSilent()
    }
    LifecycleStartEffect(silentUpdate, update?.versionCode) {
        // Back in the app: nothing installs under the member's fingers; on Wi-Fi now, the download starts.
        SilentUpdate.cancelInstall(appContext)
        if (silentUpdate && update != null) updater.prepareSilently(update)
        onStopOrDispose {
            val ready = updater.step as? UpdateStep.Downloaded
            if (silentUpdate && updater.silent && ready != null) {
                SilentUpdate.scheduleInstall(appContext, ready.file, ready.update.versionCode)
            }
        }
    }
    return silentNow
}

/** REG-101 (AUDIT-35): the app restarted by itself after a silent update; the member is told why, once. */
@Composable
fun SilentUpdateDoneMessage(onWhatsNew: () -> Unit) {
    val appContext = LocalContext.current.applicationContext
    val open by rememberUpdatedState(onWhatsNew)
    LaunchedEffect(appContext) {
        if (withContext(Dispatchers.IO) { SilentUpdate.justUpdated(appContext) }) {
            // The message area of the app comes with the tabs, just after this.
            withTimeoutOrNull(30_000L) { while (!AppMessages.ready) delay(300L) }
            AppMessages.say(
                appContext.getString(R.string.silent_update_done),
                appContext.getString(R.string.silent_update_whats_new),
            ) { open() }
        }
    }
}

/**
 * Maquette mise-a-jour v2 (D): only when the admin ticked « Mise à jour obligatoire » at the
 * publication, a version below the minimum shows nothing else. Never without that minimum.
 * Returns true when the required screen is shown, and the app must show nothing more.
 */
@Composable
fun requiredUpdateShown(appConfig: AppConfig?, update: AppUpdate?, updater: InAppUpdater, family: Family?, meId: String): Boolean {
    if (!updateRequired(appConfig, BuildConfig.VERSION_CODE)) return false
    UpdateRequiredScreen(
        installedVersionName = BuildConfig.VERSION_NAME,
        minVersionName = appConfig?.minVersionName?.takeIf { it.isNotBlank() } ?: appConfig?.minVersionCode.toString(),
        onUpdate = { update?.let(updater::start) },
        helpName = when (val ownerId = family?.ownerId) {
            meId -> null
            else -> family?.members?.firstOrNull { it.id == ownerId }?.firstName ?: stringResource(R.string.update_required_help_admin)
        },
    )
    return true
}

/**
 * Maquette mise-a-jour v2 (17/12): the pop-up comes once per version, and once more 7 days later;
 * after « Plus tard » only the yellow dot of my photo and the first line of my account remain.
 * The pop-up only at the opening of a tab ([onTab]), never over a form; then, once downloaded while
 * the member went on in the app (C bis), the banner just above the tabs. [openedAt] is read once per
 * opening: the reminder never comes in the middle of a visit.
 */
@Composable
fun BoxScope.UpdateOffers(
    appConfig: AppConfig?,
    update: AppUpdate?,
    updater: InAppUpdater,
    silentNow: Boolean,
    onTab: Boolean,
    me: Member,
    openedAt: Long,
    /** « Quoi de neuf » is already up: the pop-up waits its turn (ACC-23). */
    waiting: Boolean = false,
    onShown: (Boolean) -> Unit = {},
) {
    val updateContext = LocalContext.current
    val updatePrefs = remember(updateContext) { UpdatePreferences(updateContext) }
    var updateSheetSeen by remember(updatePrefs) { mutableStateOf(updatePrefs.sheetSeen) }
    var updateFirstShownAt by remember(updatePrefs) { mutableStateOf(updatePrefs.sheetFirstShownAt) }
    var updateReminded by remember(updatePrefs) { mutableStateOf(updatePrefs.sheetReminded) }

    val sheetUpdate = update?.takeIf {
        // Silent way: no pop-up before; « C'est à jour » and its news come after (Quoi de neuf).
        !waiting && !silentNow && !updater.silent &&
            onTab && shouldShowUpdateSheet(it, updateSheetSeen, updateFirstShownAt, updateReminded, openedAt)
    }
    if (sheetUpdate != null) {
        TellShown(onShown)
        val seen = {
            updatePrefs.noteShown(sheetUpdate.versionName, openedAt)
            updateSheetSeen = updatePrefs.sheetSeen
            updateFirstShownAt = updatePrefs.sheetFirstShownAt
            updateReminded = updatePrefs.sheetReminded
        }
        val changes = remember(appConfig, me.profile) {
            updateChanges(
                appConfig?.whatsNew.orEmpty(),
                BuildConfig.VERSION_CODE.toLong(),
                appConfig?.latestVersionCode,
                WhatsNew.isChild(me.profile),
            )
        }
        UpdateSheet(
            versionName = sheetUpdate.versionName,
            changes = changes,
            onUpdate = { seen(); updater.start(sheetUpdate) },
            onLater = seen,
        )
    }
    var bannerClosed by rememberSaveable { mutableStateOf(false) }
    if (onTab && updater.step is UpdateStep.Downloaded && !updater.silent && !bannerClosed) {
        UpdateReadyBanner(
            onInstall = updater::installDownloaded,
            onClose = { bannerClosed = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        )
    }
}
