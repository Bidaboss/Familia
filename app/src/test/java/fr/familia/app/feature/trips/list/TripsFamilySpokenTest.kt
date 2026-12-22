package fr.familia.app.feature.trips.list

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** VOA-109: TalkBack names the family of a trip shared with another family. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class TripsFamilySpokenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `the card of a shared trip says its family`() {
        val trips = previewTrips()
        val shared = trips.upcoming.first().copy(family = FamilyTag("f2", "Les Cousins", 1))
        rule.setContent { FamiliaTheme { TripsScreen(trips.copy(upcoming = listOf(shared)), {}, {}, {}, {}) } }
        rule.onNodeWithContentDescription("voyage de la famille «\u00A0Les Cousins\u00A0»", substring = true).assertExists()
    }
}
