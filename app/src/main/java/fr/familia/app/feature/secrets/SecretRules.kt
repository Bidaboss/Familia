package fr.familia.app.feature.secrets

import java.time.LocalDate
import java.time.Month
import kotlin.math.sqrt

/**
 * What falls on the Accueil after a shake (récit 159 ter): confetti on the day of a birthday of the
 * family, otherwise the season (snowflakes in winter, leaves in autumn, bubbles in summer, petals
 * in spring).
 */
enum class RainKind(val emoji: String) {
    Snow("❄️"),
    Leaves("🍂"),
    Bubbles("🫧"),
    Petals("🌸"),
    Confetti("🎉"),
}

/**
 * What a shake of the Accueil plays, chosen by the admin principal in Administration › Surprises
 * cachées (config/app.shakeShow). The Santa Claus on his unicorn by default (l'admin, 21/12).
 */
enum class ShakeShowChoice(val key: String) {
    Santa("santa"),
    Season("season"),
    ;

    companion object {
        fun fromKey(key: String?): ShakeShowChoice = entries.firstOrNull { it.key == key } ?: Santa
    }
}

/** The rain of [day]; [birthdayToday]: someone of the family has their birthday that day. */
fun rainKind(day: LocalDate, birthdayToday: Boolean): RainKind = when {
    birthdayToday -> RainKind.Confetti
    day.month in setOf(Month.DECEMBER, Month.JANUARY, Month.FEBRUARY) -> RainKind.Snow
    day.month in setOf(Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER) -> RainKind.Leaves
    day.month in setOf(Month.JUNE, Month.JULY, Month.AUGUST) -> RainKind.Bubbles
    else -> RainKind.Petals
}

/**
 * Tells a shake from the moves of a phone in the hand: [hits] readings of the accelerometer above
 * [thresholdG] times the gravity within [windowMs]. A walk or a phone put on the table stays under.
 */
class ShakeDetector(
    private val thresholdG: Float = 2.4f,
    private val windowMs: Long = 700,
    private val hits: Int = 3,
) {
    private val times = ArrayDeque<Long>()

    /** One reading (m/s² on the three axes) at [timeMs]; true when it completes a shake. */
    fun onReading(timeMs: Long, x: Float, y: Float, z: Float): Boolean {
        val g = sqrt(x * x + y * y + z * z) / GRAVITY
        if (g < thresholdG) return false
        times.addLast(timeMs)
        while (times.isNotEmpty() && timeMs - times.first() > windowMs) times.removeFirst()
        if (times.size < hits) return false
        times.clear()
        return true
    }

    private companion object {
        const val GRAVITY = 9.81f
    }
}

/** What a shake gives. */
enum class ShakeOutcome { Surprise, Dizzy, Nothing }

/**
 * The rules of the shakes (récit 159 ter): a pause of [pauseMs] after each shake counted, one
 * surprise every [spacingMs] at most, and « Arrête, j'ai le tournis ! » once, at the [dizzyAfter]-th
 * shake counted before the next surprise is allowed.
 */
class ShakeGate(
    private val pauseMs: Long = 3_000,
    private val spacingMs: Long = 10_000,
    private val dizzyAfter: Int = 3,
) {
    private var lastCounted: Long? = null
    private var lastSurprise: Long? = null
    private var count = 0
    private var dizzyShown = false

    fun onShake(nowMs: Long): ShakeOutcome {
        lastCounted?.let { if (nowMs - it < pauseMs) return ShakeOutcome.Nothing }
        lastCounted = nowMs
        val surprise = lastSurprise
        if (surprise == null || nowMs - surprise >= spacingMs) {
            lastSurprise = nowMs
            count = 1
            dizzyShown = false
            return ShakeOutcome.Surprise
        }
        count++
        if (count >= dizzyAfter && !dizzyShown) {
            dizzyShown = true
            return ShakeOutcome.Dizzy
        }
        return ShakeOutcome.Nothing
    }
}

/** [needed] touches in a row, each within [gapMs] of the one before (5 touches on « Bonjour 👋 »). */
class TapCounter(private val needed: Int = 5, private val gapMs: Long = 700) {
    private var count = 0
    private var last: Long? = null

    /** A touch at [nowMs]; true at the [needed]-th, and the count starts again. */
    fun onTap(nowMs: Long): Boolean {
        count = if (last?.let { nowMs - it <= gapMs } == true) count + 1 else 1
        last = nowMs
        if (count < needed) return false
        count = 0
        last = null
        return true
    }
}
