package fr.familia.app.core.video

import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ReduceTryTest {

    private val failed = mutableListOf<ReduceTry>()

    private suspend fun reduceOnAPhoneWhere(works: (ReduceTry) -> Boolean): ReduceTry? =
        firstTryThatWorks(onFailure = { attempt, _ -> failed += attempt }) { if (!works(it)) throw VideoNotReadableException() }

    @Test
    fun `a phone that reduces at once is asked only once`() = runTest {
        assertEquals(ReduceTry.Fast, reduceOnAPhoneWhere { true })
        assertEquals(emptyList<ReduceTry>(), failed)
    }

    @Test
    fun `when the encoder of the chip always stops, the one of Android takes over`() = runTest {
        assertEquals(ReduceTry.Software, reduceOnAPhoneWhere { it == ReduceTry.Software })
        assertEquals(listOf(ReduceTry.Fast, ReduceTry.Calm), failed)
    }

    @Test
    fun `when nothing works, each failure is told`() = runTest {
        assertNull(reduceOnAPhoneWhere { false })
        assertEquals(ReduceTry.entries, failed)
    }

    @Test
    fun `leaving the screen does not start another try`() {
        var tries = 0
        assertThrows(CancellationException::class.java) {
            runTest {
                firstTryThatWorks(onFailure = { _, _ -> }) {
                    tries++
                    throw CancellationException("left")
                }
            }
        }
        assertEquals(1, tries)
    }

    @Test
    fun `only the first try asks the encoder for its full speed`() {
        assertEquals(VideoEncoderSettings.NO_VALUE, encoderSettings(ReduceTry.Fast).operatingRate)
        for (attempt in listOf(ReduceTry.Calm, ReduceTry.Software)) {
            assertEquals(VideoEncoderSettings.RATE_UNSET, encoderSettings(attempt).operatingRate)
            assertEquals(VideoEncoderSettings.RATE_UNSET, encoderSettings(attempt).priority)
            assertEquals(VideoLimits.VIDEO_BITRATE, encoderSettings(attempt).bitrate)
        }
    }

    @Test
    fun `the report says which try and which encoder, within its size`() {
        val line = reduceTryLine(ReduceTry.Fast, "ERROR_CODE_ENCODING_FAILED", "c2.chip.avc.encoder")
        assertEquals("Essai 1 sur 3 (rapide), ERROR_CODE_ENCODING_FAILED, c2.chip.avc.encoder", line)
        assertEquals("Essai 3 sur 3 (encodeur d'Android)", reduceTryLine(ReduceTry.Software, null, null))
        assertEquals("trace\nligne", withLastLine("trace", "ligne"))
        assertEquals("trac\nligne", withLastLine("trace", "ligne", max = 10))
    }
}
