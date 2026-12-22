package fr.familia.app.feature.trips.phrases

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.TripStep
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhraseBookTest {
    @Test
    fun everyLanguageHasTenCompletePhrases() {
        PhraseLanguage.entries.forEach { language ->
            val phrases = PhraseBook.phrases(language)
            assertEquals(language.name, PhraseBook.COUNT, phrases.size)
            phrases.forEach { phrase ->
                assertTrue(language.name + " " + phrase, phrase.french.isNotBlank() && phrase.local.isNotBlank() && phrase.pronunciation.isNotBlank())
            }
            // The same ten sentences in every language, in the same order.
            assertEquals(PhraseBook.phrases(PhraseLanguage.Spanish).map { it.french }, phrases.map { it.french })
        }
    }

    @Test
    fun frenchPhrasesKeepTheSignWithTheWord() {
        // « Combien ça coûte ? » : U+00A0 before « ? ! : ; », never an ordinary space (the sign could go alone
        // to the next line) nor U+202F (the fonts of the app have none). Same rule as TypographyTest.
        PhraseLanguage.entries.flatMap { PhraseBook.phrases(it) }.forEach { phrase ->
            assertTrue(phrase.french, !Regex("[ \u202F][?!:;]").containsMatchIn(phrase.french))
        }
    }

    @Test
    fun franceHasNoPhrases() {
        assertNull(PhraseBook.languageOf("FR"))
        assertNull(PhraseBook.languageOf(null))
        assertNull(PhraseBook.languageOf("JP"))
    }

    @Test
    fun countriesMapToTheirLanguage() {
        assertEquals(PhraseLanguage.Spanish, PhraseBook.languageOf("es"))
        assertEquals(PhraseLanguage.Portuguese, PhraseBook.languageOf("PT"))
        assertEquals(PhraseLanguage.Brazilian, PhraseBook.languageOf("BR"))
        assertEquals(PhraseLanguage.German, PhraseBook.languageOf("AT"))
        assertEquals(PhraseLanguage.Norwegian, PhraseBook.languageOf("no"))
        // VOY-1 (21/12): Greece and Cyprus speak Greek, Croatia Croatian, with the voice of their country.
        assertEquals(PhraseLanguage.Greek, PhraseBook.languageOf("GR"))
        assertEquals(PhraseLanguage.Greek, PhraseBook.languageOf("cy"))
        assertEquals(PhraseLanguage.Croatian, PhraseBook.languageOf("HR"))
        assertEquals("el", PhraseLanguage.Greek.locale.language)
        assertEquals("hr", PhraseLanguage.Croatian.locale.language)
        assertEquals(PhraseBook.COUNT, PhraseBook.phrases(PhraseLanguage.Greek).size)
        assertEquals(PhraseBook.COUNT, PhraseBook.phrases(PhraseLanguage.Croatian).size)
    }

    @Test
    fun greekPhrasesKeepTheGreekScriptForTheVoiceAndALatinPronunciation() {
        PhraseBook.phrases(PhraseLanguage.Greek).forEach { phrase ->
            assertTrue(phrase.local, phrase.local.any { it in '\u0370'..'\u03FF' })
            assertTrue(phrase.pronunciation, phrase.pronunciation.none { it in '\u0370'..'\u03FF' })
        }
    }

    @Test
    fun `a country abroad without a table says it has no phrases yet, never France`() {
        assertEquals("JP", stepWithoutPhrases("jp"))
        assertNull(stepWithoutPhrases("FR"))
        // Where French is spoken, there is nothing to learn: no message either.
        listOf("BE", "CH", "LU", "MC", "RE", "gp").forEach { assertNull(it, stepWithoutPhrases(it)) }
        assertNull(stepWithoutPhrases(null))
        assertNull(stepWithoutPhrases("GR"))
        assertNull(stepWithoutPhrases("HR"))
        assertNull(stepWithoutPhrases("ES"))
    }

    @Test
    fun abroadKeepsOrderOnceEachAndDropsFranceAndUnknown() {
        assertEquals(listOf("ES", "PT"), PhraseBook.abroad(listOf("fr", "ES", "es", "JP", "PT", "FR")))
    }

    @Test
    fun stepsAbroadAreFoundFromTheirPositionOnlyOnce() = runBlocking {
        fun step(id: String, lat: Double?, lng: Double?) = TripStep(
            id = id, type = StepType.Activity, place = id, departDate = LocalDate.of(2027, 7, 1),
            departTime = null, arriveDate = null, arriveTime = null, note = null, lat = lat, lng = lng,
        )
        var asked = 0
        val found = TripCountries.abroad(listOf(step("a", 41.38, 2.17), step("b", 41.381, 2.171), step("c", null, null), step("d", 45.76, 4.83))) { lat, _ ->
            asked++
            if (lat > 44) "FR" else "ES"
        }
        assertEquals(listOf("ES"), found)
        // The second step is on the same tenth of a degree as the first, and the third has no point.
        assertEquals(2, asked)
    }

    @Test
    fun `the page of a step abroad shows the first phrases of its language, nothing in France`() {
        val spain = stepPhrases("es")!!
        assertEquals("ES", spain.country)
        assertEquals(PhraseLanguage.Spanish, spain.language)
        assertEquals(PhraseBook.phrases(PhraseLanguage.Spanish).take(STEP_PHRASES_SHOWN), spain.phrases)
        assertEquals(PhraseLanguage.Brazilian, stepPhrases("BR")?.language)
        assertNull(stepPhrases("FR"))
        assertNull(stepPhrases(null))
        // A country abroad without a table yet (Japan) shows nothing rather than a wrong language.
        assertNull(stepPhrases("JP"))
    }

    @Test
    fun `a country without a table is said, France and a known country are not`() {
        assertEquals(listOf("JP"), PhraseBook.withoutTable(listOf("fr", "jp", "ES", "JP", "BE")))
    }
}
