package fr.familia.app.screenshots

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.StoryTicket
import fr.familia.app.feature.trips.story.StoryElements
import fr.familia.app.feature.trips.story.StoryViewerContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * La story du jour (récit 142, lot 3), to compare with story-journee-FIGE-v1, écrans C et D: the
 * ticket of the gazette (not seen, seen, 200 %, dark theme) and the viewer. The photos do not load
 * in the tests: their place shows empty. Fictional first names and places.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class StoryScreenshotTest {
    private val start = LocalDate.of(2027, 4, 11)
    private fun member(id: String, name: String, color: Int) =
        Member(id, name, null, null, "h1", MemberProfile.Adult, isAdmin = false, parentIds = emptyList(), uid = null, colorIndex = color)

    private val ines = member("ines", "Inès", 0)
    private val family = Family(emptyList(), listOf(ines, member("camille", "Camille", 1), member("lou", "Lou", 2), member("noe", "Noé", 3)))
    private val trip = Trip("t1", "Océan", start, start.plusDays(4), listOf("ines", "camille", "lou", "noe"), family.members.map { it.id }, "ines", "Inès")
    private val story = TripStory(
        day = start.plusDays(2),
        authorId = "ines",
        authorName = "Inès",
        caption = "Première baignade de Noé ! L'eau était fraîche mais personne n'a voulu sortir 🌊",
        entries = mapOf(
            "ines" to StoryEntry("Inès", (1..6).map { "ines_$it" }, listOf(StoryVideo("v1", Instant.parse("2027-04-13T10:00:00Z"), 18))),
            "camille" to StoryEntry("Camille", listOf("camille_1"), emptyList()),
        ),
        createdAt = Instant.parse("2027-04-13T17:12:00Z"),
    )
    private val shown = StoryElements.shown(trip, story, emptyList(), "Port-Bleu")
    private val companions = StoryElements.companions(trip, "ines", family)

    private fun ticket(unseen: Boolean): @Composable () -> Unit = {
        Surface {
            StoryTicket(shown, ines, companions, unseen, member = { id -> family.members.firstOrNull { it.id == id } }, onOpen = {}, modifier = Modifier.padding(12.dp), animate = false)
        }
    }

    @Test
    fun notSeen() = capture("story_carte_non_vue", ticket(true))

    @Test
    fun seen() = capture("story_carte_vue", ticket(false))

    @Test
    @Config(fontScale = 2f)
    fun notSeen200() = capture("story_carte_200", ticket(true))

    @Test
    fun notSeenDark() = capture("story_carte_sombre", ticket(true), darkTheme = true)

    @Test
    fun viewer() = capture("story_visionneuse", {
        StoryViewerContent(shown, FeedContext(family.members[1], family, start.plusDays(2), readOnly = false), env = null, onClose = {}, startAt = 2, autoPlay = false)
    })

    private fun capture(name: String, content: @Composable () -> Unit, darkTheme: Boolean = false) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
