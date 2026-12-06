package fr.familia.app.feature.feed.publish

import fr.familia.app.core.model.GazettePost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** « Publier dans Familia » from the share menu of the phone (récit 146), with fictional addresses. */
class SharedPhotosTest {

    private companion object {
        const val OWN = "fr.familia.app"
    }

    @Test
    fun `one photo or several, from the gallery, open Publier with them`() {
        assertEquals(listOf("content://media/1"), sharedPhotoUris("image/jpeg", listOf("content://media/1"), OWN))
        assertEquals(
            listOf("content://media/1", "content://media/2"),
            sharedPhotoUris("image/*", listOf("content://media/1", "content://media/2"), OWN),
        )
    }

    @Test
    fun `the same photo given twice (stream and clip) counts once`() {
        assertEquals(listOf("content://media/1"), sharedPhotoUris("image/png", listOf("content://media/1", "content://media/1"), OWN))
    }

    @Test
    fun `no more than the photos a publication takes`() {
        val many = (1..10).map { "content://media/$it" }
        assertEquals(many.take(GazettePost.PHOTOS_MAX), sharedPhotoUris("image/jpeg", many, OWN))
    }

    @Test
    fun `only shared content, never a file of the phone`() {
        assertEquals(listOf("content://media/2"), sharedPhotoUris("image/jpeg", listOf("file:///data/data/x/secret.jpg", "content://media/2"), OWN))
        assertNull(sharedPhotoUris("image/jpeg", listOf("file:///sdcard/a.jpg"), OWN))
    }

    @Test
    fun `a text, a video or nothing is not for Publier`() {
        assertNull(sharedPhotoUris("text/plain", listOf("content://media/1"), OWN))
        assertNull(sharedPhotoUris("video/mp4", listOf("content://media/1"), OWN))
        assertNull(sharedPhotoUris(null, listOf("content://media/1"), OWN))
        assertNull(sharedPhotoUris("image/jpeg", emptyList(), OWN))
    }

    @Test
    fun `never a file of Familia's own providers, even given by another app`() {
        assertNull(sharedPhotoUris("image/jpeg", listOf("content://fr.familia.app.photos/cache/secret.jpg"), OWN))
        assertNull(sharedPhotoUris("image/jpeg", listOf("content://10@fr.familia.app.photos/cache/secret.jpg"), OWN))
        assertNull(sharedPhotoUris("image/jpeg", listOf("content://FR.FAMILIA.APP.PHOTOS/x.jpg"), OWN))
        assertEquals(
            listOf("content://media/external/images/1"),
            sharedPhotoUris("image/jpeg", listOf("content://fr.familia.app.photos/x.jpg", "content://media/external/images/1"), OWN),
        )
        // The test app (another package) is checked against its own name.
        assertNull(sharedPhotoUris("image/jpeg", listOf("content://fr.familia.app.test.photos/x.jpg"), "fr.familia.app.test"))
    }
}
