package fr.familia.app.feature.trips.trace

import fr.familia.app.feature.trips.TripTraceDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TraceStepsTest {
    private val lat = 45.7

    /** About 105 m east per step of [k], at this latitude. */
    private fun at(k: Int, minute: Int) = TracePoint(lat, 1.0 + k * 0.00135, minute)

    @Test
    fun `a stop of 15 minutes or more inside the day is a step, the ends are not`() {
        val points = listOf(
            at(0, 540), // Départ, 25 min before going: not a step.
            at(3, 565), at(4, 566), at(5, 567),
            at(6, 568), // 20 min there: step 1.
            at(9, 588), at(10, 589),
            at(11, 590), // 10 min there: not a step.
            at(14, 600), at(15, 601),
            at(16, 602), // Arrivée.
        )
        val summary = TraceSteps.summary(points)!!
        assertEquals(1, summary.steps.size)
        val step = summary.steps.single()
        assertEquals(568, step.from)
        assertEquals(588, step.to)
        assertEquals(0.63, step.kmBefore, 0.02)
        assertEquals(1.05, summary.kmToEnd, 0.02)
        assertEquals(1.68, summary.km, 0.02)
        assertEquals(540, summary.start.minute)
        assertEquals(602, summary.end.minute)
    }

    @Test
    fun `no point, no summary`() {
        assertNull(TraceSteps.summary(emptyList()))
        assertEquals(0, TraceSteps.summary(listOf(at(0, 600)))!!.steps.size)
    }

    @Test
    fun `a step takes the name of the place of the trip nearest within 150 m`() {
        val places = listOf(lat to 1.01, lat to 1.0005, lat to 1.0)
        assertEquals(2, TraceSteps.nearest(lat, 1.0, places))
        assertEquals(1, TraceSteps.nearest(lat, 1.0009, places))
        assertEquals(-1, TraceSteps.nearest(lat, 1.005, places))
    }

    @Test
    fun `the line shared keeps 800 points at most, the ends kept, no hour`() {
        val many = (0 until 1000).map { at(it, it) }
        val line = TraceSteps.sharedLine(many)
        assertEquals(TraceSteps.SHARED_POINTS, line.size)
        assertEquals(many.first().lat to many.first().lng, line.first())
        assertEquals(many.last().lat to many.last().lng, line.last())
        assertEquals(3, TraceSteps.sharedLine(many.take(3)).size)
    }

    @Test
    fun `the line goes to text and back, within the size the rules allow`() {
        val line = TraceSteps.sharedLine((0 until 1000).map { at(it, it) })
        val text = TraceSteps.encodeLine(line)
        assertTrue(text.length <= 30_000)
        val back = TraceSteps.decodeLine(text)
        assertEquals(line.size, back.size)
        assertEquals(line.last().second, back.last().second, 0.00001)
        assertEquals(emptyList<Pair<Double, Double>>(), TraceSteps.decodeLine(null))
        assertEquals(listOf(1.0 to 2.0), TraceSteps.decodeLine("1,2;bad;3,4,5"))
    }

    @Test
    fun `« Voir le tracé » carries the trip and the day`() {
        assertEquals(TripTraceDestination("t1", "2027-04-13"), traceLinkOf(traceLink("t1", "2027-04-13")))
        assertNull(traceLinkOf("t1"))
        assertNull(traceLinkOf("f2/t1"))
    }
}
