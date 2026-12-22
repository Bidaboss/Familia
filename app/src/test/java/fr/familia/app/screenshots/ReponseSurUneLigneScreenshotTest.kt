package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DateAnswer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.PollVote
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.form.RsvpChoices
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.events.detail.Answerer
import fr.familia.app.feature.events.detail.EventDetailScreen
import fr.familia.app.feature.events.detail.previewEventDetail
import fr.familia.app.feature.events.detail.previewShortcuts
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.PollFeedCard
import fr.familia.app.feature.home.MyDayBanner
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.polls.FakePolls
import fr.familia.app.feature.polls.poll
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * « Je viens · Peut-être · Non » on one line (AUDIT-3 of 19/12, maquette gazette-allegee-reponse-FIGE-v2,
 * section 4): À la une with nothing answered and inactive (Voir comme), the date poll, and the page of
 * the event for me and 2 children. At 100, 130 and 200 % on 360 dp, and at 100 % on 320 dp: one line
 * at 100 % even on 320 dp, stacked at 200 %. The app is always light. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h2000dp-xxhdpi")
class ReponseSurUneLigneScreenshotTest {

    private val tiles: @Composable () -> Unit = {
        val dates = poll("d1", kind = Poll.Kind.Date, options = listOf("2027-01-03", "2027-01-10"))
            .copy(question = "Galette des rois : quel dimanche ?")
        val polls = FakePolls(listOf(dates)).apply {
            votes.value = mapOf("d1" to listOf(PollVote("admin1", listOf(DateAnswer.Yes, DateAnswer.Maybe), votedBy = "admin1")))
        }
        val line = MyDayLine("e1", "🎉", "Repas de fête", "Demain · 19 h 30", "Répondre", onAnswer = {}, onAction = {})
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            MyDayBanner(listOf(line), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
            // Voir comme: the track shows, inactive at 45 % (rule 16).
            RsvpChoices(RsvpStatus.Maybe, onChoose = {}, enabled = false)
            PollFeedCard(dates, polls).Content(FeedContext(TestFamily.adult, TestFamily.family, LocalDate.of(2026, 11, 20), readOnly = false))
        }
    }

    private val page: @Composable () -> Unit = {
        fun member(id: String, name: String) = Member(id, name, null, null, "h1", MemberProfile.ChildWithoutApp, false, emptyList(), null)
        val base = previewEventDetail()
        val state = base.copy(
            answerers = listOf(
                base.answerers.first(),
                Answerer(member("c", "Noé"), null, isMe = false),
                Answerer(member("d", "Lou"), RsvpStatus.No, isMe = false),
            ),
        )
        EventDetailScreen(state, { _, _ -> }, {}, {}, {}, onAddToCalendar = {}, shortcuts = previewShortcuts())
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme(darkTheme = false) { content() } }
    }

    @Test
    fun tiles100() = capture("reponse_une_ligne_tuiles_100", tiles)

    @Test
    @Config(fontScale = 1.3f)
    fun tiles130() = capture("reponse_une_ligne_tuiles_130", tiles)

    @Test
    @Config(fontScale = 2f, qualifiers = "w360dp-h3200dp-xxhdpi")
    fun tiles200() = capture("reponse_une_ligne_tuiles_200", tiles)

    @Test
    @Config(qualifiers = "w320dp-h2000dp-xxhdpi")
    fun tiles320() = capture("reponse_une_ligne_tuiles_320dp", tiles)

    @Test
    fun page100() = capture("reponse_une_ligne_page_evenement_100", page)

    @Test
    @Config(fontScale = 1.3f)
    fun page130() = capture("reponse_une_ligne_page_evenement_130", page)

    @Test
    @Config(fontScale = 2f, qualifiers = "w360dp-h3200dp-xxhdpi")
    fun page200() = capture("reponse_une_ligne_page_evenement_200", page)

    @Test
    @Config(qualifiers = "w320dp-h2000dp-xxhdpi")
    fun page320() = capture("reponse_une_ligne_page_evenement_320dp", page)
}
