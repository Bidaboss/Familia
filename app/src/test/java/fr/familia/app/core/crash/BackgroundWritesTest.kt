package fr.familia.app.core.crash

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.concurrent.thread

/** The states of Compose changed away from the main thread, for « Plantages » (24/12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackgroundWritesTest {

    @Test
    fun `only a write away from the main thread is noted, never its value`() {
        val writes = BackgroundWrites()
        writes.install()
        val state = mutableStateOf("")

        state.value = "main"
        assertEquals(emptyList<String>(), writes.recent())

        thread { state.value = "Repas chez Inès" }.join()
        val noted = writes.recent().single()
        assertTrue(noted, noted.contains("BackgroundWritesTest") || noted.contains("Thread"))
        assertFalse(noted.contains("Inès"))
    }
}
