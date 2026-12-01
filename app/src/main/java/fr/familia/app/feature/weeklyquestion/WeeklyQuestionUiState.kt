package fr.familia.app.feature.weeklyquestion

import fr.familia.app.core.model.WeeklyAnswer
import fr.familia.app.core.model.WeeklyQuestion
import java.time.Instant

sealed interface WeeklyQuestionUiState {
    data object Loading : WeeklyQuestionUiState

    /** No question yet (before Monday 30 November), or the one asked does not exist. */
    data object None : WeeklyQuestionUiState

    /**
     * [answers] are the others' real answers (no « Passer »), shown once [canSeeAnswers]: after
     * answering or passing, or for everyone from revealAt (avis [EXPERT] n° 8).
     */
    data class Success(
        val question: WeeklyQuestion,
        val myAnswer: WeeklyAnswer?,
        val answers: List<WeeklyAnswer>,
        val canSeeAnswers: Boolean,
        val now: Instant,
        val isBusy: Boolean = false,
        val failed: Boolean = false,
    ) : WeeklyQuestionUiState
}

/** A question answered or not, for the previews of the old challenges screen. */
internal fun previewWeeklyQuestion(answered: Boolean = true): WeeklyQuestionUiState.Success {
    val published = Instant.parse("2026-11-30T08:00:00Z")
    val question = WeeklyQuestion(
        "2026-11-30", "Ton meilleur souvenir avec quelqu'un de plus âgé de la famille ?", null,
        published, published.plusSeconds(48 * 3600), 3,
    )
    val others = listOf(
        WeeklyAnswer("ines", "Inès", "Les crêpes du dimanche chez Mamie.", false, published),
        WeeklyAnswer("noe", "Noé", "La pêche avec Papi, quand j'ai attrapé un gros poisson !", false, published),
    )
    return WeeklyQuestionUiState.Success(
        question = question,
        myAnswer = if (answered) WeeklyAnswer("jules", "Jules", "Le jardin de mon grand-père.", false, published) else null,
        answers = if (answered) others else emptyList(),
        canSeeAnswers = answered,
        now = published.plusSeconds(3600),
    )
}
