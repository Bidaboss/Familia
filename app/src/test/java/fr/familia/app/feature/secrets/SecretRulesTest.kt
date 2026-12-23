package fr.familia.app.feature.secrets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SecretRulesTest {

    @Test
    fun `the rain follows the season, confetti on a birthday`() {
        assertEquals(RainKind.Snow, rainKind(LocalDate.of(2026, 12, 19), birthdayToday = false))
        assertEquals(RainKind.Snow, rainKind(LocalDate.of(2027, 2, 28), birthdayToday = false))
        assertEquals(RainKind.Petals, rainKind(LocalDate.of(2027, 4, 2), birthdayToday = false))
        assertEquals(RainKind.Bubbles, rainKind(LocalDate.of(2027, 7, 14), birthdayToday = false))
        assertEquals(RainKind.Leaves, rainKind(LocalDate.of(2027, 10, 1), birthdayToday = false))
        assertEquals(RainKind.Confetti, rainKind(LocalDate.of(2027, 7, 14), birthdayToday = true))
    }

    @Test
    fun `a shake is three strong readings close together`() {
        val detector = ShakeDetector()
        val strong = 30f
        assertFalse(detector.onReading(0, strong, 0f, 0f))
        assertFalse(detector.onReading(100, 0f, 0f, 9.81f))
        assertFalse(detector.onReading(200, strong, 0f, 0f))
        assertTrue(detector.onReading(300, 0f, strong, 0f))
        // Counted once: the next reading starts again.
        assertFalse(detector.onReading(400, strong, 0f, 0f))
    }

    @Test
    fun `strong readings far apart are no shake, nor is the phone at rest`() {
        val detector = ShakeDetector()
        assertFalse(detector.onReading(0, 30f, 0f, 0f))
        assertFalse(detector.onReading(1_000, 30f, 0f, 0f))
        assertFalse(detector.onReading(2_000, 30f, 0f, 0f))
        repeat(20) { assertFalse(detector.onReading(3_000L + it * 50, 0f, 0f, 9.81f)) }
    }

    @Test
    fun `one surprise every 3 s, dizzy at the third shake in a row`() {
        val gate = ShakeGate()
        assertEquals(ShakeOutcome.Surprise, gate.onShake(0))
        assertEquals(ShakeOutcome.Nothing, gate.onShake(2_999)) // in the pause
        assertEquals(ShakeOutcome.Surprise, gate.onShake(3_000))
        assertEquals(ShakeOutcome.Dizzy, gate.onShake(6_000))
        // The count starts again.
        assertEquals(ShakeOutcome.Surprise, gate.onShake(9_000))
        assertEquals(ShakeOutcome.Surprise, gate.onShake(12_000))
        assertEquals(ShakeOutcome.Dizzy, gate.onShake(15_000))
    }

    @Test
    fun `shakes spread out are never dizzy`() {
        val gate = ShakeGate()
        listOf(0L, 5_000, 10_000, 15_000, 20_000, 60_000).forEach { assertEquals(ShakeOutcome.Surprise, gate.onShake(it)) }
    }

    @Test
    fun `a new shake starts the show again, the other secrets wait their turn`() {
        val stage = SecretStage()
        assertTrue(stage.play(SecretShow.Santa))
        val first = stage.run
        assertFalse(stage.play(SecretShow.Snore))
        assertEquals(first, stage.run)
        stage.replace(SecretShow.Santa)
        assertEquals(SecretShow.Santa, stage.show)
        assertEquals(first + 1, stage.run)
    }

    @Test
    fun `five quick touches on the logo, the count starts again after a wait`() {
        val taps = TapCounter()
        listOf(0L, 300, 600, 900).forEach { assertFalse(taps.onTap(it)) }
        assertTrue(taps.onTap(1_200))
        listOf(5_000L, 5_300, 5_600).forEach { assertFalse(taps.onTap(it)) }
        // Too slow: back to one.
        assertFalse(taps.onTap(7_000))
        listOf(7_300L, 7_600, 7_900).forEach { assertFalse(taps.onTap(it)) }
        assertTrue(taps.onTap(8_200))
    }

    @Test
    fun `Santa Claus by default, the season when the admin chose it`() {
        assertEquals(ShakeShowChoice.Santa, ShakeShowChoice.fromKey(null))
        assertEquals(ShakeShowChoice.Santa, ShakeShowChoice.fromKey("unknown"))
        assertEquals(ShakeShowChoice.Season, ShakeShowChoice.fromKey("season"))
        assertEquals(ShakeShowChoice.Santa, ShakeShowChoice.fromKey("santa"))
    }

    @Test
    fun `the nest never bounces`() {
        assertFalse(fr.familia.app.feature.defis.tree.DefiAnimal.NEST in BouncingAnimals)
        assertEquals(11, BouncingAnimals.size)
    }
}
