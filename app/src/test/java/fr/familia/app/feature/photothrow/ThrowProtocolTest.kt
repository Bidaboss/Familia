package fr.familia.app.feature.photothrow

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lancer une photo (PRODUIT-10): only the family, only a photo of Familia, no first name in the air. */
class ThrowProtocolTest {

    private val mark = ThrowProtocol.familyMark("racine")
    private val other = ThrowProtocol.familyMark("f-voisins")

    @Test
    fun `the mark is the same on every phone of a family and differs between families`() {
        assertEquals(mark, ThrowProtocol.familyMark("racine"))
        assertNotEquals(mark, other)
        assertEquals(12, mark.length)
    }

    @Test
    fun `a phone of the family is found by its member id, another family never`() {
        val name = ThrowProtocol.endpointName(mark, "m_camille")
        assertEquals("m_camille", ThrowProtocol.memberOf(name, mark))
        assertNull(ThrowProtocol.memberOf(name, other))
        assertNull(ThrowProtocol.memberOf("2.$mark.m_camille", mark))
        assertNull(ThrowProtocol.memberOf("Camille", mark))
        assertNull(ThrowProtocol.memberOf("1.$mark.", mark))
        assertNull(ThrowProtocol.memberOf("1.$mark.a b", mark))
    }

    @Test
    fun `the name shown nearby holds no first name`() {
        assertEquals("1.$mark.m42", ThrowProtocol.endpointName(mark, "m42"))
    }

    @Test
    fun `a throw goes and comes back whole`() {
        val toss = PhotoToss(family = mark, from = "m_noe", path = "albums/a1/m_noe/p1.jpg", album = "Été à la mer")
        assertEquals(toss, ThrowProtocol.decode(ThrowProtocol.encode(toss), mark, "m_noe"))
    }

    @Test
    fun `a throw of another family, of another sender or too big is refused`() {
        val toss = PhotoToss(family = other, from = "m_noe", path = "albums/a1/p1.jpg")
        assertNull(ThrowProtocol.decode(ThrowProtocol.encode(toss), mark, "m_noe"))
        val mine = toss.copy(family = mark)
        assertNull(ThrowProtocol.decode(ThrowProtocol.encode(mine), mark, "m_lou"))
        assertNull(ThrowProtocol.decode(ByteArray(ThrowProtocol.MAX_PAYLOAD_BYTES + 1), mark, "m_noe"))
        assertNull(ThrowProtocol.decode("pas du json".toByteArray(), mark, "m_noe"))
        assertNull(ThrowProtocol.decode(ThrowProtocol.encode(mine.copy(version = 2)), mark, "m_noe"))
        assertNull(ThrowProtocol.decode(ThrowProtocol.encode(mine.copy(album = "a".repeat(81))), mark, "m_noe"))
    }

    @Test
    fun `only a photo path of the open family is accepted`() {
        assertTrue(ThrowProtocol.isPhotoPath("goodNews/m1/post1/ph1.jpg"))
        assertTrue(ThrowProtocol.isPhotoPath("trips/t1/m1/ph-2_b.jpg"))
        assertFalse(ThrowProtocol.isPhotoPath("families/f2/albums/a/p.jpg"))
        assertFalse(ThrowProtocol.isPhotoPath("../secret.jpg"))
        assertFalse(ThrowProtocol.isPhotoPath("/albums/p.jpg"))
        assertFalse(ThrowProtocol.isPhotoPath("https://exemple.fr/p.jpg"))
        assertFalse(ThrowProtocol.isPhotoPath("albums/a/video.mp4"))
        assertFalse(ThrowProtocol.isPhotoPath("albums/a b/p.jpg"))
    }

    @Test
    fun `the permissions follow the version of Android`() {
        assertEquals(listOf("android.permission.ACCESS_FINE_LOCATION"), NearbyPermissions.required(Build.VERSION_CODES.O))
        assertTrue("android.permission.BLUETOOTH_SCAN" in NearbyPermissions.required(Build.VERSION_CODES.S))
        assertTrue("android.permission.ACCESS_FINE_LOCATION" in NearbyPermissions.required(Build.VERSION_CODES.S_V2))
        val recent = NearbyPermissions.required(Build.VERSION_CODES.TIRAMISU)
        assertTrue("android.permission.NEARBY_WIFI_DEVICES" in recent)
        assertFalse("android.permission.ACCESS_FINE_LOCATION" in recent)
    }
}
