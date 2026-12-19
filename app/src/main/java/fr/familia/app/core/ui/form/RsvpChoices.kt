package fr.familia.app.core.ui.form

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.model.RsvpStatus

/**
 * « Je viens » · « Peut-être » · « Non » (AUDIT-3, 17/12): the same three words everywhere an event is
 * answered (À la une, the gazette, the page of the event). Since AUDIT-3 of 19/12 on one line,
 * [FamAnswerSegment]: three parts in a track of 56, the chosen one dark, stacked when a word no longer
 * fits. [who] is read by TalkBack before the answer (« Noé : Je viens ») when the answer is for someone
 * in a list.
 */
@Composable
fun RsvpChoices(
    chosen: RsvpStatus?,
    onChoose: (RsvpStatus) -> Unit,
    modifier: Modifier = Modifier,
    who: String? = null,
    enabled: Boolean = true,
) {
    val statuses = RsvpStatus.entries
    val words = statuses.map { stringResource(it.wordRes()) }
    val labels = statuses.map { status ->
        val spoken = stringResource(status.spokenRes())
        if (who != null) stringResource(R.string.rsvp_chip_description, who, spoken) else spoken
    }
    FamAnswerSegment(
        words = words,
        chosen = chosen?.let(statuses::indexOf),
        onChoose = { onChoose(statuses[it]) },
        modifier = modifier,
        labels = labels,
        enabled = enabled,
    )
}

/** The word on the button: « Je viens », « Peut-être », « Non ». */
@StringRes
fun RsvpStatus.wordRes(): Int = when (this) {
    RsvpStatus.Yes -> R.string.rsvp_short_yes
    RsvpStatus.Maybe -> R.string.rsvp_maybe
    RsvpStatus.No -> R.string.rsvp_short_no
}

/** What TalkBack reads: « Je viens », « Peut-être », « Je ne viens pas ». */
@StringRes
fun RsvpStatus.spokenRes(): Int = when (this) {
    RsvpStatus.Yes -> R.string.rsvp_yes
    RsvpStatus.Maybe -> R.string.rsvp_maybe
    RsvpStatus.No -> R.string.rsvp_no
}
