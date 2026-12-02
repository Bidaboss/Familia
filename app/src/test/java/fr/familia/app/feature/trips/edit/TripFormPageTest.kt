package fr.familia.app.feature.trips.edit

import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.ui.PickGroup
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Formulaire du voyage v1 (01/12): the bottom button, and the households open at first. Fictional names. */
class TripFormPageTest {
    private fun member(id: String, household: String) = Member(id, id, null, null, household, MemberProfile.Adult, false, emptyList(), null)
    private val day = LocalDate.of(2027, 8, 3)

    @Test
    fun aNewTripIsCreatedOnceItHasANameAndItsDates() {
        assertFalse(tripActionEnabled(TripForm(), isNew = true, hasChanges = true))
        assertFalse(tripActionEnabled(TripForm(title = "Été", startDate = day), isNew = true, hasChanges = true))
        assertFalse(tripActionEnabled(TripForm(title = "  ", startDate = day, endDate = day), isNew = true, hasChanges = true))
        assertTrue(tripActionEnabled(TripForm(title = "Été", startDate = day, endDate = day), isNew = true, hasChanges = false))
    }

    @Test
    fun aTripIsSavedOnlyOnceSomethingChanged() {
        val form = TripForm(title = "Été", startDate = day, endDate = day)
        assertFalse(tripActionEnabled(form, isNew = false, hasChanges = false))
        assertTrue(tripActionEnabled(form, isNew = false, hasChanges = true))
    }

    @Test
    fun onlyTheHouseholdOfTheCreatorIsOpenAtFirstAndOnlyForANewTrip() {
        val groups = listOf(
            PickGroup("Foyer de Lou", listOf(member("lou", "h1"), member("sam", "h1"))),
            PickGroup("Foyer de Noé", listOf(member("noe", "h2"))),
        )
        assertEquals(setOf("Foyer de Lou"), openedHouseholds(groups, locked = setOf("lou"), isNew = true))
        assertEquals(emptySet<String>(), openedHouseholds(groups, locked = setOf("lou"), isNew = false))
    }
}
