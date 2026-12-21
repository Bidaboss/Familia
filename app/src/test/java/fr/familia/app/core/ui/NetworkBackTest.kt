package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.photo.LocalOnline
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** AUDIT-37: without a network, what the screens promise (TRA-105, REG-22, REG-104) is what they do. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NetworkBackTest {

    @get:Rule
    val compose = createComposeRule()

    private var online by mutableStateOf(true)
    private var retries = 0

    @Test
    fun `an error loads again by itself, once, when the network is back`() {
        online = false
        compose.setContent { FamiliaTheme { CompositionLocalProvider(LocalOnline provides online) { ErrorState(onRetry = { retries++ }) } } }
        compose.onNodeWithText("Pas de réseau").assertExists()
        compose.runOnIdle { assertEquals(0, retries) }

        online = true
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.onNodeWithText("Ça n’a pas chargé").assertExists()
    }

    @Test
    fun `with the network, an error waits for « Réessayer », which stays offline too`() {
        compose.setContent { FamiliaTheme { CompositionLocalProvider(LocalOnline provides online) { ErrorState(onRetry = { retries++ }) } } }
        compose.runOnIdle { assertEquals(0, retries) }
        compose.onNodeWithText("Réessayer").performClick()
        compose.runOnIdle { assertEquals(1, retries) }

        online = false
        compose.waitForIdle()
        compose.onNodeWithText("Réessayer").performClick()
        compose.runOnIdle { assertEquals(2, retries) }
    }

    @Test
    fun `offline, a skeleton says after 3 seconds that nothing is saved, and the band stops promising a version`() {
        online = false
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FamiliaTheme {
                CompositionLocalProvider(LocalOnline provides online) {
                    Column {
                        OfflineBanner()
                        SkeletonList(count = 1)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Hors ligne. Tu vois la dernière version enregistrée sur ce téléphone.").assertExists()
        compose.onNodeWithText(NOTHING_SAVED).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(SKELETON_OFFLINE_MILLIS)
        compose.onNodeWithText(NOTHING_SAVED).assertExists()
        compose.onNodeWithText("Hors ligne. Ça repartira tout seul au retour du réseau.").assertExists()

        compose.runOnIdle { online = true }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText(NOTHING_SAVED).assertDoesNotExist()
    }

    private companion object {
        const val NOTHING_SAVED = "Rien n’est encore enregistré sur ce téléphone. Ça viendra dès le retour du réseau."
    }
}
