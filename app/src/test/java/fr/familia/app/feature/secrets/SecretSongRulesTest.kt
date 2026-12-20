package fr.familia.app.feature.secrets

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretSongRulesTest {

    @Test
    fun `a finger still and alone keeps holding`() {
        assertTrue(SecretSongRules.stillHeld(pointers = 1, movedPx = 0f, slopPx = 20f, windowFocused = true))
        assertTrue(SecretSongRules.stillHeld(pointers = 1, movedPx = 20f, slopPx = 20f, windowFocused = true))
    }

    @Test
    fun `a scroll, a second finger or a menu that opened stops the hold`() {
        assertFalse(SecretSongRules.stillHeld(pointers = 1, movedPx = 21f, slopPx = 20f, windowFocused = true))
        assertFalse(SecretSongRules.stillHeld(pointers = 2, movedPx = 0f, slopPx = 20f, windowFocused = true))
        assertFalse(SecretSongRules.stillHeld(pointers = 1, movedPx = 0f, slopPx = 20f, windowFocused = false))
    }

    @Test
    fun `only a sound of at most 15 Mo is sent`() {
        assertTrue(SecretSongRules.acceptable("audio/mpeg", 4_618_303))
        assertTrue(SecretSongRules.acceptable("audio/mp4", SecretSongRules.MAX_BYTES))
        assertFalse(SecretSongRules.acceptable("audio/mpeg", SecretSongRules.MAX_BYTES + 1))
        assertFalse(SecretSongRules.acceptable("audio/mpeg", 0))
        assertFalse(SecretSongRules.acceptable("audio/mpeg", null))
        assertFalse(SecretSongRules.acceptable("video/mp4", 1_000))
        assertFalse(SecretSongRules.acceptable(null, 1_000))
    }

    @Test
    fun `the song is fetched again only when it changed`() {
        assertTrue(SecretSongRules.needsDownload(keptHash = null, keptFileExists = false, remoteHash = "a"))
        assertTrue(SecretSongRules.needsDownload(keptHash = "a", keptFileExists = true, remoteHash = "b"))
        assertTrue(SecretSongRules.needsDownload(keptHash = "a", keptFileExists = false, remoteHash = "a"))
        assertFalse(SecretSongRules.needsDownload(keptHash = "a", keptFileExists = true, remoteHash = "a"))
        assertFalse(SecretSongRules.needsDownload(keptHash = null, keptFileExists = false, remoteHash = null))
    }
}
