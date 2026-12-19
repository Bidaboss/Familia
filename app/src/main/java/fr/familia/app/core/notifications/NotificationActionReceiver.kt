package fr.familia.app.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import fr.familia.app.FamiliaApplication
import fr.familia.app.R
import fr.familia.app.core.data.GazetteReactions
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.model.RsvpStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * AUDIT-2 (19/12): a button of a notification, answered without opening the app. « Je viens » and
 * « Peut-être » write my answer to the event, « J'aime » my ❤️ on the publication, with the same
 * repositories (so the same rules) as the app, in the family of the notification. Sent: the
 * notification goes. Not sent (signed out, no network, refused): it stays, saying so, and a tap
 * opens the page as before.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            val sent = try {
                withTimeout(SEND_TIMEOUT_MS) { send(app, action, intent) }
            } catch (e: CancellationException) {
                false // The timeout: the write may still go out later, the page tells the truth.
            } catch (e: Exception) {
                false
            }
            try {
                if (sent) cancel(app, intent) else showFailed(app, intent)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun send(context: Context, action: String, intent: Intent): Boolean {
        val memberId = intent.getStringExtra(EXTRA_MEMBER_ID) ?: return false
        if (FirebaseApp.getApps(context).isEmpty() || FirebaseAuth.getInstance().currentUser == null) return false
        val familyId = intent.getStringExtra(FamiliaMessagingService.EXTRA_FAMILY_ID) ?: FamilyRoot.ROOT_FAMILY
        val container = (context as? FamiliaApplication)?.container?.forFamily(familyId) ?: return false
        when (action) {
            ACTION_COMING, ACTION_MAYBE -> {
                val eventId = intent.getStringExtra(FamiliaMessagingService.EXTRA_EVENT_ID) ?: return false
                val status = if (action == ACTION_COMING) RsvpStatus.Yes else RsvpStatus.Maybe
                val rsvps = container.rsvpRepository ?: return false
                rsvps.setRsvp(eventId, memberId, status, answeredBy = memberId)
            }
            ACTION_LIKE -> {
                val threadId = intent.getStringExtra(FamiliaMessagingService.EXTRA_GAZETTE_THREAD_ID) ?: return false
                val threads = container.gazetteThreadRepository ?: return false
                threads.react(threadId, memberId, GazetteReactions.first())
            }
            else -> return false
        }
        return true
    }

    private fun cancel(context: Context, intent: Intent) {
        val manager = NotificationManagerCompat.from(context)
        val tag = intent.getStringExtra(EXTRA_NOTIFICATION_TAG)
        manager.cancel(tag, intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0))
    }

    @SuppressLint("MissingPermission") // Checked just below for Android 13 and later.
    private fun showFailed(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val channel = intent.getStringExtra(EXTRA_CHANNEL)?.takeIf { it in NotificationChannels.ids } ?: NotificationChannels.EVENTS
        val text = context.getString(R.string.notification_action_failed)
        val open = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_OPEN, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_OPEN)
        }
        val built = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(intent.getStringExtra(EXTRA_TITLE))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(true)
            .apply { open?.let { setContentIntent(it) } }
            .build()
        NotificationManagerCompat.from(context)
            .notify(intent.getStringExtra(EXTRA_NOTIFICATION_TAG), intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0), built)
    }

    companion object {
        const val ACTION_COMING = "fr.familia.app.notification.COMING"
        const val ACTION_MAYBE = "fr.familia.app.notification.MAYBE"
        const val ACTION_LIKE = "fr.familia.app.notification.LIKE"

        /** The member who answers, in the family of the notification: same key as the server's `data`. */
        const val EXTRA_MEMBER_ID = "memberId"
        const val EXTRA_NOTIFICATION_TAG = "notificationActionTag"
        const val EXTRA_NOTIFICATION_ID = "notificationActionId"
        const val EXTRA_TITLE = "notificationActionTitle"
        const val EXTRA_CHANNEL = "notificationActionChannel"
        const val EXTRA_OPEN = "notificationActionOpen"

        /** Long enough for a slow network, short enough for Android (goAsync gives about 10 s). */
        private const val SEND_TIMEOUT_MS = 8_000L

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
