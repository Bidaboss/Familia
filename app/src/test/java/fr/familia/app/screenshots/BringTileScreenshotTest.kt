package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.BringList
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.FakeRsvps
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.events.bring.FakeBring
import fr.familia.app.feature.feed.BringFeedCard
import fr.familia.app.feature.feed.FeedContext
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/** La carte « À apporter » de la gazette (récit 155, DESIGN-1 du 17/12): open, not answered, everything taken; 100 % and 130 %. Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h2000dp-xxhdpi")
class BringTileScreenshotTest {

    private val tiles: @Composable () -> Unit = {
        val event = TestFamily.event("e1", TestFamily.admin, date = LocalDate.of(2026, 12, 26)).copy(title = "Raclette du réveillon", place = "Chez l'admin")
        val list = BringList("e1", event.date, lines = 7, taken = 3, firstAt = Instant.parse("2026-12-17T18:00:00Z"))
        val lines = listOf(
            BringItem("b1", "Le pain", "admin1", null, null),
            BringItem("b2", "Le dessert", "admin1", null, null, recipeId = "r1"),
            BringItem("b3", "Les cornichons", "admin1", null, null),
            BringItem("b4", "Les boissons", "admin1", null, null, many = true, takerIds = listOf("adult2", "kid1")),
            BringItem("b5", "Le fromage", "admin1", "adult1", "Adult1"),
            BringItem("b6", "La charcuterie", "admin1", "admin1", "Admin1"),
            BringItem("b7", "Les pommes de terre", "admin1", "adult2", "Adult2"),
        )
        val open = FakeBring(lines)
        val done = FakeBring(lines.map { if (it.many || it.takerId != null) it else it.copy(takerId = "adult1", takerName = "Adult1") })
        val answered = FakeRsvps().apply { answers.value = mapOf("e1" to listOf(Rsvp("adult1", RsvpStatus.Yes, "adult1"), Rsvp("adult2", RsvpStatus.Yes, "adult2"))) }
        val context = FeedContext(TestFamily.adult, TestFamily.family, LocalDate.of(2026, 12, 20), readOnly = false)
        val newcomer = FeedContext(TestFamily.kid, TestFamily.family, LocalDate.of(2026, 12, 20), readOnly = false)
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            BringFeedCard(list, event, open, answered).Content(context)
            BringFeedCard(list, event, open, answered).Content(newcomer)
            BringFeedCard(list.copy(taken = 7), event, done, answered).Content(context)
        }
    }

    @Test
    fun bringTile() = capture("gazette_tuile_a_apporter")

    @Test
    @Config(fontScale = 1.3f)
    fun bringTileFontScale130() = capture("gazette_tuile_a_apporter_police_130")

    @Test
    @Config(fontScale = 2f)
    fun bringTileFontScale200() = capture("gazette_tuile_a_apporter_police_200")

    private fun capture(name: String) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme { tiles() } }
    }
}
