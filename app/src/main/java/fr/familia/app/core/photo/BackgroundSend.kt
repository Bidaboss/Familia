package fr.familia.app.core.photo

import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.workDataOf
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Where a send in the background stands (AUDIT-8: photos that arrive even if the app is closed or
 * stopped by Android), for the screen that shows its bar while it goes.
 */
sealed interface BackgroundSendState {
    /** Waiting for the network, or for its next try. */
    data object Waiting : BackgroundSendState

    /** [progress] from 0 to 1. */
    data class Sending(val progress: Float) : BackgroundSendState

    data object Done : BackgroundSendState

    data class Failed(val reason: BackgroundSendFailure) : BackgroundSendState
}

enum class BackgroundSendFailure {
    /** Refused by the rules of the server: trying again changes nothing. */
    Refused,

    /** Given up after many tries, or cancelled. */
    Failed,
}

/** The common parts of the works that send photos: their request, their progress, their end. */
object BackgroundSends {
    const val PROGRESS = "progress"
    const val REASON = "reason"

    /** After this many tries (about 3 hours with the doubling wait), the send is given up. */
    const val MAX_ATTEMPTS = 12

    /**
     * Starts as soon as there is a network. Expedited from Android 12 (a job run at once, no
     * notification); before, a foreground service would need a notification: a plain work, which
     * starts within seconds while the app is open.
     */
    inline fun <reified W : CoroutineWorker> request(input: Data, tag: String, id: UUID? = null, tags: List<String> = emptyList()): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<W>()
            .apply { id?.let { setId(it) } }
            .setInputData(input)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(tag)
            .apply { tags.forEach { addTag(it) } }
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST) }
            .build()

    fun progress(value: Float): Data = workDataOf(PROGRESS to value)

    fun failure(reason: BackgroundSendFailure): Data = workDataOf(REASON to reason.name)

    fun stateOf(info: WorkInfo): BackgroundSendState = stateOf(
        info.state,
        info.progress.getFloat(PROGRESS, 0f),
        info.outputData.getString(REASON),
    )

    /** Pure, for the tests: what the screen shows for a work in [state]. */
    fun stateOf(state: WorkInfo.State, progress: Float, reason: String?): BackgroundSendState = when (state) {
        WorkInfo.State.RUNNING -> BackgroundSendState.Sending(progress.coerceIn(0f, 1f))
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> BackgroundSendState.Waiting
        WorkInfo.State.SUCCEEDED -> BackgroundSendState.Done
        WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> BackgroundSendState.Failed(
            BackgroundSendFailure.entries.firstOrNull { it.name == reason } ?: BackgroundSendFailure.Failed,
        )
    }
}

/**
 * Plusieurs familles: the family a background send belongs to, the one open when it started. The
 * app restarts on another family when one switches: a send still running, or tried again later,
 * keeps writing in ITS family, never in the one open by then (the gazette stays étanche).
 */
internal const val SEND_FAMILY = "sendFamilyId"

/** [data] with the family open now, read from the app's container. */
internal fun withSendFamily(context: android.content.Context, data: androidx.work.Data): androidx.work.Data =
    withSendFamily(data, (context.applicationContext as? fr.familia.app.FamiliaApplication)?.container?.openFamilyId)

/** [data] with [family] (null: none, a send of the open family as before). Pure, tested on the JVM. */
internal fun withSendFamily(data: androidx.work.Data, family: String?): androidx.work.Data =
    androidx.work.Data.Builder().putAll(data).apply { family?.let { putString(SEND_FAMILY, it) } }.build()

/** The family of a send, null for a send started before it was recorded. */
internal fun sendFamilyOf(data: androidx.work.Data): String? = data.getString(SEND_FAMILY)

/** The container of the family of a send ([data]); the open one for a send of before. */
internal fun fr.familia.app.core.data.AppContainer.forSend(data: androidx.work.Data): fr.familia.app.core.data.AppContainer? =
    sendFamilyOf(data)?.let { forFamily(it) } ?: this
