package fr.familia.app.feature.feed.publish

import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.photo.sendFamilyOf
import fr.familia.app.core.photo.withSendFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Plusieurs familles: the same photo published in two families makes two sends that never meet,
 * and each send keeps the family it was started in (the app restarts on a switch).
 */
class SendFamilyTest {
    private fun post(id: String) = GazettePost(id = id, authorId = "m1", authorName = "Sam", text = "", photoIds = listOf("a"))

    @Test
    fun `a send keeps its family, a send of before has none`() {
        val data = withSendFamily(GazetteSendData.of(post("p1"), emptyList()), "f2")
        assertEquals("f2", sendFamilyOf(data))
        assertEquals(post("p1"), GazetteSendData.post(data))
        assertNull(sendFamilyOf(GazetteSendData.of(post("p1"), emptyList())))
    }

    @Test
    fun `the same photo in two families goes to two paths and two folders on the phone`() {
        // Each publication has its own id: its path in Storage (under its family's folder) and its
        // folder on the phone differ, so « already there? » and a new try never mix them.
        val inFirst = post("p1")
        val inSecond = post("p2")
        assertNotEquals(inFirst.photoPath("a"), inSecond.photoPath("a"))
        assertNotEquals(inFirst.thumbnailPath("a"), inSecond.thumbnailPath("a"))
        assertNotEquals(WorkManagerGazetteSender.workName(inFirst.id), WorkManagerGazetteSender.workName(inSecond.id))
    }
}
