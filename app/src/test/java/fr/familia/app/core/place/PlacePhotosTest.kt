package fr.familia.app.core.place

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacePhotosTest {
    private val summary = """
        {"type":"standard","title":"Samoure",
         "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Vieux_Port_Samoure.jpg/320px-Vieux_Port_Samoure.jpg"},
         "originalimage":{"source":"https://upload.wikimedia.org/wikipedia/commons/a/ab/Vieux_Port_Samoure.jpg"}}
    """.trimIndent()

    @Test
    fun theImageOfASummaryIsAskedWideWithItsFile() {
        val image = parseSummaryImage(summary)!!
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Vieux_Port_Samoure.jpg/${PHOTO_WIDTH}px-Vieux_Port_Samoure.jpg", image.url)
        assertEquals("Vieux_Port_Samoure.jpg", image.file)
    }

    @Test
    fun aDisambiguationADrawingOrNoImageGiveNothing() {
        assertNull(parseSummaryImage("""{"type":"disambiguation","thumbnail":{"source":"https://upload.wikimedia.org/x/320px-a.jpg"}}"""))
        assertNull(parseSummaryImage("""{"type":"standard","title":"Paris"}"""))
        assertNull(
            parseSummaryImage(
                """{"type":"standard","thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/1/12/Blason.svg/320px-Blason.svg.png"},"originalimage":{"source":"https://upload.wikimedia.org/wikipedia/commons/1/12/Blason.svg"}}""",
            ),
        )
        assertNull(parseSummaryImage("pas du json"))
    }

    @Test
    fun theCreditSaysTheAuthorAndTheLicenceWithoutHtml() {
        val info = """{"query":{"pages":[{"imageinfo":[{"extmetadata":{
            "Artist":{"value":"<a href=\"//commons.wikimedia.org/wiki/User:Jean\">Jean&nbsp;Dupont</a>"},
            "LicenseShortName":{"value":"CC BY-SA 4.0"}}}]}]}}"""
        assertEquals("Jean Dupont, CC BY-SA 4.0, Wikimedia Commons", parseCredit(info))
        assertEquals("Wikimedia Commons", parseCredit("""{"query":{"pages":[{"imageinfo":[{"extmetadata":{}}]}]}}"""))
        assertNull(parseCredit("""{"query":{"pages":[{"missing":true}]}}"""))
    }

    @Test
    fun addressesAreEncoded() {
        assertEquals("https://fr.wikipedia.org/api/rest_v1/page/summary/La_Samoure", photoSummaryUrl(" La Samoure "))
        assertEquals(
            "https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&prop=imageinfo&iiprop=extmetadata&titles=File%3APort+%C3%A9t%C3%A9.jpg",
            commonsInfoUrl("Port été.jpg"),
        )
    }

    @Test
    fun aMontageOrATallImageIsSkippedForTheNextOne() {
        val montage = """{"type":"standard","thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Montage_Samoure.jpg/320px-Montage_Samoure.jpg"},"originalimage":{"source":"https://upload.wikimedia.org/wikipedia/commons/a/ab/Montage_Samoure.jpg"}}"""
        assertNull(parseSummaryImage(montage))
        val tall = """{"type":"standard","thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Samoure.jpg/320px-Samoure.jpg","width":320,"height":800}}"""
        assertNull(parseSummaryImage(tall))
        val pages = """{"query":{"pages":[
            {"index":1,"thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Samoure.jpg/320px-Samoure.jpg","width":320,"height":800}},
            {"index":2,"thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/Plage.jpg/320px-Plage.jpg","width":320,"height":213}}
        ]}}"""
        assertEquals("Plage.jpg", parseNearbyImage(pages)!!.file)
    }

    @Test
    fun aThrottledAnswerWaitsWhatTheServerAsksWithinLimits() {
        assertEquals(1_000L, retryPauseMs(null))
        assertEquals(2_000L, retryPauseMs("2"))
        assertEquals(2_000L, retryPauseMs("120"))
        assertEquals(500L, retryPauseMs("0"))
        assertEquals(1_000L, retryPauseMs("tout à l'heure"))
    }

    @Test
    fun aThrottledAnswerOrAMissingPageIsNotAPlantage() {
        assertEquals(false, reportsRefusal(429))
        assertEquals(false, reportsRefusal(404))
        assertEquals(true, reportsRefusal(403))
        assertEquals(true, reportsRefusal(503))
    }

    @Test
    fun onlyARealAnswerIsKeptForTheSession() {
        // Retour du 02/12: Wikimedia slowing down is not « no photo », the next display asks again.
        assertTrue(keepable(Result.success(null)))
        assertTrue(keepable(Result.success(PlacePhoto("https://upload.wikimedia.org/a.jpg", DEFAULT_CREDIT))))
        assertFalse(keepable(Result.failure(PhotoThrottled())))
        assertFalse(keepable(Result.failure(java.io.IOException())))
        assertFalse(keepable(null))
    }

    @Test
    fun aSlowDownIsNotWrittenToPlantages() {
        assertNull(refusal(Result.failure(PhotoThrottled())))
        assertEquals("délai dépassé", refusal(null))
        assertEquals("IOException", refusal(Result.failure(java.io.IOException())))
    }

    @Test
    fun theCoversTryAgainAfterThePauseSpreadOverHalfAMinute() {
        val delays = listOf("Escale A", "Escale B", "Escale C", "Escale D").map { coverRetryDelayMs(it.hashCode()) }
        delays.forEach { assertTrue(it in 35_000L..55_000L) }
        assertTrue(coverRetryDelayMs(-7) in 35_000L..55_000L)
    }

    @Test
    fun aCountryInBracketsIsTriedWithout() {
        assertEquals(listOf("Port-Joie (Norvège)", "Port-Joie"), titleCandidates("Port-Joie (Norvège)"))
        assertEquals(listOf("Bourg-Clair, Vendée (France)", "Bourg-Clair"), titleCandidates("Bourg-Clair, Vendée (France)"))
        assertEquals("Port-Joie", withoutQualifier(" Port-Joie ( Norvège ) ".replace("( ", "(")))
        // Not a place in brackets: the words stay as written.
        assertNull(withoutQualifier("En mer (vers Port-Joie)"))
        assertNull(withoutQualifier("Port-Joie"))
        assertNull(withoutQualifier("(Norvège)"))
        assertEquals(listOf("En mer (vers Port-Joie)"), titleCandidates("En mer (vers Port-Joie)"))
    }

    @Test
    fun searchingAgainForgetsTheNameAndThePointOfThePlaceOnly() {
        val lat = 60.1
        val lng = 7.25
        listOf("Port-Joie", "@60.100,7.250", "@60.100,7.250-Quai.jpg", "wd10@60.100,7.250-Port-Joie", "wd40@60.100,7.250-Port-Joie")
            .forEach { assertTrue(it, keptFor(it, "Port-Joie", lat, lng)) }
        listOf("Clairval", "@60.101,7.250", "@60.100,7.2501", "wd10@45.000,1.000-Port-Joie")
            .forEach { assertFalse(it, keptFor(it, "Port-Joie", lat, lng)) }
        assertTrue(keptFor("Port-Joie", "Port-Joie", null, null))
        assertFalse(keptFor("@60.100,7.250", "Port-Joie", null, null))
    }
}
