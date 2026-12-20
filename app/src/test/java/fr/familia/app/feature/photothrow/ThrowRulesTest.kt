package fr.familia.app.feature.photothrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Écran C: a push up throws; with several rounds, the line of the push picks one. */
class ThrowRulesTest {

    private val rounds = ThrowRules.roundCenters(3, round = 200f, gap = 40f)

    @Test
    fun `the rounds sit in a row centered on the photo`() {
        assertEquals(listOf(-240f, 0f, 240f), rounds)
        assertEquals(listOf(0f), ThrowRules.roundCenters(1, 200f, 40f))
    }

    @Test
    fun `a push too short, sideways or down throws nothing`() {
        assertNull(ThrowRules.aimed(0f, -50f, rounds, 900f, minUp = 150f))
        assertNull(ThrowRules.aimed(400f, 10f, rounds, 900f, minUp = 150f))
        assertNull(ThrowRules.aimed(0f, -400f, emptyList(), 900f, minUp = 150f))
    }

    @Test
    fun `one round, any push up reaches it`() {
        assertEquals(0, ThrowRules.aimed(-300f, -200f, listOf(0f), 900f, minUp = 150f))
    }

    @Test
    fun `several rounds, the line of the push picks the nearest`() {
        assertEquals(1, ThrowRules.aimed(5f, -300f, rounds, 900f, minUp = 150f))
        assertEquals(0, ThrowRules.aimed(-80f, -300f, rounds, 900f, minUp = 150f))
        assertEquals(2, ThrowRules.aimed(90f, -300f, rounds, 900f, minUp = 150f))
    }
}

/** Écran A: « ✨ Lancer » comes at the 5th quick touch, or at once with TalkBack. */
class ThrowSecretTest {

    @Test
    fun `five quick touches show the button and start a rain`() {
        val secret = ThrowSecret(talkBack = false)
        listOf(0L, 200L, 400L, 600L).forEach { secret.onTouch(it) }
        assertEquals(false, secret.shown)
        secret.onTouch(800L)
        assertEquals(true, secret.shown)
        assertEquals(1, secret.rains)
    }

    @Test
    fun `slow touches never show it`() {
        val secret = ThrowSecret(talkBack = false)
        (0 until 10).forEach { secret.onTouch(it * 1_000L) }
        assertEquals(false, secret.shown)
    }

    @Test
    fun `with TalkBack it is always there`() {
        assertEquals(true, ThrowSecret(talkBack = true).shown)
    }
}
