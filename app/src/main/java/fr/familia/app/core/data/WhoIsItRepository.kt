package fr.familia.app.core.data

import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.model.WhoIsItVerdicts
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** « Qui est-ce ? » (PRD, récits 43 et 131). See docs/data-model.md. */
interface WhoIsItRepository {
    /** The latest photos, newest first, updated live. */
    fun observeLatest(count: Int): Flow<List<WhoIsItPost>>

    /** The photos whose reveal is at [since] or later, those still to come included, updated live. */
    fun observeRevealSince(since: Instant): Flow<List<WhoIsItPost>>

    /** One photo; null once removed. */
    fun observePost(id: String): Flow<WhoIsItPost?>

    /** The answer; null while it cannot be read yet (not revealed, unless one is its author) or not written. */
    fun observeAnswer(id: String): Flow<WhoIsItAnswer?>

    /** How its author judged what was said of the faces; read as the answer is, empty before. */
    fun observeVerdicts(id: String): Flow<WhoIsItVerdicts>

    /**
     * Every guess, once revealed, or at once by the author of a photo with faces; else empty. A listener refused before the reveal stays closed:
     * listen again once revealed.
     */
    fun observeGuesses(id: String): Flow<List<WhoIsItGuess>>

    /** My own guess, readable at any time; null before I answer. */
    fun observeMyGuess(id: String, memberId: String): Flow<WhoIsItGuess?>

    fun newPostId(): String

    /** Writes the photo and its answer, once the files are in Storage. Server time set here. */
    suspend fun publish(post: WhoIsItPost, answer: WhoIsItAnswer)

    /** Its author corrects the hint and the answer, and judges the guesses, at any time; null leaves that one as it is. */
    suspend fun correct(id: String, hint: String?, answer: WhoIsItAnswer?, verdicts: WhoIsItVerdicts? = null)

    /** The guess of [guess.memberId], given or changed until the reveal. */
    suspend fun guess(id: String, guess: WhoIsItGuess)

    /** Its author moves the reveal, until it is revealed: [at], or now (server time) when null. */
    suspend fun setRevealAt(id: String, at: Instant?)

    /** Its author ticks or unticks « Dévoiler plus tôt si tout le monde a répondu ». */
    suspend fun setRevealEarly(id: String, early: Boolean)

    suspend fun delete(id: String)
}
