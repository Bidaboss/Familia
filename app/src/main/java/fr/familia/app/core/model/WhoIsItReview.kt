package fr.familia.app.core.model

/*
 * Its author judges what the family said of each face (30/12), before the reveal: « answer/verdicts »
 * in docs/data-model.md. Nobody else reads it before the date.
 */

/** Per face, whether each thing said ([saidKey]) is right; [ASKED] is for a face its author did not know. */
typealias WhoIsItVerdicts = Map<Int, Map<String, Boolean>>

/** True: its name is one the family gave. False: « Personne ne sait ». */
const val ASKED = "?"

/** What was said, whoever said it and however they typed it; null for « Je ne connais pas ». The server has the same (whoIsItReveal.ts). */
fun WhoIsItName.saidKey(): String? = when {
    name.isBlank() -> null
    !personId.isNullOrEmpty() -> "p:$personId"
    else -> "t:" + whoIsItPlain(name).ifEmpty { name.trim() }
}

/** The same answer of one or several people; [right] is null while its author has to decide. */
data class WhoIsItSaid(val key: String, val name: WhoIsItName, val by: List<String>, val right: Boolean?)

/** One face for its author: [asked], they did not know it, and [name] is then the one they kept. */
data class WhoIsItFaceReview(
    val name: WhoIsItName,
    val said: List<WhoIsItSaid>,
    val asked: Boolean = false,
    /** « Personne ne sait ». */
    val nobody: Boolean = false,
) {
    /** The answer kept for a face its author did not know. */
    val kept: String? get() = if (asked) name.saidKey() else null

    /** What is left to decide: one choice for a face to name, one per answer for the others. */
    val left: Int
        get() = said.count { it.right == null }.let { if (asked) it.coerceAtMost(1) else it }

    /** « Trouvé grâce à Inès et Jules ». */
    val thanksTo: List<String> get() = kept?.let { key -> said.firstOrNull { it.key == key }?.by }.orEmpty()
}

/**
 * The faces with what was said of them, the most given first. Without a verdict, a name of the list
 * is proposed right or wrong when the true one comes from the list too; a free text is for the author.
 */
fun whoIsItReview(answer: WhoIsItAnswer, guesses: List<WhoIsItGuess>, verdicts: WhoIsItVerdicts): List<WhoIsItFaceReview> =
    answer.names.mapIndexed { face, name ->
        val judged = verdicts[face].orEmpty()
        val asked = name.name.isBlank() || ASKED in judged
        val kept = name.saidKey()
        val said = saidOf(face, guesses).map { (key, given) ->
            val proposed = when {
                asked -> if (kept == null) null else key == kept
                key == kept -> true
                name.personId != null && given.first().second.personId != null -> false
                else -> null
            }
            WhoIsItSaid(key, given.first().second, given.map { it.first }, judged[key] ?: proposed)
        }
        WhoIsItFaceReview(name, said.sortedByDescending { it.by.size }, asked, nobody = asked && judged[ASKED] == false)
    }

/** What was said of [face], by key: the first name of each and what they wrote. */
private fun saidOf(face: Int, guesses: List<WhoIsItGuess>): Map<String, List<Pair<String, WhoIsItName>>> =
    guesses.mapNotNull { guess -> guess.names.getOrNull(face)?.let { name -> name.saidKey()?.let { Triple(it, guess.name, name) } } }
        .groupBy({ it.first }, { it.second to it.third })

/** What its author holds: the names and how they judge the answers. */
data class WhoIsItSheet(val answer: WhoIsItAnswer, val verdicts: WhoIsItVerdicts) {

    fun review(guesses: List<WhoIsItGuess>): List<WhoIsItFaceReview> = whoIsItReview(answer, guesses, verdicts)

    /** « ✓ » or « ✕ » on an answer. */
    fun judge(face: Int, key: String, right: Boolean): WhoIsItSheet =
        copy(verdicts = verdicts + (face to verdicts[face].orEmpty() + (key to right)))

    /** « Retenir » the answer [key] of a face its author did not know, or « Personne ne sait » (null). */
    fun keep(face: Int, key: String?, guesses: List<WhoIsItGuess>): WhoIsItSheet {
        val said = saidOf(face, guesses)
        val name = key?.let { said[it]?.first()?.second } ?: WhoIsItName.Unknown
        val names = answer.names.mapIndexed { i, before -> if (i == face) name else before }
        return WhoIsItSheet(
            answer.copy(who = whoIsItSummary(names), names = names),
            verdicts + (face to said.keys.associateWith { it == key } + (ASKED to (name.name.isNotBlank()))),
        )
    }

    /** Another name for a face: its answers are to judge again. */
    fun rename(names: List<WhoIsItName>): WhoIsItSheet =
        WhoIsItSheet(answer.copy(who = whoIsItSummary(names), names = names), verdicts.filterKeys { names.getOrNull(it) == answer.names.getOrNull(it) })

    /** Something said has no verdict written, a proposed one included: the early reveal waits for it. */
    fun pending(guesses: List<WhoIsItGuess>): Boolean =
        answer.names.indices.any { face -> saidOf(face, guesses).keys.any { it !in verdicts[face].orEmpty() } }

    /** « Valider les réponses »: what was proposed is written too. */
    fun settled(guesses: List<WhoIsItGuess>): WhoIsItSheet = copy(
        verdicts = verdicts + review(guesses).mapIndexedNotNull { face, review ->
            val judged = review.said.mapNotNull { said -> said.right?.let { said.key to it } }
            if (judged.isEmpty()) null else face to verdicts[face].orEmpty() + judged
        },
    )
}
