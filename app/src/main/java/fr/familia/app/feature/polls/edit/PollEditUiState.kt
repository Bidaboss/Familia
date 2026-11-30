package fr.familia.app.feature.polls.edit

import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Poll

/** A group to tick at once: the whole family (null label), or one household. */
data class AskShortcut(val label: String?, val memberIds: Set<String>)

/** One household of the « Qui répond ? » list. */
data class AskGroup(val name: String, val members: List<Member>)

sealed interface PollEditUiState {
    data object Loading : PollEditUiState

    /** A child, or a member no longer in the family: they do not ask. */
    data object Unavailable : PollEditUiState

    data class Editing(
        val form: PollForm,
        val groups: List<AskGroup>,
        val shortcuts: List<AskShortcut>,
        val errors: Set<PollFormError> = emptySet(),
        val hasChanges: Boolean = false,
        val isSaving: Boolean = false,
        val saveFailed: Boolean = false,
        /** Asked from this event: « Pour : <titre> · <date> » and the motives of the event. */
        val forEvent: PollEvent? = null,
        /** « Modifier le sondage » (récit 127): what was already answered; null for a new poll. */
        val modify: PollModify? = null,
        /** « Chez un foyer » of a « coup de main » (récit 129 bis): mine first. */
        val households: List<Household> = emptyList(),
        /** The kinds I may ask: a child with the app only has the coup de main (PRODUIT, 30/11). */
        val kinds: List<Poll.Kind> = Poll.Kind.entries,
    ) : PollEditUiState

    /** Sent (or queued until the network is back): the screen closes. */
    data object Done : PollEditUiState

    /** « Supprimer le sondage » from « Modifier »: the screen and the poll's page close. */
    data object Deleted : PollEditUiState
}

/**
 * A poll being modified: how many of those asked already answered, and for each option kept (its
 * stored text) its yes and maybe. Once someone answered, [locked]: the question no longer changes.
 */
data class PollModify(
    val answered: Int,
    val asked: Int,
    val counts: Map<String, OptionCount> = emptyMap(),
) {
    val locked: Boolean get() = answered > 0
}

/** The yes and maybe of one option (for a free poll, its votes in [yes]). */
data class OptionCount(val yes: Int, val maybe: Int = 0)
