package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.EventCommentRepository
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.RsvpRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.model.nextBirthday
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.dayShortLabel
import fr.familia.app.core.ui.form.RsvpChoices
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.usefulTextMaxLines
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * « Nouvel événement du Planning » (récit 67): the events put in the Planning in the window, read
 * like the Planning reads them (every member reads every event). The events of a series are left
 * out: one weekly event would fill the fil. [comments] is null while the comments are off.
 */
class EventFeedSource(
    private val events: EventRepository,
    private val rsvps: RsvpRepository?,
    private val comments: EventCommentRepository?,
    private val meId: String,
    /** Whether an event concerns me (l'admin, 30/11): an event only shows to those it concerns. */
    private val concernsMe: (Event) -> Boolean = { true },
) : FeedSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val today = window.now.atZone(FAMILY_ZONE).toLocalDate()
        // The events of the next 3 days come back up (récit 116, règle 2), even planned long ago.
        val soon = events.observeBetween(today, today.plusDays(RESURFACE_DAYS)).catch { emit(emptyList()) }
        return combine(events.observeCreatedSince(window.since, window.limit), soon) { created, coming ->
            (created + coming).distinctBy { it.id }
        }
            .map { list -> newEvents(list).filter { isForMe(it, meId) && concernsMe(it) } }
            .flatMapLatest { list ->
                val answers = rsvps?.observeAnswersOf(meId, list.map { it.id })?.catch { emit(emptyMap()) } ?: flowOf(null)
                answers.map { answered ->
                    list.map { event ->
                        EventFeedCard(
                            event = event,
                            // Unknown answers (no rsvps, or not readable): never ask.
                            canAnswer = rsvps != null && answered != null && event.id !in answered,
                            rsvps = rsvps,
                            comments = comments,
                            at = feedEventAt(event, window.now),
                        )
                    }
                        // An event of the next days still before its 8 h stays out until it comes back up.
                        .filter { !it.at.isBefore(window.since) }
                }
            }
    }
}

/** How many days before its date an event comes back up in la gazette (règle 2). */
const val RESURFACE_DAYS = 3L

/** An event comes back up at 8 h, 3 days before its date (règle 2). */
private val RESURFACE_TIME = java.time.LocalTime.of(8, 0)

/**
 * When the card of [event] stands in la gazette: when it was planned, then, from 8 h three days before
 * its date, at that time: the same card comes back up (règle 2: « la carte remonte », never a second
 * one). An event planned in those 3 days stays where it was planned.
 */
fun feedEventAt(event: Event, now: Instant): Instant {
    val planned = event.createdAt ?: Instant.EPOCH
    val back = event.date.minusDays(RESURFACE_DAYS).atTime(RESURFACE_TIME).atZone(FAMILY_ZONE).toInstant()
    return if (!now.isBefore(back) && planned.isBefore(back)) back else planned
}

/**
 * How many days are left before [event] when its card stands come back up ([at] after its creation,
 * feedEventAt), from 0 to 3; null for a card where it was planned (BUG-1, 21/12).
 */
fun comingBackInDays(event: Event, at: Instant, today: LocalDate): Long? {
    val planned = event.createdAt ?: return null
    if (!at.isAfter(planned)) return null
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, event.date)
    return days.takeIf { it in 0..RESURFACE_DAYS }
}

/** The events of the fil: with their creation time, and not one of a series. */
fun newEvents(events: List<Event>): List<Event> = events.filter { it.createdAt != null && it.seriesId == null }

/** An event for a few members (a « coup de main », récit 129 bis) only reaches those named in la gazette. */
fun isForMe(event: Event, meId: String): Boolean =
    event.target !is EventTarget.ForMembers || meId in (event.target as EventTarget.ForMembers).memberIds

/**
 * The day the card shows. An event dated more than a year ago is an anniversary typed with its first
 * date (« Anniversaire de … » on the birth date, retour d'essai 20/11): it shows its next return,
 * and « Je viens » stays hidden since the event itself is past.
 */
fun feedEventDay(event: Event, today: LocalDate): LocalDate =
    if (event.date.isBefore(today.minusYears(1))) nextBirthday(event.date, today) else event.date

/** The day name of the date block (prototype: « SAM » in red) and its number. */


class EventFeedCard(
    val event: Event,
    /** I have not answered yet: « Je viens » shows while the event is to come. */
    val canAnswer: Boolean,
    private val rsvps: RsvpRepository?,
    private val comments: EventCommentRepository?,
    /** Where it stands in la gazette (feedEventAt): when planned, or 3 days before. */
    override val at: Instant = event.createdAt ?: Instant.EPOCH,
) : FeedCard {
    override val key: String = "event:${event.id}"
    override val authorId: String = event.authorId

    /** J'aime on its thread; its comments stay those of the event (récit 28), off with them. */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), own = comments?.let { EventOwnComments(it, event.id) }, commentable = false)

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val day = feedEventDay(event, context.today)
        // GAZ-109: what I have just answered stays on the tile, dark, and can still be changed.
        var answered by remember(event.id) { mutableStateOf<RsvpStatus?>(null) }
        val failed = stringResource(R.string.rsvp_send_failed)
        val scope = rememberCoroutineScope()
        val author = context.member(event.authorId)
        val dayLabel = dayShortLabel(day, context.today)
        // The « ticket » v2 (spec-tuiles-gazette-v2 §3, §5, 04/12): who in the band, the title once, in the body.
        GazetteMemberTicket(
            member = author,
            name = author?.firstName ?: event.authorName,
            subtitle = when (val days = comingBackInDays(event, at, context.today)) {
                // BUG-1 (21/12): a card come back up 3 days before says when it is, not « a planifié · 8 h ».
                null -> stringResource(R.string.feed_action_planned_event) + " · " + formatTime(at.atZone(FAMILY_ZONE).toLocalTime())
                0L -> stringResource(R.string.feed_event_coming_today)
                1L -> stringResource(R.string.feed_event_coming_tomorrow)
                else -> pluralStringResource(R.plurals.feed_event_coming_in, days.toInt(), days.toInt())
            },
            emoji = fr.familia.app.core.ui.Picto.Calendar.emoji,
            onOpen = { navigation.onOpenEvent(event.id) },
        ) {
            Text(event.title, style = GazettePostStyle.copy(fontWeight = FontWeight.Bold), maxLines = usefulTextMaxLines(), overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(event.time?.let { "$dayLabel · ${formatTime(it)}" } ?: dayLabel, event.place?.trim()?.takeIf { it.isNotEmpty() }).joinToString(" · "),
                color = LocalGazettePalette.current.text,
                fontSize = FamSize.Text,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 4.dp),
            )
            if ((canAnswer || answered != null) && !context.readOnly && rsvps != null && !event.date.isBefore(context.today)) {
                // AUDIT-3 (17/12): « Je viens » · « Peut-être » · « Non », the buttons of the page of the event.
                RsvpChoices(answered, modifier = Modifier.padding(top = 8.dp), onChoose = { status ->
                    val before = answered
                    answered = status
                    scope.launch {
                        try {
                            rsvps.setRsvp(event.id, context.me.id, status, context.me.id)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            answered = before
                            AppMessages.say(failed)
                        }
                    }
                })
            }
        }
    }
}
