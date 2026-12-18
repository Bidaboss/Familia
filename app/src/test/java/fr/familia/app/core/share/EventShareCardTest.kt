package fr.familia.app.core.share

import android.graphics.Bitmap
import android.content.Context
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * The festive image of an event or a birthday (carte C1). The three cards of the mock-up are
 * drawn into the « captures-ecrans » artefact, to compare by eye. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class EventShareCardTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private fun event(title: String, time: LocalTime?, place: String?) = Event(
        id = "e1", title = title, date = LocalDate.of(2026, 12, 2), time = time, place = place, note = "une note privée",
        target = EventTarget.ForFamily, authorId = "m1", authorName = "Camille",
    )

    @Test
    fun `the disc writes the date in full, in capitals`() {
        assertEquals(Triple("JEUDI", "31", "DÉCEMBRE"), discLabels(LocalDate.of(2026, 12, 31)))
        assertEquals(Triple("MERCREDI", "2", "DÉCEMBRE"), discLabels(LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun `de is elided before a vowel or an h`() {
        assertEquals("Anniversaire d'Inès", birthdayTitle(context, "Inès"))
        assertEquals("Anniversaire d'Hugo", birthdayTitle(context, "Hugo"))
        assertEquals("Anniversaire d'Élise", birthdayTitle(context, "Élise"))
        assertEquals("Anniversaire de Noé", birthdayTitle(context, "Noé"))
        assertFalse(elides(""))
    }

    @Test
    fun `an event shows its hour and its place under the title, and the text does not change`() {
        val content = eventShare(context, event("Judo de Noé", LocalTime.of(14, 0), "Gymnase Jean-Moulin"), LocalDate.of(2026, 12, 1))
        assertEquals(LocalDate.of(2026, 12, 2), content.festiveDate)
        assertEquals(listOf("🕑 14 h 00", "📍 Gymnase Jean-Moulin"), content.lines)
        assertTrue(content.text.startsWith("Judo de Noé, mercredi 2 décembre à 14 h 00, Gymnase Jean-Moulin."))
        assertFalse(content.text.contains("note"))
        assertEquals("https://familia-93286.web.app/o/event/e1", content.link)
    }

    @Test
    fun `only a birthday gets the pennants, never an ordinary event`() {
        assertFalse(eventShare(context, event("Judo", null, null), LocalDate.of(2026, 12, 1)).birthday)
    }

    @Test
    fun `an event without hour nor place has no line`() {
        assertTrue(eventShare(context, event("Repas", null, " "), LocalDate.of(2026, 12, 1)).lines.isEmpty())
    }

    @Test
    fun `the cards of the mock-up are drawn in 4 by 5`() {
        val birthday = ShareContent(
            title = birthdayTitle(context, "Inès"),
            lines = listOf("🎂 41 ans · toute la famille est invitée"),
            text = "", link = "", festiveDate = LocalDate.of(2026, 12, 31), birthday = true,
        )
        val ordinary = eventShare(context, event("Judo de Noé", LocalTime.of(14, 0), "Gymnase Jean-Moulin, 12 rue des Lilas"), LocalDate.of(2026, 12, 1))
        val long = eventShare(
            context,
            event(
                "Grand repas de Noël avec toute la famille et les cousins de Valbrune",
                LocalTime.of(12, 30),
                "Chez Camille et Jules, au bout du chemin des vignes, Saint-Arnoult",
            ),
            LocalDate.of(2026, 12, 1),
        )
        for ((name, content) in listOf("anniversaire" to birthday, "ordinaire" to ordinary, "titre_long" to long)) {
            val bitmap = drawShareCard(context, content)
            assertEquals(1080, bitmap.width)
            assertEquals(1350, bitmap.height)
            File("build/outputs/roborazzi").mkdirs()
            File("build/outputs/roborazzi/partage_evenement_$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
