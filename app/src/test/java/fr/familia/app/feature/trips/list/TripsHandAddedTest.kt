package fr.familia.app.feature.trips.list

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.model.TravelPlace
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The destinations added by hand to the carnet (récit 107, règle 38) show in « Souvenirs ». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class TripsHandAddedTest {

    @get:Rule
    val compose = createComposeRule()

    private val place = TravelPlace(
        id = "p1", name = "Lisbonne", country = "Portugal", countryCode = "PT",
        lat = 38.72, lng = -9.14, date = LocalDate.now().minusDays(1), days = 4,
    )

    @Test
    fun `a destination added by hand is a card of Souvenirs that opens the carnet`() {
        var opened = 0
        compose.setContent {
            FamiliaTheme {
                TripsScreen(previewTrips(), {}, {}, {}, {}, onOpenCarnet = { opened++ }, handAdded = listOf(place))
            }
        }
        compose.onNodeWithText("Souvenirs", substring = true, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Lisbonne, ", substring = true).performClick()
        assertEquals(1, opened)
        compose.onNodeWithContentDescription("Ajouté à la main", substring = true).assertExists()
    }

    @Test
    fun `a child with no trip but a destination added by hand still finds it in Souvenirs`() {
        val empty = TripsUiState.Success(emptyList(), emptyList(), emptyList(), LocalDate.now(), canCreate = false)
        compose.setContent {
            FamiliaTheme { TripsScreen(empty, {}, {}, {}, {}, onOpenCarnet = {}, handAdded = listOf(place)) }
        }
        compose.onNodeWithText("Souvenirs", substring = true, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Lisbonne, ", substring = true).assertExists()
    }

    @Test
    fun `a trip of several places added by hand is one card of Souvenirs, its places inside`() {
        val start = LocalDate.now().minusDays(20)
        fun stop(id: String, name: String, day: Long, days: Int) = TravelPlace(
            id = id, name = name, country = "Portugal", countryCode = "PT", lat = 38.72, lng = -9.14,
            date = start.plusDays(day), days = days, tripId = "t1", tripName = "Le tour des îles",
        )
        val trip = listOf(stop("a", "Samoure", 0, 3), stop("b", "Camilles", 3, 2), stop("c", "Noé", 5, 1))
        val empty = TripsUiState.Success(emptyList(), emptyList(), emptyList(), LocalDate.now(), canCreate = false)
        compose.setContent {
            FamiliaTheme { TripsScreen(empty, {}, {}, {}, {}, onOpenCarnet = {}, handAdded = trip) }
        }
        compose.onNodeWithText("Souvenirs", substring = true, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Le tour des îles, ", substring = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("Samoure · 3\u00A0j, Camilles · 2\u00A0j, Noé · 1\u00A0j", substring = true).assertExists()
        compose.onAllNodesWithContentDescription("Camilles, ", substring = true).assertCountEquals(0)
    }
}
