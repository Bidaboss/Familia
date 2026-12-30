package fr.familia.app.core.photo

import fr.familia.app.core.model.Capsule
import fr.familia.app.core.model.GoodNews
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.core.model.WhoIsItPost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** What a send in the background keeps for later (AUDIT-8) comes back the same, with fictional data. */
class PhotoSendDataTest {

    private val photos = listOf(PhotoToSend("content://a", "x/1.jpg", "x/1-thumb.jpg"), PhotoToSend("content://b", "x/2.jpg", "x/2-thumb.jpg"))

    private fun roundTrip(finish: PhotoSendFinish): PhotoSendFinish? = PhotoSendData.finish(PhotoSendData.of(photos, finish))

    @Test
    fun `the paths of the photos come back in order`() {
        val data = PhotoSendData.of(photos, PhotoSendFinish.AlbumPhoto("recipes/r1", 1, "adult1", "Camille"))
        assertEquals(listOf("x/1.jpg" to "x/1-thumb.jpg", "x/2.jpg" to "x/2-thumb.jpg"), PhotoSendData.paths(data))
    }

    @Test
    fun `a photo of an album comes back with its place, its day and its step`() {
        val bare = PhotoSendFinish.AlbumPhoto("recipes/r1", 2, "adult1", "Camille")
        assertEquals(bare, roundTrip(bare))
        val full = bare.copy(takenAt = Instant.ofEpochSecond(1_780_000_000), stepId = "s1")
        assertEquals(full, roundTrip(full))
    }

    @Test
    fun `a good news comes back whole`() {
        val news = GoodNews(
            id = "g1", text = "Le repas", photoIds = listOf("p1", "p2"), authorId = "adult1", authorName = "Camille",
            forMemberId = "kid1", householdId = "h1", mentionIds = listOf("adult2"), forChallenge = "2026-12", littleOnes = true,
        )
        assertEquals(PhotoSendFinish.NewGoodNews(news), roundTrip(PhotoSendFinish.NewGoodNews(news)))
    }

    @Test
    fun `a Qui est-ce comes back with its answer`() {
        val post = WhoIsItPost("w1", "adult1", "Camille", "Un mariage", null, revealAt = Instant.ofEpochMilli(1_780_000_000_000), revealEarly = false)
        val finish = PhotoSendFinish.NewWhoIsIt(post, WhoIsItAnswer("Mamie Jeanne", 1961))
        assertEquals(finish, roundTrip(finish))
        val noYear = PhotoSendFinish.NewWhoIsIt(post.copy(revealAt = null), WhoIsItAnswer("Papi", null, "adult3"))
        assertEquals(noYear, roundTrip(noYear))
        val faces = PhotoSendFinish.NewWhoIsIt(
            post.copy(faces = listOf(WhoIsItFace(0.25, 0.5), WhoIsItFace(0.75, 0.4))),
            WhoIsItAnswer("Mamie Jeanne", null, names = listOf(WhoIsItName("Mamie Jeanne", "k1"), WhoIsItName(""))),
        )
        assertEquals(faces, roundTrip(faces))
    }

    @Test
    fun `a capsule comes back whole`() {
        val capsule = Capsule("c1", "Coucou", 2, listOf("kid1", "kid2"), LocalDate.of(2027, 12, 25), emptyList(), null, "adult1", "Camille", null)
        assertEquals(PhotoSendFinish.NewCapsule(capsule), roundTrip(PhotoSendFinish.NewCapsule(capsule)))
    }

    @Test
    fun `data without a kind writes nothing`() {
        assertNull(PhotoSendData.finish(androidx.work.Data.EMPTY))
    }

    @Test
    fun `the bar tells which photo goes`() {
        assertEquals(1, photoShown(0f, 3))
        assertEquals(2, photoShown(0.4f, 3))
        assertEquals(3, photoShown(1f, 3))
        assertEquals(1, photoShown(0.5f, 0))
    }
}
