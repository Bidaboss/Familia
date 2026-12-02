package fr.familia.app.feature.trips.edit

import org.junit.Assert.assertEquals
import org.junit.Test

/** The second line of a proposed place (vague 2, « Où allez-vous ? » and « Nouvelle destination »). */
class PlaceSubtitleTest {
    @Test fun regionThenCountry() = assertEquals("Vestland · Norvège", placeSubtitle("Bergen", "Vestland", "NO"))

    @Test fun countryAloneWithoutRegion() = assertEquals("Espagne", placeSubtitle("Séville", null, "es"))

    @Test fun neverTheNameAgain() = assertEquals("France", placeSubtitle("Corse", "Corse", "FR"))

    @Test fun aCountryIsNotSaidTwice() = assertEquals("", placeSubtitle("Portugal", "Portugal", "PT"))

    @Test fun nothingKnownNothingShown() = assertEquals("", placeSubtitle("Port-Joie", " ", null))
}
