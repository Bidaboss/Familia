package fr.familia.app.core.ui.form

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.model.RsvpStatus

/**
 * « Je viens » · « Peut-être » · « Non » (AUDIT-3, 17/12): the same three words and the same buttons
 * everywhere an event is answered (the Accueil, Ma journée, the gazette, the page of the event). The
 * pills of the page of the event: the chosen one filled dark, the others with an edge, 56 dp, one
 * radio group, going to the line with large text. [who] is read by TalkBack before the answer
 * (« Moi : Je viens ») when the answer is for someone in a list.
 */
@Composable
fun RsvpChoices(
    chosen: RsvpStatus?,
    onChoose: (RsvpStatus) -> Unit,
    modifier: Modifier = Modifier,
    who: String? = null,
    enabled: Boolean = true,
) {
    ChipGroup(modifier) {
        RsvpStatus.entries.forEach { status ->
            val spoken = stringResource(status.spokenRes())
            FormChip(
                label = stringResource(status.wordRes()),
                selected = chosen == status,
                onClick = { onChoose(status) },
                description = if (who != null) stringResource(R.string.rsvp_chip_description, who, spoken) else spoken,
                enabled = enabled,
            )
        }
    }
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
