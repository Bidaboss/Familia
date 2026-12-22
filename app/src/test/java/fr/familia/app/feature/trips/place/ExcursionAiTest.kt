package fr.familia.app.feature.trips.place

import fr.familia.app.feature.trips.enrich.EnrichReading
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Récit 138: « ✨ Remplir avec une IA » on a new excursion, from the link of its page. */
class ExcursionAiTest {

    private val answer = """
        Voici le résumé :
        ```json
        { "nom": "Geirangerfjord en bateau", "depart": "09:00", "duree": "3\u00A0h", "prix": 79,
          "rencontre": "Quai 3, port de Port-Joie", "presentation": "Croisière de 3\u00A0h dans le fjord. Commentaire en français." }
        ```
    """.trimIndent()

    @Test
    fun `only a web link is taken`() {
        assertEquals("https://exemple.test/excursion/fjord", excursionLink("  https://exemple.test/excursion/fjord "))
        assertEquals("http://exemple.test/a", excursionLink("http://exemple.test/a"))
        assertNull(excursionLink(""))
        assertNull(excursionLink("exemple.test/excursion"))
        assertNull(excursionLink("javascript:alert(1)"))
        assertNull(excursionLink("https://exemple.test/a b"))
        assertNull(excursionLink("https://localhost"))
        assertNull(excursionLink("https://exemple.test/" + "a".repeat(ExcursionAi.MAX_LINK)))
    }

    @Test
    fun `the prompt carries the link and the six keys, nothing of the family`() {
        val prompt = excursionPrompt("https://exemple.test/excursion/fjord", "NOK")
        assertTrue(prompt.contains("Lien : https://exemple.test/excursion/fjord"))
        listOf("\"nom\"", "\"depart\"", "\"duree\"", "\"prix\"", "\"rencontre\"", "\"presentation\"").forEach { assertTrue(it, prompt.contains(it)) }
        assertTrue(prompt.contains("nombre en NOK"))
        assertTrue(excursionPrompt("https://exemple.test/a", null).contains("nombre en EUR"))
        assertFalse(prompt.contains("réservation"))
    }

    @Test
    fun `a good answer fills the six values, even wrapped in a code block`() {
        val read = readExcursionAnswer(answer) as ExcursionReading.Read
        assertEquals(
            ExcursionFill(
                name = "Geirangerfjord en bateau",
                departure = LocalTime.of(9, 0),
                durationMinutes = 180,
                cost = 79.0,
                meetingPoint = "Quai 3, port de Port-Joie",
                presentation = "Croisière de 3\u00A0h dans le fjord. Commentaire en français.",
            ),
            read.fill,
        )
        assertEquals(AiField.entries.toSet(), read.fill.fields)
    }

    @Test
    fun `values are read in their usual French forms`() {
        val fill = (readExcursionAnswer("""{"nom": "Fjord", "depart": "9h30", "duree": "2\u00A0h\u00A030", "prix": "79,50 €"}""") as ExcursionReading.Read).fill
        assertEquals(LocalTime.of(9, 30), fill.departure)
        assertEquals(150, fill.durationMinutes)
        assertEquals(79.5, fill.cost!!, 0.0)
        val numbers = (readExcursionAnswer("""{"nom": "Fjord", "depart": "14h", "duree": 3}""") as ExcursionReading.Read).fill
        assertEquals(LocalTime.of(14, 0), numbers.departure)
        assertEquals(180, numbers.durationMinutes)
    }

    @Test
    fun `wrong or unknown values are left empty`() {
        val fill = (
            readExcursionAnswer(
                """{"nom": "Fjord", "depart": "matin", "duree": "48\u00A0h", "prix": -5, "rencontre": null, "presentation": 12, "jour": "2026-09-02", "reservation": "AB12"}""",
            ) as ExcursionReading.Read
            ).fill
        assertEquals(ExcursionFill(name = "Fjord"), fill)
        assertEquals(setOf(AiField.Name), fill.fields)
    }

    @Test
    fun `a text with a link is dropped, texts are cleaned and cut`() {
        val fill = (
            readExcursionAnswer(
                """{"nom": "Fjord‮ en\n bateau", "rencontre": "voir www.exemple.com", "presentation": "${"a".repeat(800)}"}""",
            ) as ExcursionReading.Read
            ).fill
        assertEquals("Fjord en bateau", fill.name)
        assertNull(fill.meetingPoint)
        assertEquals(MAX_EXCURSION_PRESENTATION, fill.presentation!!.length)
    }

    @Test
    fun `an answer that gives nothing says why, with the words of Enrichir`() {
        assertEquals(EnrichReading.Refused.Empty, (readExcursionAnswer("  ") as ExcursionReading.Refused).why)
        assertEquals(EnrichReading.Refused.NotJson, (readExcursionAnswer("Je ne peux pas ouvrir ce lien.") as ExcursionReading.Refused).why)
        assertEquals(EnrichReading.Refused.NotJson, (readExcursionAnswer("{ pas du json }") as ExcursionReading.Refused).why)
        assertEquals(EnrichReading.Refused.NothingToAdd, (readExcursionAnswer("""{"nom": null, "prix": null}""") as ExcursionReading.Refused).why)
        assertEquals(EnrichReading.Refused.TooLong, (readExcursionAnswer("{" + " ".repeat(ExcursionAi.MAX_ANSWER) + "}") as ExcursionReading.Refused).why)
    }

    @Test
    fun `filling keeps the day, who organises it and the booking, and what the answer does not give`() {
        val day = LocalDate.of(2026, 9, 2)
        val typed = PlaceForm(name = "Mon nom", day = day, byShip = false, bookingNumber = "AB12", note = "Bonnes chaussures", cost = "60")
        val filled = typed.fill(ExcursionFill(name = "Fjord", departure = LocalTime.of(9, 0), durationMinutes = 150, presentation = "Belle balade."))
        assertEquals("Fjord", filled.name)
        assertEquals(LocalTime.of(9, 0), filled.arriveTime)
        assertEquals("2\u00A0h\u00A030", filled.duration)
        assertEquals("Belle balade.", filled.presentation)
        assertEquals("60", filled.cost)
        assertEquals(day, filled.day)
        assertFalse(filled.byShip)
        assertEquals("AB12", filled.bookingNumber)
        assertEquals("Bonnes chaussures", filled.note)
        assertEquals("79", PlaceForm().fill(ExcursionFill(cost = 79.0)).cost)
    }

    @Test
    fun `a field changed by hand loses its mark`() {
        val before = PlaceForm(name = "Fjord", duration = "3\u00A0h", presentation = "Belle balade.")
        val marks = setOf(AiField.Name, AiField.Duration, AiField.Presentation)
        assertEquals(marks, keptAiMarks(marks, before, before.copy(bookingNumber = "AB12", byShip = false)))
        assertEquals(setOf(AiField.Duration, AiField.Presentation), keptAiMarks(marks, before, before.copy(name = "Fjord en bateau")))
    }
}
