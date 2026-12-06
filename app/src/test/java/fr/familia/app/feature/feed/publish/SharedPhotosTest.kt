package fr.familia.app.feature.feed.publish

import fr.familia.app.core.model.GazettePost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** « Publier dans Familia » from the share menu of the phone (récit 146), with fictional addresses. */
class SharedPhotosTest {

    @Test
    fun `one photo or several, from the gallery, open Publier with them`() {
        assertEquals(listOf("content://media/1"), sharedPhotoUris("image/jpeg", listOf("content://media/1")))
        assertEquals(
            listOf("content://media/1", "content://media/2"),
            sharedPhotoUris("image/*", listOf("content://media/1", "content://media/2")),
        )
    }

    @Test
    fun `the same photo given twice (stream and clip) counts once`() {
        assertEquals(listOf("content://media/1"), sharedPhotoUris("image/png", listOf("content://media/1", "content://media/1")))
    }

    @Test
    fun `no more than the photos a publication takes`() {
        val many = (1..10).map { "content://media/$it" }
        assertEquals(many.take(GazettePost.PHOTOS_MAX), sharedPhotoUris("image/jpeg", many))
    }

    @Test
    fun `only shared content, never a file of the phone`() {
        assertEquals(listOf("content://media/2"), sharedPhotoUris("image/jpeg", listOf("file:///data/data/x/secret.jpg", "content://media/2")))
        assertNull(sharedPhotoUris("image/jpeg", listOf("file:///sdcard/a.jpg")))
    }

    @Test
    fun `a text, a video or nothing is not for Publier`() {
        assertNull(sharedPhotoUris("text/plain", listOf("content://media/1")))
        assertNull(sharedPhotoUris("video/mp4", listOf("content://media/1")))
        assertNull(sharedPhotoUris(null, listOf("content://media/1")))
        assertNull(sharedPhotoUris("image/jpeg", emptyList()))
    }
}
