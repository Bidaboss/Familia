package fr.familia.app.core.video

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReduceColorsTest {

    /** Keeping HDR makes Media3 write HEVC whatever is asked for. */
    @Test
    fun `an HDR video is put in plain colours, so that it stays in H264`() {
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse("content://media/video/1"))).build()

        assertEquals(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL, reduceComposition(item).hdrMode)
    }
}
