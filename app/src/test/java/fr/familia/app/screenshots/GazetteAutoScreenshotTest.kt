package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.ThisDay
import fr.familia.app.core.model.ThisDayEvent
import fr.familia.app.core.model.defiMembers
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.DefiTicket
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.GazetteTileGap
import fr.familia.app.feature.feed.ThisDayTicket
import fr.familia.app.feature.feed.YearTileFeedCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * The automatic tiles as « tickets » v2 (spec-tuiles-gazette-v2, lot 3): L'image du jour, the défi,
 * an event and Notre année, in light, in dark and with the font at 130 %. No image is loaded.
 * Fictional family.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1800dp-xxhdpi")
class GazetteAutoScreenshotTest {

    private val today = LocalDate.of(2026, 12, 4)
    private val day = ThisDay(
        day = today,
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Lac.jpg/1280px-Lac.jpg",
        imageWidth = 4000,
        imageHeight = 2667,
        caption = "Un lac de montagne au lever du soleil.",
        author = "Jean Exemple",
        license = "CC BY-SA 4.0",
        pageUrl = null,
        events = listOf(ThisDayEvent(1804, "Un sacre."), ThisDayEvent(1805, "Une victoire."), ThisDayEvent(1997, "Une convention.")),
        eventsUrl = null,
    )
    private val defi = MonthDefi(
        YearMonth.of(2026, 12),
        DefiDraft("🏆", "Cuisiner une recette d'un autre pays", "Montrez le plat et racontez d'où il vient.", "Je relève le défi", DefiColor.Forest),
        participantIds = setOf("adult1"),
    )
    private val event = Event(
        "e1", "Raclette", today.plusDays(2), LocalTime.of(19, 0), "Chez Noé", null,
        EventTarget.ForFamily, TestFamily.family.members.first().id, TestFamily.family.members.first().firstName,
        createdAt = Instant.parse("2026-12-04T09:00:00Z"),
    )

    private fun capture(name: String, dark: Boolean, scale: Float) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = dark) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    val context = FeedContext(TestFamily.family.members.first(), TestFamily.family, today, false)
                    Column(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(GazetteTileGap),
                    ) {
                        ThisDayTicket(day, eventsOpen = false, onEvents = {}, onImage = {})
                        DefiTicket(defi, defiMembers(TestFamily.family), today, myShares = 0, onOpen = {}, onShare = {})
                        EventFeedCard(event, canAnswer = false, rsvps = null, comments = null).Content(context)
                        YearTileFeedCard(2026).Content(context)
                    }
                }
            }
        }
    }

    @Test
    fun light() = capture("gazette_v2_auto_clair", dark = false, scale = 1f)

    @Test
    fun dark() = capture("gazette_v2_auto_sombre", dark = true, scale = 1f)

    @Test
    fun bigFont() = capture("gazette_v2_auto_police_130", dark = false, scale = 1.3f)

    @Test
    fun hugeFont() = capture("gazette_v2_auto_police_200", dark = false, scale = 2f)
}
