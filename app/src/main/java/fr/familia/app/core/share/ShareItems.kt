package fr.familia.app.core.share

import fr.familia.app.core.data.familyToday
import fr.familia.app.core.ui.elide
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripKind
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import fr.familia.app.core.photo.PhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import fr.familia.app.core.model.GoodNews
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import fr.familia.app.R
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Poll
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.formatDay
import fr.familia.app.core.ui.formatTime
import java.time.LocalDate
import java.util.Locale

/*
 * What each item says once shared (PRD, récit 31). Nothing hidden goes out: no « qui vient », no
 * note, no answer of a poll, no reservation. Only what the image shows and the link.
 */

private fun lower(text: String) = text.replaceFirstChar { it.lowercase(Locale.FRANCE) }

/** « Samedi 21 novembre à 12 h 30 », or the day alone. */
private fun eventWhen(context: Context, event: Event, today: LocalDate): String {
    val day = formatDay(event.date, today)
    return event.time?.let { context.getString(R.string.share_when_time, day, formatTime(it)) } ?: day
}

fun eventShare(context: Context, event: Event, today: LocalDate = familyToday()): ShareContent {
    val day = eventWhen(context, event, today)
    val place = event.place?.takeIf { it.isNotBlank() }
    val text = if (place != null) {
        context.getString(R.string.share_event_text_place, event.title, lower(day), place)
    } else {
        context.getString(R.string.share_event_text, event.title, lower(day))
    }
    // On the image (carte C1): the date in the disc, then the hour and the place, one line each.
    val lines = listOfNotNull(
        event.time?.let { context.getString(R.string.share_card_time, formatTime(it)) },
        place?.let { context.getString(R.string.share_card_place, it) },
    )
    return ShareContent(event.title, lines, text, shareLink(ShareKind.Event, event.id), festiveDate = event.date)
}

/** A poll (récit 141, carte 1): the question alone, never its answers nor its results. */
fun pollShare(context: Context, poll: Poll): ShareContent = ShareContent(
    title = poll.question,
    lines = listOf(context.getString(R.string.share_poll_line)),
    text = context.getString(R.string.share_poll_text, poll.question),
    link = shareLink(ShareKind.Poll, poll.id),
    square = SquareCard(
        tag = context.getString(R.string.share_poll_tag),
        icon = "🗳️",
        body = context.getString(R.string.share_poll_card_line),
        button = context.getString(R.string.share_poll_button),
        look = PollLook,
    ),
)

/** A birthday, without the member's photo in this first version: a child's photo needs EXPERT-2. */
fun birthdayShare(context: Context, birthday: Birthday, today: LocalDate = familyToday()): ShareContent {
    val name = birthday.member.firstName
    val age = context.resources.getQuantityString(R.plurals.birthday_age, birthday.age, birthday.age)
    val day = formatDay(birthday.date, today)
    return ShareContent(
        title = birthdayTitle(context, name),
        lines = listOf(context.getString(R.string.share_card_birthday_line, age)),
        text = elide(context.getString(R.string.share_birthday_text, name, age, lower(day))),
        link = shareLink(ShareKind.Birthday, birthday.member.id),
        festiveDate = birthday.date,
        birthday = true,
    )
}

/** « Anniversaire d'Inès » before a vowel or a silent h, « Anniversaire de Noé » otherwise. */
internal fun birthdayTitle(context: Context, name: String): String =
    context.getString(if (elides(name)) R.string.share_card_birthday_of_vowel else R.string.planning_birthday_of, name)

/** French elides « de » before a vowel, and before an h, which is silent in almost every first name. */
internal fun elides(name: String): Boolean =
    name.trim().firstOrNull()?.lowercaseChar()?.let { first ->
        java.text.Normalizer.normalize(first.toString(), java.text.Normalizer.Form.NFD).first() in "aeiouyh"
    } ?: false

/**
 * A trip: its title and its dates only. Neither the participants, the steps, the arrivals nor the
 * album go out. The image (partage d'un voyage v1, 03/12) shows the photo of the trip when
 * [tripCoverAllowed] said yes ([photo]), else the blue globe, the same for every trip.
 */
fun tripShare(context: Context, trip: Trip, today: LocalDate = familyToday(), photo: Bitmap? = null): ShareContent {
    val start = lower(formatDay(trip.startDate, today))
    val dates = if (trip.startDate == trip.endDate) {
        context.getString(R.string.trip_dates_one_day, start)
    } else {
        context.getString(R.string.trip_dates, start, lower(formatDay(trip.endDate, today)))
    }
    return ShareContent(
        title = trip.title,
        lines = listOf(tripCardDates(trip.startDate, trip.endDate)),
        text = context.getString(R.string.share_trip_text, trip.title, lower(dates)),
        link = shareLink(ShareKind.Trip, trip.id),
        photo = photo,
        tripTag = context.getString(if (trip.kind == TripKind.Cruise) R.string.share_trip_tag_cruise else R.string.share_trip_tag_trip),
    )
}

/** A good news: whose it is and its text; [photo] only once [goodNewsPhotoAllowed] said yes (carte EXPERT-2). The text keeps « Actualité de … ». */
fun goodNewsShare(context: Context, news: GoodNews, whoseName: String, photo: Bitmap? = null): ShareContent {
    val title = elide(context.getString(R.string.share_goodnews_title, whoseName))
    val text = news.text.trim()
    val excerpt = if (text.length > SHARE_EXCERPT_MAX) text.take(SHARE_EXCERPT_MAX).trimEnd() + "…" else text
    return ShareContent(
        title = title,
        lines = listOf(excerpt),
        text = context.getString(R.string.share_goodnews_text, title, excerpt),
        link = shareLink(ShareKind.GoodNews, news.id),
        photo = photo,
        // Récit 141, cartes 2 et 3: the photo full frame when [photo] may go out (EXPERT-2), else bordeaux to orange.
        square = SquareCard(
            tag = context.getString(R.string.share_goodnews_tag),
            icon = "🥳",
            body = excerpt,
            button = context.getString(R.string.share_goodnews_button),
            look = GoodNewsLook,
            title = context.getString(if (elides(whoseName)) R.string.share_goodnews_card_title_vowel else R.string.share_goodnews_card_title, whoseName),
        ),
    )
}

/**
 * « Mes envies » of [beneficiaryName] (récit 31, partie 2): the name and the link only. No item, no
 * reservation, no part and no name of a giver goes out: whoever opens the link sees what the rules
 * let them read, in the app. [title] and [text] are the strings of [wishesShare].
 */
fun wishesShareContent(listId: String, title: String, text: String, square: SquareCard? = null): ShareContent =
    ShareContent(title = title, lines = emptyList(), text = text, link = shareLink(ShareKind.List, listId), square = square)

/** Récit 141, carte 4: violet to orange, « Les envies de … », « Sa liste est dans Familia »; no wish, no reservation. */
fun wishesShare(context: Context, listId: String, beneficiaryName: String): ShareContent {
    val title = elide(context.getString(R.string.gift_wishes_of, beneficiaryName))
    val square = SquareCard(
        tag = context.getString(R.string.share_wishes_tag),
        icon = "🎁",
        body = context.getString(R.string.share_wishes_card_line),
        button = context.getString(R.string.share_wishes_button),
        look = WishesLook,
        title = elide(context.getString(R.string.share_wishes_card_title, beneficiaryName)),
    )
    return wishesShareContent(listId, title, elide(context.getString(R.string.share_wishes_text, beneficiaryName)), square)
}

/** Enough of a good news to read on the image and in the message: the rest is in Familia. */
private const val SHARE_EXCERPT_MAX = 160

/**
 * The photo at [path], made small enough for the 1080 px image of a share, or null: the share
 * then goes without it rather than not at all.
 */
suspend fun sharePhoto(storage: PhotoStorage?, path: String): Bitmap? {
    val bytes = storage?.bytes(path) ?: return null
    return withContext(Dispatchers.Default) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1080) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** Opens the share sheet for [content], or says that the phone has no app to share with. */
fun share(context: Context, content: ShareContent) {
    if (!shareContent(context, content, context.getString(R.string.share_chooser))) {
        AppMessages.say(context, R.string.share_no_app)
    }
}

/** « Partager » in a top bar or on a row, 56 dp like every target of the app. Stateless. */
@Composable
fun ShareButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(56.dp)) {
        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.share_button))
    }
}
