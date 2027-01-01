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
        assertEquals(ReduceTry.Chip, reduceOnAPhoneWhere { true })
        assertEquals(emptyList<ReduceTry>(), failed)
    }

    @Test
    fun `when the encoder of the chip always stops, the one of Android takes over`() = runTest {
        assertEquals(ReduceTry.Software, reduceOnAPhoneWhere { it == ReduceTry.Software })
        assertEquals(listOf(ReduceTry.Chip), failed)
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
    fun `the encoder is never asked for its full speed`() {
        assertEquals(VideoEncoderSettings.RATE_UNSET, encoderSettings().operatingRate)
        assertEquals(VideoEncoderSettings.RATE_UNSET, encoderSettings().priority)
        assertEquals(VideoLimits.VIDEO_BITRATE, encoderSettings().bitrate)
        // A film without a bitrate of its own leaves that choice to Media3.
        assertEquals(VideoEncoderSettings.RATE_UNSET, encoderSettings(VideoEncoderSettings.NO_VALUE).operatingRate)
        assertEquals(VideoEncoderSettings.NO_VALUE, encoderSettings(VideoEncoderSettings.NO_VALUE).bitrate)
    }

    @Test
    fun `the report says which try and which encoder, within its size`() {
        val line = reduceTryLine(ReduceTry.Chip, "ERROR_CODE_ENCODING_FAILED", "c2.chip.avc.encoder")
        assertEquals("Essai 1 sur 2 (encodeur de la puce), ERROR_CODE_ENCODING_FAILED, c2.chip.avc.encoder", line)
        assertEquals("Essai 2 sur 2 (encodeur d'Android)", reduceTryLine(ReduceTry.Software, null, null))
        assertEquals("trace\nligne", withLastLine("trace", "ligne"))
        assertEquals("trac\nligne", withLastLine("trace", "ligne", max = 10))
    }
}
