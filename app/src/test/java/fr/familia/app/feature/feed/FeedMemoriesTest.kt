package fr.familia.app.feature.feed

import kotlinx.coroutines.flow.flowOf
import fr.familia.app.core.data.YearTileRepository
import fr.familia.app.core.model.Capsule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Se souvenir en un seul lieu (récit 71): the souvenirs that come into the fil. Fictional first names only. */
class FeedMemoriesTest {
    private fun capsule(id: String, openedAt: String?) = Capsule(
        id = id,
        text = "Pour plus tard",
        photoCount = 0,
        recipientIds = listOf("ines"),
        openAt = LocalDate.of(2026, 11, 1),
        openedFor = if (openedAt != null) listOf("ines") else emptyList(),
        openedAt = openedAt?.let(Instant::parse),
        authorId = "noe",
        authorName = "Noé",
        createdAt = null,
    )

    @Test
    fun `a capsule comes into the fil the day it opens only, never one still sealed`() {
        val today = LocalDate.of(2026, 11, 1)
        val kept = openedCapsules(
            listOf(
                capsule("a", "2026-11-01T05:00:00Z"),
                capsule("b", "2026-11-01T06:00:00Z"),
                capsule("yesterday", "2026-10-31T06:00:00Z").copy(openAt = LocalDate.of(2026, 10, 31)),
                capsule("sealed", null),
            ),
            today,
            10,
        )
        assertEquals(listOf("b", "a"), kept.map { it.id })
        assertEquals(listOf("b"), openedCapsules(kept, today, 1).map { it.id })
        assertTrue(openedCapsules(kept, today.plusDays(1), 10).isEmpty())
    }

    @Test
    fun `the card says how long ago the capsule was written, at least a month`() {
        val today = LocalDate.of(2026, 11, 1)
        val written = capsule("a", "2026-11-01T05:00:00Z").copy(createdAt = Instant.parse("2025-08-20T10:00:00Z"))
        assertEquals(14L, capsuleMonthsAgo(written, today))
        assertEquals(1L, capsuleMonthsAgo(written.copy(createdAt = Instant.parse("2026-10-20T10:00:00Z")), today))
        assertEquals(null, capsuleMonthsAgo(capsule("b", null), today))
    }

    @Test
    fun `our year shows once the server wrote its tile, under the 31st of December`() = runBlocking {
        val window = FeedWindow(1, Instant.parse("2026-12-31T10:00:00Z"))
        val none = YearTileRepository { flowOf(false) }
        val written = YearTileRepository { year -> flowOf(year == 2026) }
        assertTrue(YearTileFeedSource(written, null).cards(window).first().isEmpty())
        assertTrue(YearTileFeedSource(none, 2026).cards(window).first().isEmpty())
        val card = YearTileFeedSource(written, 2026).cards(window).first().single()
        assertEquals("year:2026", card.key)
        assertEquals(LocalDate.of(2026, 12, 31), feedDay(card))
        assertEquals(null, card.authorId)
    }

    @Test
    fun `our year takes J'aime on its own thread, never a comment`() {
        val social = YearTileFeedCard(2026).social
        assertEquals("year:2026", social.threadId)
        assertEquals(false, social.commentable)
        assertEquals(null, social.own)
    }

    @Test
    fun `our year is not read when the gazette does not reach its day`() = runBlocking {
        var asked = false
        val written = YearTileRepository { asked = true; flowOf(true) }
        // The 5 February: 14 days back do not reach the 31 December.
        val window = FeedWindow(1, Instant.parse("2027-02-05T10:00:00Z"))
        assertTrue(YearTileFeedSource(written, 2026).cards(window).first().isEmpty())
        assertEquals(false, asked)
    }

    @Test
    fun `the tile of the year shows from its 31st of December to the 10th of January`() {
        assertEquals(null, yearTileYear(LocalDate.of(2026, 12, 25)))
        assertEquals(2026, yearTileYear(LocalDate.of(2026, 12, 31)))
        assertEquals(2026, yearTileYear(LocalDate.of(2027, 1, 10)))
        assertEquals(null, yearTileYear(LocalDate.of(2027, 1, 11)))
        assertEquals(2027, yearTileYear(LocalDate.of(2027, 12, 31)))
    }
}
