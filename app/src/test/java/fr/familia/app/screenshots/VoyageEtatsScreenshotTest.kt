package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import fr.familia.app.core.album.previewAlbumPhotos
import fr.familia.app.core.data.StoryEntry
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripFilm
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.data.TripVoiceNote
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.power.BatterySavingBanner
import fr.familia.app.feature.a11y.VoyageScreens
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.trips.carnet.AddTravelPlaceSheet
import fr.familia.app.feature.trips.detail.InsertSpot
import fr.familia.app.feature.trips.detail.StepReadSheet
import fr.familia.app.feature.trips.detail.TimelineActions
import fr.familia.app.feature.trips.detail.TimelineAddMenu
import fr.familia.app.feature.trips.detail.TodayStory
import fr.familia.app.feature.trips.detail.TripDetailScreen
import fr.familia.app.feature.trips.detail.TripDetailUiState
import fr.familia.app.feature.trips.detail.TripStoriesEntry
import fr.familia.app.feature.trips.detail.TripTimelineSection
import fr.familia.app.feature.trips.detail.previewTripDetail
import fr.familia.app.feature.trips.guest.GuestComment
import fr.familia.app.feature.trips.guest.GuestTripScreen
import fr.familia.app.feature.trips.list.TripsScreen
import fr.familia.app.feature.trips.list.TripsUiState
import fr.familia.app.feature.trips.list.previewTrips
import fr.familia.app.feature.trips.now.TripDeparture
import fr.familia.app.feature.trips.now.TripDepartureCard
import fr.familia.app.feature.trips.place.PlaceSearchResults
import fr.familia.app.feature.trips.place.PlaceSearchScreen
import fr.familia.app.feature.trips.place.PlaceSearchUiState
import fr.familia.app.feature.trips.place.SearchWait
import fr.familia.app.feature.trips.step.StepEditScreen
import fr.familia.app.feature.trips.step.previewStepEditState
import fr.familia.app.feature.trips.story.StoriesScreen
import fr.familia.app.feature.trips.story.StoryElements
import fr.familia.app.feature.trips.story.StoryViewerContent
import fr.familia.app.feature.trips.voice.VoiceNoteDialog
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Voyages in the states and text sizes no capture showed (audit design du 21/12, lot 1). The map and the globe (Mapbox) are not drawn under Robolectric. Fictional trips. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class VoyageEtatsScreenshotTest {

    private val state = previewTripDetail()
    private val trip = state.trip
    private val day2 = trip.startDate.plusDays(1)

    @Test
    fun stepRead() {
        captureWindowLooks("etape_lecture_vol") { StepReadSheet(state.steps[0], day2, {}) }
        captureWindowLooks("etape_lecture_voiture", looks = listOf(Look.Normal, Look.Text200)) { StepReadSheet(state.steps[2], day2, {}) }
    }

    /** « Le trajet » as who goes sees it: the « + » between the steps, the places, a voice note. */
    private val timeline = TimelineActions(
        onAddPlace = { _, _, _ -> },
        onPlaceDay = { _, _ -> },
        onInsertStep = { _, _ -> },
        onEnrich = {},
        places = mapOf(
            "s2" to listOf(
                TripPlace("p1", "s2", TripPlaceKind.Lodging, "Gîte des Pins", null, null, null, null, null),
                TripPlace("p2", "s2", TripPlaceKind.Spot, "Phare de la Pointe", null, null, null, LocalTime.of(14, 30), null, day = trip.startDate),
                TripPlace("p3", "s2", TripPlaceKind.Restaurant, "Crêperie du Port", null, null, null, null, null),
            ),
        ),
        voiceNotes = mapOf("s2" to listOf(TripVoiceNote("n1", "a", "Camille", "s2", 42, Instant.parse("2027-08-03T10:00:00Z")))),
    )

    @Test
    fun timeline() = captureLooks("voyage_trajet_plus", height = 2400) {
        Surface { Column(Modifier.padding(16.dp)) { TripTimelineSection(trip, state.steps, timeline, today = day2) } }
    }

    @Test
    fun timelineAddMenu() = captureWindowLooks("voyage_trajet_menu_plus") {
        Column(Modifier.padding(16.dp)) {
            TimelineAddMenu(expanded = true, {}, InsertSpot(day2, "s2", state.steps[1], "Porto"), timeline, hasDestination = true)
        }
    }

    /** The page of a trip abroad, under way: « À savoir », « Stories » and « Story du jour ». */
    @Test
    fun tripPage() = captureLooks("voyage_page_en_cours", height = 2600) {
        TripDetailScreen(
            state.copy(today = day2), {}, {}, {}, {}, {}, {}, {},
            photos = previewAlbumPhotos(),
            illustrated = true,
            onOpenPacking = {},
            packingCount = 3,
            onOpenDocuments = {},
            onOpenMap = {},
            satelliteToken = "",
            timeline = timeline,
            onOpenAbout = {},
            stories = TripStoriesEntry(onOpen = {}, dot = true, today = TodayStory(emptyList(), mine = 3, startedBy = "Inès", added = false, onShare = {})),
        )
    }

    @Test
    fun otherFamilyTrip() = captureLooks("voyages_autre_famille", height = 1600) {
        Surface {
            TripsScreen(
                previewTrips().let { all -> all.copy(upcoming = all.upcoming.map { it.copy(family = FamilyTag("f2", "Les cousins de Bretagne", 4)) }) },
                {}, {}, {}, null,
            )
        }
    }

    @Test
    fun guestTrip() = captureLooks("voyage_invite", height = 2000) {
        GuestTripScreen(
            "1", trip, state.steps, previewAlbumPhotos().photos,
            films = listOf(TripFilm("f1", "a", "Camille", "s1", trip.startDate, 24, 8, null)),
            endFilm = null,
            comments = listOf(GuestComment("c1", "Inès", "Quelle belle arrivée !")),
            canComment = true, onBack = {}, onSend = {},
        )
    }

    @Test
    fun departure() = captureLooks("voyage_depart_carte") {
        Surface {
            Column(Modifier.padding(16.dp)) {
                TripDepartureCard(TripDeparture("t1", "Vacances d'été", "La Samoure", tomorrow = true), onPacking = {}, onOpen = {})
                BatterySavingBanner(Modifier.padding(top = 16.dp))
            }
        }
    }

    /** The screens the checks of accessibility already build. */
    @Test
    fun destinationAndDates() {
        page("voyage_destination_page", "the page of a destination", 2200)
        page("voyage_dates", "the dates of a trip", 1500)
        page("voyage_ou_allez_vous", "where are you going", 1000)
    }

    @Test
    fun forms() {
        page("voyage_nouveau_page", "a new trip", 2600)
        captureLooks("voyage_etape_page", height = 2200) { Surface { StepEditScreen(previewStepEditState(), {}, {}, {}, {}) } }
        page("voyage_hebergement_page", "a new accommodation", 2400)
        page("voyage_restaurant_page", "a restaurant, with « Choisir un autre »", 2400)
        page("voyage_lieu_lecture", "a spot, for a follower", 1500)
    }

    @Test
    fun placeSearch() {
        page("voyage_recherche_restaurant", "the search of a restaurant", 1500)
        page("voyage_recherche_erreur", "the search of a spot, no answer", 1100)
        fun search(name: String, state: PlaceSearchUiState) = captureLooks(name) { Surface { PlaceSearchScreen(state, "Ajaccio", {}, {}, {}, {}, {}) } }
        search("voyage_recherche_longue", PlaceSearchUiState(TripPlaceKind.Restaurant, wait = SearchWait.Long, searching = true))
        search("voyage_recherche_bloquee", PlaceSearchUiState(TripPlaceKind.Restaurant, wait = SearchWait.VeryLong, searching = true))
        search("voyage_recherche_sans_point", PlaceSearchUiState(TripPlaceKind.Restaurant, results = PlaceSearchResults.NoPoint))
    }

    @Test
    fun stepWord() {
        page("etape_mot_ecrire", "the word of a step, to write", 1700)
        page("etape_mot_lire", "the word of a step, to read, with comments", 1700)
    }

    private val ines = Member("ines", "Inès", null, null, "h1", MemberProfile.Adult, false, emptyList(), null, colorIndex = 0)
    private val family = Family(emptyList(), listOf(ines, ines.copy(id = "camille", firstName = "Camille", colorIndex = 1)))
    private val ocean = Trip("t1", "Océan", LocalDate.of(2027, 4, 11), LocalDate.of(2027, 4, 15), listOf("ines", "camille"), listOf("ines", "camille"), "ines", "Inès")
    private val story = TripStory(
        day = LocalDate.of(2027, 4, 13),
        authorId = "ines",
        authorName = "Inès",
        caption = "Première baignade de Noé ! L'eau était fraîche mais personne n'a voulu sortir 🌊",
        entries = mapOf(
            "ines" to StoryEntry("Inès", (1..6).map { "ines_$it" }, listOf(StoryVideo("v1", Instant.parse("2027-04-13T10:00:00Z"), 18))),
            "camille" to StoryEntry("Camille", listOf("camille_1"), emptyList()),
        ),
        createdAt = Instant.parse("2027-04-13T17:12:00Z"),
    )

    @Test
    fun stories() {
        fun page(name: String, stories: List<TripStory>, failed: Boolean = false) = captureLooks(name, height = 1700) {
            StoriesScreen(
                ocean, emptyList(), LocalDate.of(2027, 4, 14), stories, "ines", isParticipant = true, onShare = {}, onPlay = {},
                onRemoveMine = { _, _, _ -> }, onCaption = { _, _ -> }, onRemoveAll = {}, failed = failed, onBack = {},
            )
        }
        page("stories_page", listOf(story))
        page("stories_page_vide", emptyList())
        page("stories_page_erreur", listOf(story), failed = true)
    }

    @Test
    fun storyViewer() = captureLooks("story_visionneuse_page", looks = listOf(Look.Text130, Look.Text200, Look.Narrow)) {
        StoryViewerContent(
            StoryElements.shown(ocean, story, emptyList(), "Port-Bleu"),
            FeedContext(family.members[1], family, LocalDate.of(2027, 4, 13), readOnly = false),
            env = null, onClose = {}, startAt = 2, autoPlay = false,
        )
    }

    @Test
    fun voiceNote() = captureWindowLooks("note_vocale_fenetre") { VoiceNoteDialog("Porto", { _, _ -> }, {}) }

    @Test
    fun handAddedTrip() = captureWindowLooks("carnet_ajout_voyage", height = 1300) {
        AddTravelPlaceSheet(LocalDate.of(2027, 1, 10), saving = false, failed = false, suggest = { emptyList() }, onSave = { _, _, _, _ -> }, onDismiss = {})
    }

    @Test
    fun tripStates() {
        captureLooks("voyage_etat_erreur") { TripDetailScreen(TripDetailUiState.Error, {}, {}, {}, {}, {}, {}, {}) }
        captureLooks("voyages_etat_erreur") { Surface { TripsScreen(TripsUiState.Error, {}, {}, {}, null) } }
    }

    private fun page(name: String, screen: String, height: Int) = captureLooks(name, height = height) { Surface { VoyageScreens.screen(screen)() } }
}
