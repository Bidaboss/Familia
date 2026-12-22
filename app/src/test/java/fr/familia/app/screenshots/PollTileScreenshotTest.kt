package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.PollFeedCard
import fr.familia.app.feature.polls.FakePolls
import fr.familia.app.feature.polls.poll
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** La tuile sondage de la gazette (DESIGN-1 du 17/12): a free poll answered, a date poll, at 100 % and 130 %. Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1200dp-xxhdpi")
class PollTileScreenshotTest {

    private val tiles: @Composable () -> Unit = {
        val choice = poll("c1", kind = Poll.Kind.Choice).copy(question = "Pour le réveillon, un apéro avec punch ou kir ?", options = listOf("Punch", "Kir"))
        val dates = poll("d1", kind = Poll.Kind.Date).copy(question = "Quand fait-on la galette des rois ?")
        val polls = FakePolls(listOf(choice, dates)).apply {
            votes.value = mapOf(
                "c1" to listOf(
                    PollVote("adult2", choices = listOf(0), votedBy = "adult2"),
                    PollVote("admin1", choices = listOf(0), votedBy = "admin1"),
                    PollVote("kid1", choices = listOf(1), votedBy = "kid1"),
                ),
                "d1" to listOf(PollVote("admin1", listOf(DateAnswer.Yes, DateAnswer.Maybe), votedBy = "admin1")),
            )
        }
        val context = FeedContext(TestFamily.otherAdult, TestFamily.family, LocalDate.of(2026, 11, 20), readOnly = false)
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            PollFeedCard(choice, polls).Content(context)
            PollFeedCard(dates, polls).Content(context)
        }
    }

    @Test
    fun pollTile() = capture("gazette_tuile_sondage")

    @Test
    @Config(fontScale = 1.3f)
    fun pollTileFontScale130() = capture("gazette_tuile_sondage_police_130")

    @Test
    @Config(fontScale = 2f)
    fun pollTileFontScale200() = capture("gazette_tuile_sondage_police_200")

    @Test
    @Config(qualifiers = "+w320dp")
    fun pollTile320() = capture("gazette_tuile_sondage_320dp")

    private fun capture(name: String) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme { tiles() } }
    }
}
