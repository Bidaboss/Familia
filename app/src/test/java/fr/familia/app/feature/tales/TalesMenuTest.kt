package fr.familia.app.feature.tales

import fr.familia.app.core.model.TaleMine
import fr.familia.app.feature.feed.FeedWindow
import fr.familia.app.feature.feed.TaleFeedSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class TalesMenuTest {

    @Test
    fun `the menu puts the story being written apart and the revealed ones newest first`() {
        val open = tale("t3")
        val old = tale("t1", revealed = true).copy(revealedAt = Instant.parse("2026-11-08T08:00:00Z"))
        val recent = tale("t2", revealed = true).copy(revealedAt = Instant.parse("2026-11-29T08:00:00Z"))
        val state = talesMenuState(listOf(open, old, recent), TaleMine(lastAt = 2))
        assertEquals("t3", state.open?.id)
        assertEquals(TaleMine(lastAt = 2), state.mine)
        assertEquals(listOf("t2", "t1"), state.past.map { it.id })
    }

    @Test
    fun `without a story being written, nothing of mine is kept`() {
        val state = talesMenuState(listOf(tale("t1", revealed = true)), TaleMine(lastAt = 2))
        assertNull(state.open)
        assertNull(state.mine)
    }

    @Test
    fun `a story put back in the gazette comes as a souvenir, even when it is old`() = runTest {
        val now = Instant.parse("2026-12-27T10:00:00Z")
        val old = tale("t1", revealed = true, startedAt = Instant.parse("2026-10-01T09:00:00Z"))
            .copy(revealedAt = Instant.parse("2026-10-08T08:00:00Z"), souvenirAt = Instant.parse("2026-12-27T09:30:00Z"), souvenirByName = "Camille")
        val cards = TaleFeedSource(FakeTales(latest = kotlinx.coroutines.flow.MutableStateFlow(listOf(old))), "a").cards(FeedWindow(1, now)).first()
        assertEquals(listOf("taleSouvenir:t1"), cards.map { it.key })
    }
}
