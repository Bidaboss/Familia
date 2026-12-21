package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.EventFeedCard
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.members.admin.SecretSongRow
import fr.familia.app.feature.members.admin.SongState
import fr.familia.app.feature.secrets.SecretSongInfo
import fr.familia.app.feature.usage.UsageReportScreen
import fr.familia.app.feature.usage.previewUsageState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * The screens the design audit of 21/12 could not see in the captures: the card of an event come
 * back up 3 days before (« c'est dans 3 jours », then « c'est demain »), the report added up for all
 * the families with a family not read, and the line « Musique » of the hidden surprises.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class Finitions2112ScreenshotTest {

    private val adult = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val other = Member("b", "Noé", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), listOf(adult, other))
    private val today = LocalDate.of(2026, 12, 21)

    private fun comingBack(vararg days: Long): FeedState {
        val cards = days.mapIndexed { i, inDays ->
            val event = Event(
                "e$i", if (inDays == 1L) "Galette des rois" else "Repas de Noël", today.plusDays(inDays), LocalTime.of(19, 30), "Chez Inès", null,
                EventTarget.ForFamily, "b", "Noé", createdAt = Instant.parse("2026-12-10T08:40:00Z"),
            )
            // Come back up in la gazette 3 days before: after its creation.
            EventFeedCard(event, canAnswer = true, rsvps = null, comments = null, at = Instant.parse("2026-12-21T07:00:00Z").minusSeconds(60L * i))
        }
        return FeedState(cards = cards, context = FeedContext(adult, family, today, false), unseen = 0, canLoadMore = false, onMore = {}, onSeen = {})
    }

    @Test
    fun eventComingBack() = capture("gazette_evenement_dans_3_jours") { Surface { FeedList(comingBack(3, 1), onPublish = {}) } }

    @Test
    @Config(fontScale = 2f)
    fun eventComingBackFontScale200() = capture("gazette_evenement_dans_3_jours_police_200") { Surface { FeedList(comingBack(3), onPublish = {}) } }

    @Test
    fun usageAllFamilies() = capture("utilisation_toutes_familles") {
        val day = LocalDate.of(2026, 11, 30)
        val state = previewUsageState(day).copy(familyNames = listOf("Famille Martin", "Les cousins de Bretagne"), missing = listOf("Famille Leroy"))
        UsageReportScreen(state, onRetry = {}, onBack = {}, today = day)
    }

    @Test
    fun songLine() = capture("surprises_musique_ligne") {
        Surface {
            Column(Modifier.padding(16.dp)) {
                SecretSongRow(SongState.Shown(SecretSongInfo("Joyeux anniversaire.mp3", 2_400_000)), onClick = {})
                SecretSongRow(SongState.Refused, onClick = {})
                SecretSongRow(SongState.Failed, onClick = {})
            }
        }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme(darkTheme = false) { content() } }
    }
}
