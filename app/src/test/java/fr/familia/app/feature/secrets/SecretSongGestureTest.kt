package fr.familia.app.feature.secrets

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.home.PhotoHomeHeader
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The hold on the 👋 that starts the hidden song, over a page that scrolls and whose lines open something. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-mdpi")
class SecretSongGestureTest {

    @get:Rule
    val compose = createComposeRule()

    private var playing by mutableStateOf(false)
    private var opened = 0
    private val scroll = ScrollState(0)
    private val onHand = Offset(120f, 60f)
    private val elsewhere = Offset(200f, 400f)

    private fun page() {
        compose.setContent {
            Box(
                Modifier.size(360.dp, 700.dp).testTag("page").then(songMark(playing)).secretSongGesture(
                    playing = { playing },
                    hand = { Rect(100f, 40f, 156f, 96f) },
                    onHeld = { playing = true },
                    onStop = { playing = false },
                ),
            ) {
                Column(Modifier.verticalScroll(scroll)) {
                    repeat(3) { Box(Modifier.fillMaxWidth().height(600.dp).clickable { opened++ }) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun hold(at: Offset, ms: Long, driftY: Float = 0f) {
        compose.onNodeWithTag("page").performTouchInput { down(at) }
        compose.mainClock.advanceTimeBy(1_000)
        if (driftY != 0f) compose.onNodeWithTag("page").performTouchInput { moveBy(Offset(0f, driftY)) }
        compose.mainClock.advanceTimeBy(ms - 1_000)
    }

    private fun lift() {
        compose.onNodeWithTag("page").performTouchInput { up() }
        compose.waitForIdle()
    }

    @Test
    fun `4 s on the hand start the song, and lifting the finger opens nothing`() {
        page()
        hold(onHand, 3_500)
        assertFalse(playing)
        compose.mainClock.advanceTimeBy(700)
        assertTrue(playing)
        lift()
        assertTrue(playing)
        assertEquals(0, opened)
    }

    @Test
    fun `a thumb that slides keeps holding, and the page stays still`() {
        page()
        hold(onHand, 4_200, driftY = -60f)
        assertTrue(playing)
        assertEquals(0, scroll.value)
        lift()
    }

    @Test
    fun `a palm on the screen during the hold changes nothing`() {
        page()
        hold(onHand, 2_000)
        compose.onNodeWithTag("page").performTouchInput { down(1, elsewhere) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("page").performTouchInput { up(1) }
        compose.mainClock.advanceTimeBy(2_700)
        assertTrue(playing)
        compose.onNodeWithTag("page").performTouchInput { up(0) }
        assertEquals(0, opened)
    }

    @Test
    fun `stopped, the song starts again at each hold, the finger still down`() {
        page()
        repeat(4) { turn ->
            hold(onHand, 4_200)
            assertTrue("turn $turn", playing)
            lift()
            compose.onNodeWithTag("page").performTouchInput { click(if (turn % 2 == 0) elsewhere else onHand) }
            compose.waitForIdle()
            assertFalse("turn $turn", playing)
        }
        assertEquals(0, opened)
    }

    @Test
    fun `the hand of the real greeting starts it again after a stop and after a scroll away`() {
        val stage = SecretStage()
        val list = LazyListState()
        compose.setContent {
            FamiliaTheme {
                Box(
                    Modifier.size(360.dp, 700.dp).testTag("page").then(songMark(playing)).secretSongGesture(
                        playing = { playing },
                        hand = { stage.hand?.zone(it) },
                        onHeld = { playing = true },
                        onStop = { playing = false },
                    ),
                ) {
                    CompositionLocalProvider(LocalSecretStage provides stage) {
                        LazyColumn(state = list) {
                            item { PhotoHomeHeader("Camille", LocalDate.of(2026, 12, 24), avatar = {}, summary = {}) }
                            items(20) { Box(Modifier.fillMaxWidth().height(300.dp)) }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        repeat(3) { turn ->
            val at = compose.runOnIdle { stage.hand!!.zone(1f)!!.center }
            hold(at, 4_200)
            assertTrue("turn $turn", playing)
            lift()
            compose.onNodeWithTag("page").performTouchInput { click(elsewhere) }
            compose.waitForIdle()
            assertFalse("turn $turn", playing)
            compose.runOnIdle { list.requestScrollToItem(12) }
            compose.waitForIdle()
            assertNull(compose.runOnIdle { stage.hand?.zone(1f) })
            compose.runOnIdle { list.requestScrollToItem(0) }
            compose.waitForIdle()
        }
    }

    @Test
    fun `a slow touch that trembles on the hand still opens what lies under it`() {
        page()
        compose.onNodeWithTag("page").performTouchInput { down(onHand) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithTag("page").performTouchInput { moveBy(Offset(1f, 2f)) }
        compose.mainClock.advanceTimeBy(100)
        lift()
        assertFalse(playing)
        assertEquals(1, opened)
    }

    @Test
    fun `4 s anywhere else start nothing`() {
        page()
        hold(elsewhere, 5_500)
        assertFalse(playing)
        lift()
    }

    @Test
    fun `a scroll that starts on the hand scrolls, and starts nothing`() {
        page()
        compose.onNodeWithTag("page").performTouchInput {
            down(onHand)
            moveBy(Offset(0f, -30f))
            moveBy(Offset(0f, -30f))
        }
        compose.mainClock.advanceTimeBy(5_500)
        assertFalse(playing)
        assertTrue(scroll.value > 0)
        lift()
    }

    @Test
    fun `the next touch anywhere stops the song and does nothing else`() {
        page()
        hold(onHand, 4_200)
        lift()
        compose.onNodeWithTag("page").performTouchInput { click(elsewhere) }
        compose.waitForIdle()
        assertFalse(playing)
        assertEquals(0, opened)
        compose.onNodeWithTag("page").performTouchInput { click(elsewhere) }
        compose.waitForIdle()
        assertEquals(1, opened)
    }
}
