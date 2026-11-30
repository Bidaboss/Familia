package fr.familia.app.feature.polls.list

import fr.familia.app.core.model.Poll

/** One card of the list. */
data class PollRow(
    val poll: Poll,
    val authorName: String,
    val isMine: Boolean,
    val isOpen: Boolean,
    /** I still have to answer for myself. */
    val meToAnswer: Boolean,
    /** My children asked who have no answer yet. */
    val childrenToAnswer: List<String>,
    /** I am asked myself (« Ta réponse est envoyée » once answered). */
    val meAsked: Boolean = false,
    val answeredCount: Int,
    val askedCount: Int,
    /** The options in the lead, once it is closed. */
    val leaders: List<Int>,
) {
    /** Someone of mine has still to answer: in « À répondre ». */
    val needsAnswer: Boolean get() = isOpen && (meToAnswer || childrenToAnswer.isNotEmpty())
}

sealed interface PollsUiState {
    data object Loading : PollsUiState
    data object Error : PollsUiState

    data class Success(
        /** Those I still have to answer first, then the others, newest first. */
        val open: List<PollRow>,
        val closed: List<PollRow>,
        val canAsk: Boolean,
    ) : PollsUiState {
        val isEmpty: Boolean get() = open.isEmpty() && closed.isEmpty()

        /** « À répondre » (maquette liste-sondages, 30/11): the open ones still waiting for me or my children. */
        val toAnswer: List<PollRow> get() = open.filter { it.needsAnswer }

        /** « En cours »: the open ones where all of mine have answered. */
        val ongoing: List<PollRow> get() = open.filterNot { it.needsAnswer }
    }
}
