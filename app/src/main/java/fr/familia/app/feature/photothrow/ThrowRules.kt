package fr.familia.app.feature.photothrow

import kotlin.math.abs

/** The gesture of the throw (écran C), pure and tested. */
object ThrowRules {
    /**
     * The round aimed at when the finger lets the photo go after moving it by ([dragX], [dragY])
     * pixels, null when it did not go up enough ([minUp]). [roundXs]: the centers of the rounds,
     * from the center of the photo; [roundsAbove]: how far above the photo they are. One round:
     * any push up is enough. Several: the line of the push, carried up to the rounds, picks the
     * nearest.
     */
    fun aimed(dragX: Float, dragY: Float, roundXs: List<Float>, roundsAbove: Float, minUp: Float): Int? {
        if (roundXs.isEmpty() || -dragY < minUp) return null
        if (roundXs.size == 1) return 0
        val reach = dragX * (roundsAbove / -dragY)
        return roundXs.indices.minBy { abs(roundXs[it] - reach) }
    }

    /**
     * The centers of [count] rounds of [round] px spaced by [gap] px, in a row centered on 0.
     */
    fun roundCenters(count: Int, round: Float, gap: Float): List<Float> {
        val step = round + gap
        val first = -(count - 1) * step / 2f
        return List(count) { first + it * step }
    }
}

/** Where the throw is (écrans B, C, D, F of the maquette). */
sealed interface ThrowStep {
    /** B: the permission, explained in a sentence before the window of Android. */
    data object Ask : ThrowStep

    /** C: the photo floats, the rounds come as the phones are found. */
    data object Looking : ThrowStep

    /** F: nobody found in 8 s. */
    data object Nobody : ThrowStep

    /** F: Bluetooth off, Nearby finds nobody (it no longer turns it on by itself). */
    data object BluetoothOff : ThrowStep

    /** D: the photo flies to [memberId]. */
    data class Flying(val memberId: String) : ThrowStep

    /** D: arrived, « Hop ! Lancée à … » for 3 s. */
    data class Thrown(val memberId: String) : ThrowStep

    /** The other phone went away before the photo arrived. */
    data class Missed(val memberId: String) : ThrowStep
}
