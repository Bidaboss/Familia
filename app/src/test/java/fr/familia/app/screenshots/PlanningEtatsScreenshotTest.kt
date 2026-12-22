package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyConfig
import fr.familia.app.core.model.CustodyDays
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Poll
import fr.familia.app.feature.calendarfeed.CalendarFeedScreen
import fr.familia.app.feature.calendarfeed.CalendarFeedState
import fr.familia.app.feature.events.edit.EventEditScreen
import fr.familia.app.feature.events.edit.previewEventState
import fr.familia.app.feature.joinme.JoinMeScreen
import fr.familia.app.feature.joinme.JoinMeUiState
import fr.familia.app.feature.joinme.PlaceLookup
import fr.familia.app.feature.joinme.previewJoinMeForm
import fr.familia.app.feature.planning.PlanningCustody
import fr.familia.app.feature.planning.PlanningMode
import fr.familia.app.feature.planning.PlanningScreen
import fr.familia.app.feature.planning.PlanningUiState
import fr.familia.app.feature.planning.previewPlanning
import fr.familia.app.feature.polls.detail.PollDetailScreen
import fr.familia.app.feature.polls.detail.PollDetailUiState
import fr.familia.app.feature.polls.detail.previewHelpDetail
import fr.familia.app.feature.polls.detail.previewPollDetail
import fr.familia.app.feature.polls.edit.PollEditScreen
import fr.familia.app.feature.polls.edit.PollEditUiState
import fr.familia.app.feature.polls.edit.previewPollEdit
import fr.familia.app.feature.polls.list.PollsScreen
import fr.familia.app.feature.polls.list.previewPolls
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/** Planning, polls, « Rejoignez-moi » and the event form in the states and text sizes no capture showed (audit design du 21/12, lot 1). Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class PlanningEtatsScreenshotTest {

    private val today = LocalDate.of(2026, 12, 19)
    private val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val martin = FamilyTag("root", "Famille Martin", 0)
    private val cousins = FamilyTag("f2", "Les cousins de Bretagne", 4)

    private fun planning(
        state: PlanningUiState,
        mode: PlanningMode = PlanningMode.Week,
        custody: PlanningCustody? = null,
        startDay: LocalDate? = null,
    ): @Composable () -> Unit = {
        Surface {
            PlanningScreen(
                state, {}, camille, {},
                onShareBirthday = {}, initialMode = mode, onAddEvent = {}, onAddPoll = {}, onOpenPolls = {},
                startDay = startDay, custody = custody,
            )
        }
    }

    @Test
    fun calendarFeed() {
        captureLooks("agenda_lien", height = 1500) {
            Surface { CalendarFeedScreen(CalendarFeedState.Ready("https://exemple.invalid/agenda/abcdef0123456789.ics"), busy = false, {}, {}) }
        }
        captureLooks("agenda_lien_absent", height = 1100) { Surface { CalendarFeedScreen(CalendarFeedState.Ready(null), busy = false, {}, {}) } }
        captureLooks("agenda_lien_erreur") { Surface { CalendarFeedScreen(CalendarFeedState.Error, busy = false, {}, {}) } }
    }

    /** The day of the trip, whose card no other capture shows. */
    @Test
    fun tripDay() = captureLooks("planning_jour_voyage", height = 1500, content = planning(previewPlanning(), startDay = LocalDate.of(2026, 12, 22)))

    @Test
    fun emptyDay() = captureLooks("planning_jour_vide", height = 1100, content = planning(previewPlanning(), startDay = LocalDate.of(2026, 12, 21)))

    /** The filter « Les deux » of a member of two families, and the mark of each event. */
    @Test
    fun twoFamilies() {
        val state = previewPlanning().let { all ->
            all.copy(
                families = listOf(martin, cousins),
                days = all.days.map { day ->
                    day.copy(
                        items = day.items.mapIndexed { i, item -> item.copy(family = if (i % 2 == 0) martin else cousins) },
                        trips = day.trips.map { it.copy(family = cousins) },
                    )
                },
            )
        }
        captureLooks("planning_deux_familles", height = 1500, content = planning(state, startDay = LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun month() {
        captureLooks("planning_mois_garde", height = 1500, content = planning(previewPlanning(), PlanningMode.Month, garde))
        captureLooks("planning_mois_vide", height = 1500, content = planning(PlanningUiState.Success(emptyList(), today), PlanningMode.Month))
        captureLooks("planning_mois_erreur", content = planning(PlanningUiState.Error, PlanningMode.Month))
    }

    @Test
    fun custodyWeek() = captureLooks(
        "garde_planning_page",
        height = 1500,
        looks = listOf(Look.Text130, Look.Narrow),
        content = planning(previewPlanning(), custody = garde),
    )

    /** « Aujourd'hui » is another day than the one looked at. */
    @Test
    fun todayNotChosen() = captureLooks(
        "planning_aujourdhui_non_choisi",
        content = planning(previewPlanning().copy(today = LocalDate.of(2026, 12, 18)), startDay = LocalDate.of(2026, 12, 20)),
    )

    @Test
    fun pollList() = captureLooks("sondages_liste_bas", height = 2400) { Surface { PollsScreen(previewPolls(), {}, {}, {}, {}, today = pollDay) } }

    @Test
    fun pollForm() {
        captureLooks("sondage_nouveau_page", height = 2600) { Surface { form(previewPollEdit()) } }
        captureLooks("sondage_nouveau_choix_page", height = 2600) { Surface { form(previewPollEdit(Poll.Kind.Choice)) } }
    }

    @Test
    fun pollDetail() {
        captureLooks("sondage_date_page", height = 3200) { Surface { detail(previewPollDetail()) } }
        captureLooks("sondage_choix_page", height = 2400) { Surface { detail(previewPollDetail(Poll.Kind.Choice)) } }
        captureLooks("sondage_coup_de_main_page", height = 2000) { Surface { detail(previewHelpDetail()) } }
        val chosen = previewPollDetail().let { open ->
            open.copy(
                poll = open.poll.copy(closed = true, chosen = 0),
                isOpen = false,
                answers = emptyList(),
                results = open.results.map { it.copy(isChosen = it.index == 0) },
            )
        }
        captureLooks("sondage_retenue_page", height = 2400) { Surface { detail(chosen) } }
    }

    @Test
    fun joinMe() {
        captureLooks("rejoignez_moi_page", height = 1900) { Surface { joinMe(previewJoinMeForm()) } }
        captureLooks("rejoignez_moi_recherche", height = 1500) { Surface { joinMe(previewJoinMeForm().copy(lookup = PlaceLookup.Searching)) } }
        captureLooks("rejoignez_moi_sans_position", height = 1500) { Surface { joinMe(previewJoinMeForm().copy(lookup = PlaceLookup.NoPosition)) } }
        captureLooks("rejoignez_moi_envoi_echoue", height = 2600) { Surface { joinMe(previewJoinMeForm().copy(sendFailed = true)) } }
    }

    @Test
    fun eventForm() = captureLooks("evenement_formulaire_page", height = 2600) { Surface { EventEditScreen(previewEventState(), {}, {}, {}, {}) } }

    private val pollDay = LocalDate.of(2026, 11, 20)

    private val garde = PlanningCustody(
        Custody(
            CustodyConfig("Enfants Camille", "Le Val-de-Brume", "Port-Joie", "papa", "h1", "a"),
            CustodyDays((16..20).map { LocalDate.of(2026, 12, it) }.toSet(), hasUrl = true, readAt = Instant.parse("2026-12-19T06:02:00Z"), found = 2, error = null),
        ),
        Family(
            listOf(Household("h1", "Foyer Un")),
            listOf(camille, Member("c", "Noé", null, LocalDate.of(2016, 12, 20), "h1", MemberProfile.ChildWithoutApp, false, listOf("a"), null)),
        ),
    )

    @Composable
    private fun form(state: PollEditUiState.Editing) = PollEditScreen(state, {}, {}, {}, {}, {}, {}, {}, today = pollDay)

    @Composable
    private fun detail(state: PollDetailUiState.Success) = PollDetailScreen(state, { _, _, _ -> }, { _, _ -> }, {}, {}, { _, _ -> }, {}, {}, {}, {}, today = pollDay)

    @Composable
    private fun joinMe(state: JoinMeUiState) = JoinMeScreen(state, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}
