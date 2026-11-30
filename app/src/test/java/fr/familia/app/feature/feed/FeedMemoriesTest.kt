package fr.familia.app.feature.feed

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
    fun `our year shows only when its card does, under the 26th of December`() = runBlocking {
        val window = FeedWindow(1, Instant.parse("2026-11-18T12:00:00Z"))
        assertTrue(YearInReviewFeedSource(null).cards(window).first().isEmpty())
        val card = YearInReviewFeedSource(2026).cards(window).first().single()
        assertEquals("yearInReview:2026", card.key)
        assertEquals(LocalDate.of(2026, 12, 26), feedDay(card))
    }
}
