package fr.familia.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the author judges what was said of each face (30/12), with fictional people. */
class WhoIsItReviewTest {

    private val jeanne = WhoIsItName("Mamie Jeanne", "k1")
    private val louis = WhoIsItName("Papi Louis", "k2")
    private val marcel = WhoIsItName("Oncle Marcel", "k3")
    private fun answer(vararg names: WhoIsItName) = WhoIsItAnswer(whoIsItSummary(names.toList()), 1961, names = names.toList())
    private fun guess(id: String, vararg names: WhoIsItName) = WhoIsItGuess(id, id, whoIsItSummary(names.toList()), null, names.toList())

    /** The same examples as firebase/functions/test/whoIsItReveal.test.ts: the server reads these keys. */
    @Test
    fun `the keys are the ones of the server`() {
        assertEquals("p:kin1", WhoIsItName("Mamie Jeanne", "kin1").saidKey())
        assertEquals("t:la maman de zoe", WhoIsItName("  La maman  de Zoé ! ").saidKey())
        assertEquals("t:sa s ur", WhoIsItName("Sa sœur").saidKey())
        assertEquals("t:???", WhoIsItName("???").saidKey())
        assertNull(WhoIsItName("  ").saidKey())
    }

    @Test
    fun `the same answer is one line with everyone who gave it, « Je ne connais pas » is none`() {
        val review = whoIsItReview(
            answer(jeanne),
            listOf(guess("Inès", jeanne), guess("Lou", jeanne), guess("Noé", WhoIsItName.Unknown), guess("Jules", WhoIsItName("La maman de Paul"))),
            emptyMap(),
        ).single()
        assertEquals(listOf(listOf("Inès", "Lou"), listOf("Jules")), review.said.map { it.by })
        // Someone of the list on both sides: proposed right. A free text: for the author.
        assertEquals(listOf(true, null), review.said.map { it.right })
        assertEquals(1, review.left)
    }

    @Test
    fun `someone else of the list is proposed wrong, and the author may think otherwise`() {
        val guesses = listOf(guess("Inès", louis))
        assertEquals(false, whoIsItReview(answer(jeanne), guesses, emptyMap()).single().said.single().right)
        val judged = whoIsItReview(answer(jeanne), guesses, mapOf(0 to mapOf("p:k2" to true)))
        assertEquals(true, judged.single().said.single().right)
    }

    @Test
    fun `a guess from an older app names no face`() {
        val review = whoIsItReview(answer(jeanne, louis), listOf(WhoIsItGuess("Inès", "Inès", "Jeanne", null)), emptyMap())
        assertTrue(review.all { it.said.isEmpty() && it.left == 0 })
    }

    @Test
    fun `a face the author does not know takes the name they keep, thanks to those who gave it`() {
        val guesses = listOf(guess("Inès", marcel), guess("Jules", marcel), guess("Noé", WhoIsItName("Un ami de Papi")))
        val before = WhoIsItSheet(answer(WhoIsItName.Unknown), emptyMap())
        val open = before.review(guesses).single()
        assertTrue(open.asked)
        assertEquals(1, open.left)

        val kept = before.keep(0, "p:k3", guesses)
        assertEquals(marcel, kept.answer.names.single())
        assertEquals("Oncle Marcel", kept.answer.who)
        val review = kept.review(guesses).single()
        assertTrue(review.asked)
        assertEquals("p:k3", review.kept)
        assertEquals(listOf(true, false), review.said.map { it.right })
        assertEquals(0, review.left)
        assertEquals(listOf("Inès", "Jules"), review.thanksTo)

        // Another one after all, then nobody.
        assertEquals(WhoIsItName("Un ami de Papi"), kept.keep(0, "t:un ami de papi", guesses).answer.names.single())
        val nobody = kept.keep(0, null, guesses)
        assertEquals(WhoIsItName.Unknown, nobody.answer.names.single())
        assertEquals(0, nobody.review(guesses).single().left)
        assertTrue(nobody.review(guesses).single().nobody)
        // Someone answers afterwards: to decide again.
        assertEquals(1, nobody.review(guesses + guess("Lou", louis)).single().left)
    }

    @Test
    fun `validating writes what was proposed too, so the server waits for nothing`() {
        val guesses = listOf(guess("Inès", jeanne), guess("Lou", louis))
        val sheet = WhoIsItSheet(answer(jeanne), emptyMap())
        assertTrue(sheet.pending(guesses))
        val done = sheet.settled(guesses)
        assertEquals(mapOf(0 to mapOf("p:k1" to true, "p:k2" to false)), done.verdicts)
        assertEquals(false, done.pending(guesses))
    }

    @Test
    fun `another name for a face forgets how its answers were judged`() {
        val sheet = WhoIsItSheet(answer(jeanne, louis), mapOf(0 to mapOf("t:rosie" to true), 1 to mapOf("p:k2" to true)))
        val renamed = sheet.rename(listOf(marcel, louis))
        assertEquals(listOf(marcel, louis), renamed.answer.names)
        assertEquals(mapOf(1 to mapOf("p:k2" to true)), renamed.verdicts)
    }
}
