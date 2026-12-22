package fr.familia.app.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import fr.familia.app.FamiliaApplication
import fr.familia.app.MainActivity
import fr.familia.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Receives the notifications of the Cloud Functions. When the app is closed, Android shows them by
 * itself; this class only shows them while the app is open, which Android does not do.
 */
class FamiliaMessagingService : FirebaseMessagingService() {

    @SuppressLint("MissingPermission") // Checked just below for Android 13 and later.
    override fun onMessageReceived(message: RemoteMessage) {
        // AUDIT-2: a notice with buttons comes without `notification` (so the app draws it even
        // when closed); its title, text and channel are in `data`.
        val notification = message.notification
        val title = notification?.title ?: message.data[DATA_TITLE] ?: return
        val body = notification?.body ?: message.data[DATA_BODY].orEmpty()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val eventId = message.data[EXTRA_EVENT_ID]
        val listId = message.data[EXTRA_LIST_ID]
        val tripId = message.data[EXTRA_TRIP_ID]
        val stepId = message.data[EXTRA_STEP_ID]
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply {
                eventId?.let { putExtra(EXTRA_EVENT_ID, it) }
                listId?.let { putExtra(EXTRA_LIST_ID, it) }
                tripId?.let { putExtra(EXTRA_TRIP_ID, it) }
                stepId?.let { putExtra(EXTRA_STEP_ID, it) }
                message.data[EXTRA_TRIP_FAMILY_ID]?.let { putExtra(EXTRA_TRIP_FAMILY_ID, it) }
            }
        // Coups de main: the request to open, when the notification is about one.
        val helpRequestId = message.data[EXTRA_HELP_REQUEST_ID]
        helpRequestId?.let { open.putExtra(EXTRA_HELP_REQUEST_ID, it) }
        // Bonnes nouvelles: the good news to open.
        val goodNewsId = message.data[EXTRA_GOOD_NEWS_ID]
        goodNewsId?.let { open.putExtra(EXTRA_GOOD_NEWS_ID, it) }
        // Question de la semaine: the question to open.
        val weeklyQuestionId = message.data[EXTRA_WEEKLY_QUESTION_ID]
        weeklyQuestionId?.let { open.putExtra(EXTRA_WEEKLY_QUESTION_ID, it) }
        // Souvenirs: one's own page.
        val souvenirKey = message.data[EXTRA_SOUVENIR_KEY]
        souvenirKey?.let { open.putExtra(EXTRA_SOUVENIR_KEY, it) }
        // Sondages: the poll to open.
        val pollId = message.data[EXTRA_POLL_ID]
        pollId?.let { open.putExtra(EXTRA_POLL_ID, it) }
        // Rejoignez-moi: the Accueil, where its card is.
        val joinMeId = message.data[EXTRA_JOIN_ME_ID]
        joinMeId?.let { open.putExtra(EXTRA_JOIN_ME_ID, it) }
        // Capsule temporelle: the capsule that opened.
        val capsuleId = message.data[EXTRA_CAPSULE_ID]
        capsuleId?.let { open.putExtra(EXTRA_CAPSULE_ID, it) }
        // La semaine de la famille: its screen (récit 36).
        val recapWeek = message.data[EXTRA_RECAP_WEEK]
        recapWeek?.let { open.putExtra(EXTRA_RECAP_WEEK, it) }
        // Vœux d'anniversaire: the page of the member celebrated (récit 36).
        val birthdayOf = message.data[EXTRA_BIRTHDAY_OF]
        birthdayOf?.let { open.putExtra(EXTRA_BIRTHDAY_OF, it) }
        // La bienvenue: the page of the newcomer (récit 43).
        val welcomeOf = message.data[EXTRA_WELCOME_OF]
        welcomeOf?.let { open.putExtra(EXTRA_WELCOME_OF, it) }
        // « Une idée ? Un souci ? » (récit 6 sexies): Retours or « Mes demandes ».
        val feedback = message.data[EXTRA_FEEDBACK]
        feedback?.let { open.putExtra(EXTRA_FEEDBACK, it) }
        // Bons plans (récit 45): the summary of the day opens the Bons plans of Entraide.
        val goodDeals = message.data[EXTRA_GOOD_DEALS]
        goodDeals?.let { open.putExtra(EXTRA_GOOD_DEALS, it) }
        // On se prête (récit 51): an ask, its answer or the reminder opens the thing.
        val lendItemId = message.data[EXTRA_LEND_ITEM_ID]
        lendItemId?.let { open.putExtra(EXTRA_LEND_ITEM_ID, it) }
        // Annonces de l'admin (récit 69): the whole message.
        val announcementId = message.data[EXTRA_ANNOUNCEMENT_ID]
        announcementId?.let { open.putExtra(EXTRA_ANNOUNCEMENT_ID, it) }
        // La gazette: the card of a comment or of a mention, opened on its detail.
        val gazetteThreadId = message.data[EXTRA_GAZETTE_THREAD_ID]
        gazetteThreadId?.let { open.putExtra(EXTRA_GAZETTE_THREAD_ID, it) }
        // Plusieurs familles (récit 145): a notice of another family opens that family.
        message.data[EXTRA_FAMILY_ID]?.let { open.putExtra(EXTRA_FAMILY_ID, it) }
        val pending = PendingIntent.getActivity(
            this,
            (eventId ?: listId ?: helpRequestId ?: stepId ?: tripId ?: goodNewsId ?: weeklyQuestionId ?: souvenirKey ?: pollId ?: joinMeId ?: capsuleId ?: recapWeek ?: birthdayOf ?: welcomeOf ?: feedback ?: goodDeals ?: lendItemId ?: announcementId ?: gazetteThreadId).hashCode(),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val channel = (notification?.channelId ?: message.data[DATA_CHANNEL])?.takeIf { it in NotificationChannels.ids } ?: NotificationChannels.EVENTS
        // Notices with the same tag replace each other: the cards of vœux of the day (récit 36).
        val tag = message.data[EXTRA_NOTIFICATION_TAG]
        val id = if (tag != null) 0 else message.messageId.hashCode()
        val builder = NotificationCompat.Builder(this, channel)
            // « L'histoire sans fin » has its own silhouette, the dragon (maquette FIGE-v6, règle 6).
            .setSmallIcon(if (gazetteThreadId?.startsWith("tale:") == true) R.drawable.ic_stat_histoire_sans_fin else R.drawable.ic_notification)
            .setVisibility(
                if (channel in NotificationChannels.privateIds) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC,
            )
            .setColor(ContextCompat.getColor(this, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
        addActions(builder, message.data, title, channel, tag, id, pending)
        NotificationManagerCompat.from(this).notify(tag, id, builder.build())
    }

    /**
     * AUDIT-2 (19/12): « Je viens » and « Peut-être » on a new event, « J'aime » on a new publication
     * of the gazette, answered by [NotificationActionReceiver] without opening the app. Only when the
     * server named the member who answers.
     */
    private fun addActions(
        builder: NotificationCompat.Builder, data: Map<String, String>, title: String, channel: String, tag: String?, id: Int, open: PendingIntent,
    ) {
        val memberId = data[NotificationActionReceiver.EXTRA_MEMBER_ID] ?: return
        fun action(name: String, label: Int, key: String, value: String): NotificationCompat.Action {
            val intent = Intent(this, NotificationActionReceiver::class.java)
                .setAction(name)
                .putExtra(NotificationActionReceiver.EXTRA_MEMBER_ID, memberId)
                .putExtra(key, value)
                .putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_TAG, tag)
                .putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, id)
                .putExtra(NotificationActionReceiver.EXTRA_TITLE, title)
                .putExtra(NotificationActionReceiver.EXTRA_CHANNEL, channel)
                .putExtra(NotificationActionReceiver.EXTRA_OPEN, open)
                .apply { data[EXTRA_FAMILY_ID]?.let { putExtra(EXTRA_FAMILY_ID, it) } }
            val request = "$name:$tag:$id".hashCode()
            val pending = PendingIntent.getBroadcast(this, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            return NotificationCompat.Action.Builder(0, getString(label), pending).build()
        }
        when (data[DATA_ACTIONS]) {
            ACTIONS_RSVP -> data[EXTRA_EVENT_ID]?.let { eventId ->
                builder.addAction(action(NotificationActionReceiver.ACTION_COMING, R.string.rsvp_yes, EXTRA_EVENT_ID, eventId))
                builder.addAction(action(NotificationActionReceiver.ACTION_MAYBE, R.string.rsvp_maybe, EXTRA_EVENT_ID, eventId))
            }
            ACTIONS_LIKE -> data[EXTRA_GAZETTE_THREAD_ID]?.let { threadId ->
                builder.addAction(action(NotificationActionReceiver.ACTION_LIKE, R.string.feed_social_like, EXTRA_GAZETTE_THREAD_ID, threadId))
            }
        }
    }

    /**
     * A new token (reinstall, cleared data, renewed by Google): written at once in every family of
     * the member signed in on this phone (F11, 21/12), as each opening of the app does (F9). Nobody
     * signed in, or no network: nothing, the next opening registers it.
     */
    override fun onNewToken(token: String) {
        val app = applicationContext as? FamiliaApplication ?: return
        tokenScope.launch {
            try {
                if (FirebaseApp.getApps(app).isEmpty()) return@launch
                val email = FirebaseAuth.getInstance().currentUser?.email ?: return@launch
                val container = app.container
                withTimeoutOrNull(TOKEN_TIMEOUT_MS) {
                    val me = container.memberRepository?.findByEmail(email) ?: return@withTimeoutOrNull
                    registerInEveryFamily(container, me)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The next opening of the app registers it.
            }
        }
    }

    companion object {
        /** Where a new token is written, away from the thread of the service. */
        private val tokenScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private const val TOKEN_TIMEOUT_MS = 30_000L

        /** Same key as the `data` of the Cloud Functions. */
        const val EXTRA_EVENT_ID = "eventId"

        /** A gift list to open (V2), same key as the `data` of the Cloud Functions. */
        const val EXTRA_LIST_ID = "listId"

        /** Same key as the `data` of functions/src/helpRequests.ts. */
        const val EXTRA_HELP_REQUEST_ID = "helpRequestId"

        /** Same key as the `data` of functions/src/goodNews.ts. */
        const val EXTRA_GOOD_NEWS_ID = "goodNewsId"
        /** The trip of a « bien arrivé » or of its reminder (V3). */
        const val EXTRA_TRIP_ID = "tripId"
        /** With the trip, the transport of a « rappel du départ » (AUDIT-31), same key as functions/src/index.ts. */
        const val EXTRA_STEP_ID = "stepId"
        /** Voyage partagé (DEV-9): the family of the trip, for a follower from another family. */
        const val EXTRA_TRIP_FAMILY_ID = "tripFamilyId"
        /** Récit 151: « Voir le tracé » of the trace of that day (« yyyy-MM-dd »), from this phone only. */
        const val EXTRA_TRACE_DAY = "traceDay"

        /** Same key as the `data` of functions/src/weeklyQuestion.ts. */
        const val EXTRA_WEEKLY_QUESTION_ID = "weeklyQuestionId"
        const val EXTRA_SOUVENIR_KEY = "souvenirKey"

        /** Same key as the `data` of functions/src/polls.ts. */
        const val EXTRA_POLL_ID = "pollId"

        /** Plusieurs familles (récit 145): a recipe of another family, opened after the switch. */
        const val EXTRA_RECIPE_ID = "recipeId"
        const val EXTRA_JOIN_ME_ID = "joinMeId"

        /** Same key as the `data` of functions/src/index.ts for a capsule notice. */
        const val EXTRA_CAPSULE_ID = "capsuleId"

        /** The Sunday of « La semaine de la famille », same key as functions/src/recap.ts. */
        const val EXTRA_RECAP_WEEK = "recapWeek"

        /** The member celebrated, same key as functions/src/birthdayWishes.ts. */
        const val EXTRA_BIRTHDAY_OF = "birthdayOf"
        const val EXTRA_WELCOME_OF = "welcomeOf"
        const val EXTRA_NOTIFICATION_TAG = "notificationTag"

        /** A card of the gazette, by its thread (« post:p1 »): same key as functions/src/gazetteNotices.ts. */
        const val EXTRA_GAZETTE_THREAD_ID = "gazetteThreadId"
        /** "list", "mine" or "crashes", same key as functions/src/feedback.ts and crashes.ts. */
        const val EXTRA_FEEDBACK = "feedback"
        const val EXTRA_FAMILY_ID = "familyId"
        /** "list", same key as functions/src/goodDeals.ts (récit 45). */
        const val EXTRA_GOOD_DEALS = "goodDeals"
        /** Same key as functions/src/lendItems.ts (récit 51). */
        const val EXTRA_LEND_ITEM_ID = "lendItemId"
        const val EXTRA_ANNOUNCEMENT_ID = "announcementId"

        /** AUDIT-2: a notice with buttons, drawn by the app; same keys as the `data` of functions/src/index.ts. */
        const val DATA_TITLE = "title"
        const val DATA_BODY = "body"
        const val DATA_CHANNEL = "channel"
        const val DATA_ACTIONS = "actions"
        const val ACTIONS_RSVP = "rsvp"
        const val ACTIONS_LIKE = "like"
    }
}
