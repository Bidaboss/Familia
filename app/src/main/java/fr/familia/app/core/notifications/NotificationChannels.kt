package fr.familia.app.core.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import fr.familia.app.R

/**
 * One channel per kind of notification (PRD, récit 6 quinquies), so each can be turned off in the
 * Android settings. Their ids match the `channel` sent by the Cloud Functions (Channel in
 * firebase/functions/src/logic.ts). An id never changes once created: Android keeps the member's
 * choice under it. `events` is the « Planning » channel. Each module adds its own
 * (goodNews, helpRequests, trips, comments, weekly: PRD récit 6 quinquies), with the same id in
 * Channel of logic.ts.
 */
object NotificationChannels {
    const val EVENTS = "events"
    const val REMINDERS = "reminders"
    const val GIFTS = "gifts"
    const val HELP_REQUESTS = "helpRequests"
    const val GOOD_NEWS = "goodNews"
    const val TRIPS = "trips"
    const val STORY_REMINDER = "storyReminder"
    const val COMMENTS = "comments"
    const val WEEKLY = "weekly"
    const val ADMIN = "admin"
    const val SOUVENIRS = "souvenirs"
    const val TREE = "tree"
    const val RECAP = "recap"
    const val BIRTHDAYS = "birthdays"
    const val WELCOME = "welcome"
    const val FEEDBACK = "feedback"
    const val JOIN_ME = "joinMe"
    const val CAPSULES = "capsules"
    /** Tracer ma journée (récit 151): the trace that runs, never a sound; made on the phone, not by the server. */
    const val TRACE = "trace"

    private data class Spec(val id: String, val name: Int, val description: Int, val importance: Int)

    private val specs = listOf(
        Spec(EVENTS, R.string.channel_events, R.string.channel_events_description, NotificationManager.IMPORTANCE_DEFAULT),
        Spec(REMINDERS, R.string.channel_reminders, R.string.channel_reminders_description, NotificationManager.IMPORTANCE_HIGH),
        Spec(GIFTS, R.string.channel_gifts, R.string.channel_gifts_description, NotificationManager.IMPORTANCE_DEFAULT),
        Spec(HELP_REQUESTS, R.string.channel_help_requests, R.string.channel_help_requests_description, NotificationManager.IMPORTANCE_HIGH),
        Spec(GOOD_NEWS, R.string.channel_good_news, R.string.channel_good_news_description, NotificationManager.IMPORTANCE_DEFAULT),
        Spec(TRIPS, R.string.channel_trips, R.string.channel_trips_description, NotificationManager.IMPORTANCE_DEFAULT),
        // Le rappel du soir des stories (récit 142, règle 11): turned off here, apart from the trips.
        Spec(STORY_REMINDER, R.string.channel_story_reminder, R.string.channel_story_reminder_description, NotificationManager.IMPORTANCE_DEFAULT),
        // Grouped reactions to one's Bonnes nouvelles (PRD rév. 174) and the comments of an event (récit 28).
        Spec(
            COMMENTS, R.string.channel_comments, R.string.channel_comments_description, NotificationManager.IMPORTANCE_DEFAULT,
        ),
        // The question of the week for now (récit 37); later the other weekly rendez-vous (AVIS-14).
        Spec(WEEKLY, R.string.channel_weekly, R.string.channel_weekly_description, NotificationManager.IMPORTANCE_DEFAULT),
        // The consumption alert of the database (récit 1 sexies), for the admin principal, and the
        // announcements of the admin principal (récit 69), on every phone.
        Spec(ADMIN, R.string.channel_admin, R.string.channel_admin_description, NotificationManager.IMPORTANCE_DEFAULT),
        Spec(SOUVENIRS, R.string.channel_souvenirs, R.string.channel_souvenirs_description, NotificationManager.IMPORTANCE_LOW),
        Spec(TREE, R.string.channel_tree, R.string.channel_tree_description, NotificationManager.IMPORTANCE_DEFAULT),
        // « Rejoignez-moi » (récit 33): someone waits for me, so it rings.
        Spec(JOIN_ME, R.string.channel_join_me, R.string.channel_join_me_description, NotificationManager.IMPORTANCE_HIGH),
        Spec(CAPSULES, R.string.channel_capsules, R.string.channel_capsules_description, NotificationManager.IMPORTANCE_DEFAULT),
        // « La semaine de la famille » (récit 36): once a week, it does not ring.
        Spec(RECAP, R.string.channel_recap, R.string.channel_recap_description, NotificationManager.IMPORTANCE_LOW),
        // Vœux d'anniversaire (récit 36): « C'est l'anniversaire de … » and the cards received.
        Spec(BIRTHDAYS, R.string.channel_birthdays, R.string.channel_birthdays_description, NotificationManager.IMPORTANCE_DEFAULT),
        Spec(WELCOME, R.string.channel_welcome, R.string.channel_welcome_description, NotificationManager.IMPORTANCE_DEFAULT),
        // « Une idée ? Un souci ? » (récit 6 sexies): the answer to one's own request.
        Spec(FEEDBACK, R.string.channel_feedback, R.string.channel_feedback_description, NotificationManager.IMPORTANCE_DEFAULT),
        // Tracer ma journée (récit 151): the notification that stays while the trace runs, silent.
        Spec(TRACE, R.string.channel_trace, R.string.channel_trace_description, NotificationManager.IMPORTANCE_LOW),
    )

    /**
     * Channels that may hold a surprise (a gift, a time capsule): the lock screen shows only that a
     * notification came, never its text (audit 2.2). Same list as PRIVATE_CHANNELS in index.ts.
     */
    val privateIds: Set<String> = setOf(GIFTS, CAPSULES)

    /** Channels of a module taken out of the app: removed from the phone, as nothing comes on them any more. */
    val retiredIds: Set<String> = setOf("thinkOfMe")

    /** Every id the app knows: a notice for another channel falls back on [EVENTS]. */
    val ids: Set<String> = specs.map { it.id }.toSet()

    /**
     * Creates the channels, at start. A channel stays once created: deleting it would lose the
     * member's choice.
     */
    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // « Pensez à moi » left the app (PRODUIT-136): its channel goes from the phone's settings.
        retiredIds.forEach(manager::deleteNotificationChannel)
        // Creating an existing channel only updates its name and description, never the member's choice.
        manager.createNotificationChannels(
            specs.map { spec ->
                NotificationChannel(spec.id, context.getString(spec.name), spec.importance)
                    .apply {
                        description = context.getString(spec.description)
                        if (spec.id in privateIds) lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    }
            },
        )
    }
}
