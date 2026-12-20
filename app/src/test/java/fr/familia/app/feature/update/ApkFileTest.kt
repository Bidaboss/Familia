package fr.familia.app.feature.update

import fr.familia.app.core.data.AppConfig
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ApkFileTest {

    private val bytes = ByteArray(200_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val path = "releases/familia-120.apk"

    private fun config(path: String? = this.path, size: Long? = bytes.size.toLong(), sha256: String? = sha) =
        AppConfig(2, "0.2.2", apkStoragePath = path, apkSize = size, apkSha256 = sha256)

    @Test
    fun `a complete config describes the apk in Firebase Storage`() {
        assertEquals(ApkFile(path, bytes.size.toLong(), sha), apkFile(config(sha256 = sha.uppercase())))
        assertEquals(path, apkFile(config(path = " $path "))?.storagePath)
    }

    @Test
    fun `a missing or odd field describes no apk`() {
        assertNull(apkFile(config(path = null)))
        for (odd in listOf("releases/other.apk", "gazettePosts/a/b/c.jpg", "releases/familia-1.apk/../x", "releases/familia-.apk")) {
            assertNull(apkFile(config(path = odd)))
        }
        assertNull(apkFile(config(size = 0)))
        assertNull(apkFile(config(size = 300L * 1024 * 1024)))
        assertNull(apkFile(config(sha256 = "1234")))
        assertNull(apkFile(config(sha256 = "z".repeat(64))))
    }

    @Test
    fun `the expected file is copied whole`() {
        val out = ByteArrayOutputStream()
        var last = 0f
        copyChecked(ByteArrayInputStream(bytes), out, ApkFile(path, bytes.size.toLong(), sha)) { last = it }
        assertArrayEquals(bytes, out.toByteArray())
        assertEquals(1f, last)
    }

    @Test
    fun `a wrong size or checksum is refused`() {
        val apk = ApkFile(path, bytes.size.toLong(), sha)
        assertThrows(ApkDownloadException::class.java) {
            copyChecked(ByteArrayInputStream(bytes.copyOf(bytes.size - 1)), ByteArrayOutputStream(), apk)
        }
        assertThrows(ApkDownloadException::class.java) {
            copyChecked(ByteArrayInputStream(bytes + 1), ByteArrayOutputStream(), apk)
        }
        val changed = bytes.copyOf().also { it[10] = 99 }
        assertThrows(ApkDownloadException::class.java) {
            copyChecked(ByteArrayInputStream(changed), ByteArrayOutputStream(), apk)
        }
    }
}
