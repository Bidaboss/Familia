package fr.familia.app.feature.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class ThisDayImageTest {
    private val thumb = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Exemple.jpg/1280px-Exemple.jpg"

    @Test fun theServerWidthIsAskedFirstThenSmallerOnes() {
        assertEquals(thumb, thisDayImageAt(thumb, 0))
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Exemple.jpg/960px-Exemple.jpg", thisDayImageAt(thumb, 1))
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Exemple.jpg/500px-Exemple.jpg", thisDayImageAt(thumb, 2))
    }

    @Test fun anOriginalAddressIsLeftAlone() {
        val original = "https://upload.wikimedia.org/wikipedia/commons/a/ab/Exemple.jpg"
        assertEquals(original, thisDayImageAt(original, 1))
        assertEquals(null, thisDayImageAt(null, 0))
    }

    @Test fun tooManyRequestsWaitsInsteadOfAskingSmallerSizes() {
        assertEquals(ThisDayRetry.Wait(30_000), thisDayAfterError(code = 429, retryAfterSeconds = null, waits = 0, step = 0))
        assertEquals(ThisDayRetry.Wait(60_000), thisDayAfterError(code = 429, retryAfterSeconds = null, waits = 1, step = 0))
        assertEquals(ThisDayRetry.GiveUp, thisDayAfterError(code = 429, retryAfterSeconds = null, waits = 2, step = 0))
        assertEquals(ThisDayRetry.Wait(30_000), thisDayAfterError(code = 503, retryAfterSeconds = null, waits = 0, step = 1))
    }

    @Test fun retryAfterIsRespectedUpToFiveMinutes() {
        assertEquals(ThisDayRetry.Wait(120_000), thisDayAfterError(code = 429, retryAfterSeconds = 120, waits = 0, step = 0))
        assertEquals(ThisDayRetry.Wait(300_000), thisDayAfterError(code = 429, retryAfterSeconds = 3_600, waits = 0, step = 0))
    }

    @Test fun otherErrorsTrySmallerSizesThenGiveUp() {
        assertEquals(ThisDayRetry.Smaller, thisDayAfterError(code = 404, retryAfterSeconds = null, waits = 0, step = 0))
        assertEquals(ThisDayRetry.Smaller, thisDayAfterError(code = null, retryAfterSeconds = null, waits = 0, step = 1))
        assertEquals(ThisDayRetry.GiveUp, thisDayAfterError(code = null, retryAfterSeconds = null, waits = 0, step = 2))
    }
}
