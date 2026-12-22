package fr.familia.app.core.share

import android.content.Context
import android.graphics.Bitmap
import fr.familia.app.core.model.Poll
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Récit 141, partages v1: the square cards, drawn into the « captures-ecrans » artefact to compare
 * by eye with design/partage/partage-tous-v1. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SquareShareCardTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private fun poll(question: String) = Poll(
        "p1", Poll.Kind.Choice, question, listOf("Samedi 12", "Dimanche 13"), false, listOf("m1"), listOf("m1"),
        null, null, false, null, null, "m1", "Camille", null,
    )

    private fun save(name: String, content: ShareContent) {
        val bitmap = drawShareCard(context, content)
        assertEquals(1080, bitmap.width)
        assertEquals(1080, bitmap.height)
        File("build/outputs/roborazzi").mkdirs()
        File("build/outputs/roborazzi/partage_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `a poll shows its question alone, never its answers`() {
        val content = pollShare(context, poll("Quel week-end pour la cousinade ?"))
        val card = content.square!!
        assertEquals("📊 Sondage", card.tag)
        assertEquals("Réponds au sondage", card.button)
        assertEquals("Un sondage de la famille", card.body)
        listOf(content.title, card.body.orEmpty(), content.lines.joinToString(), content.text).forEach {
            assertFalse(it, it.contains("Samedi 12") || it.contains("Dimanche 13"))
        }
        assertEquals("https://familia-93286.web.app/o/poll/p1", content.link)
        save("sondage", content)
        save("sondage_long", pollShare(context, poll("Quel week-end choisir pour la grande cousinade de printemps chez les grands-parents à Val-de-Brume, avec ou sans tente ?")))
    }

    private fun news(text: String) = fr.familia.app.core.model.GoodNews(
        id = "g1", text = text, photoIds = listOf("ph1"), authorId = "m1", authorName = "Camille", forMemberId = "m2", householdId = "h1",
    )

    /** A stand-in for the photo of a good news: a sky over a sea. */
    private fun photo(): Bitmap = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).also {
        android.graphics.Canvas(it).drawPaint(
            android.graphics.Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, 0f, 900f, intArrayOf(0xFF9CC9E8.toInt(), 0xFFE8D9B5.toInt(), 0xFF2F6E8E.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
            },
        )
    }

    @Test
    fun `a good news says whose it is and the start of its text, the message keeps its words`() {
        val long = "J'ai eu mon permis du premier coup ! Merci à tous pour les encouragements, on fête ça dimanche midi chez nous, " +
            "avec les cousins, et on prévoit déjà la première sortie en voiture tous ensemble vers la mer."
        val content = goodNewsShare(context, news(long), "Noé")
        val card = content.square!!
        assertEquals("🎉 Bonne nouvelle", card.tag)
        assertEquals("Lis la suite", card.button)
        assertEquals("Une bonne nouvelle de Noé", card.title)
        assertTrue(card.body!!.length <= 161)
        assertTrue(card.body!!.endsWith("…"))
        assertEquals("Actualité de Noé", content.title)
        assertEquals("Une bonne nouvelle d’Inès", goodNewsShare(context, news("Bravo"), "Inès").square!!.title)
        save("bonne_nouvelle", content)
        save("bonne_nouvelle_photo", goodNewsShare(context, news("Premier bain de l'année pour les enfants, l'eau était à 19 degrés…"), "Camille", photo()))
    }

    @Test
    fun `wishes show the first name only, never a wish nor a reservation`() {
        val content = wishesShare(context, "wishes-m1", "Gaspard")
        val card = content.square!!
        assertEquals("🎁 Cadeaux", card.tag)
        assertEquals("Les envies de Gaspard", card.title)
        assertEquals("Sa liste est dans Familia", card.body)
        assertNull("a button in a picture answers to nothing", card.button)
        assertTrue(content.lines.isEmpty())
        assertEquals("https://familia-93286.web.app/o/list/wishes-m1", content.link)
        save("envies", content)
    }

    @Test
    fun `the invitation shows no token nor link`() {
        val content = inviteShareContent(context)
        assertEquals("La famille a son appli", content.title)
        assertEquals("Installe Familia", content.square!!.button)
        assertEquals("", content.link)
        listOf(content.title, content.square!!.body.orEmpty()).forEach { assertFalse(it, it.contains("http")) }
        save("inviter", content)
    }
}
