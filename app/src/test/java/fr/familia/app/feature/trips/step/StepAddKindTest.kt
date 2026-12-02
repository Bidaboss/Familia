package fr.familia.app.feature.trips.step

import fr.familia.app.core.model.StepType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepAddKindTest {
    @Test fun aDestinationAsksNoType() = assertTrue(stepTypeOptions(StepAddKind.Destination, null).isEmpty())

    @Test fun aTransportChoosesItsWay() = assertEquals(TRANSPORT_TYPES, stepTypeOptions(StepAddKind.Transport, null))

    @Test fun anExistingStayAsksNoType() = assertTrue(stepTypeOptions(null, StepType.Lodging).isEmpty())

    @Test fun anExistingTrainStaysATransport() = assertEquals(TRANSPORT_TYPES, stepTypeOptions(null, StepType.Train))

    @Test fun anOldActivityCanBecomeADestination() = assertEquals(StepType.entries, stepTypeOptions(null, StepType.Activity))

    @Test fun withoutKindAllTypesAsBefore() = assertEquals(StepType.entries, stepTypeOptions(null, null))

    @Test fun presetTypes() {
        assertEquals(StepType.Lodging, presetStepType(StepAddKind.Destination))
        assertEquals(StepType.Car, presetStepType(StepAddKind.Transport))
        assertNull(presetStepType(null))
    }

    @Test fun aCruiseGoesByBoatARoadTripByCar() {
        assertEquals(StepType.Boat, presetStepType(StepAddKind.Transport, fr.familia.app.core.model.TripKind.Cruise))
        assertEquals(StepType.Car, presetStepType(StepAddKind.Transport, fr.familia.app.core.model.TripKind.RoadTrip))
        assertEquals(StepType.Lodging, presetStepType(StepAddKind.Destination, fr.familia.app.core.model.TripKind.Cruise))
        assertTrue(StepType.Boat in TRANSPORT_TYPES)
    }

    @Test fun theTitleSaysWhatIsAdded() {
        TRANSPORT_TYPES.forEach { assertEquals(StepSubject.Transport, stepSubject(it)) }
        assertEquals(StepSubject.Destination, stepSubject(StepType.Lodging))
        assertEquals(StepSubject.Step, stepSubject(StepType.Activity))
    }

    @Test fun aNewTransportIsGreyUntilAPlaceAndADay() {
        val day = java.time.LocalDate.of(2027, 8, 2)
        assertFalse(stepActionEnabled(StepForm(type = StepType.Train), isNew = true, hasChanges = true))
        assertFalse(stepActionEnabled(StepForm(type = StepType.Train, place = "Port-Joie → "), isNew = true, hasChanges = true))
        assertFalse(stepActionEnabled(StepForm(type = StepType.Train, departDate = day), isNew = true, hasChanges = true))
        assertTrue(stepActionEnabled(StepForm(type = StepType.Train, place = "Port-Joie → ", departDate = day), isNew = true, hasChanges = false))
    }

    @Test fun aTooLongNoteDoesNotGreyTheButtonItIsSaidAfterTheTap() {
        val form = StepForm(type = StepType.Lodging, place = "Ajaccio", departDate = java.time.LocalDate.of(2027, 8, 2), note = "x".repeat(MAX_STEP_NOTE + 1))
        assertTrue(stepActionEnabled(form, isNew = true, hasChanges = true))
    }

    @Test fun saveIsGreyUntilSomethingChanged() {
        val form = StepForm(type = StepType.Lodging, place = "Ajaccio", departDate = java.time.LocalDate.of(2027, 8, 2))
        assertFalse(stepActionEnabled(form, isNew = false, hasChanges = false))
        assertTrue(stepActionEnabled(form, isNew = false, hasChanges = true))
    }
}
