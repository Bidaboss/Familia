package fr.familia.app.core.share

import android.content.Context
import android.graphics.Bitmap
import fr.familia.app.core.model.Poll
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
