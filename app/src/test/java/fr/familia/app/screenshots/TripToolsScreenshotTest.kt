package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.data.TripDocument
import fr.familia.app.core.data.TripDocumentKind
import fr.familia.app.core.data.TripDocumentType
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.PackingLine
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.money.Currencies
import fr.familia.app.core.money.RatesTable
import fr.familia.app.core.place.PlaceArticle
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamButtonTone
import fr.familia.app.core.ui.LocalFamTone
import fr.familia.app.feature.trips.TripPage
import fr.familia.app.feature.trips.detail.AboutPlaceCards
import fr.familia.app.feature.trips.detail.AboutPlacesLinks
import fr.familia.app.feature.trips.detail.ChecklistActions
import fr.familia.app.feature.trips.detail.previewTripDetail
import fr.familia.app.feature.trips.documents.DocumentsState
import fr.familia.app.feature.trips.documents.TripDocumentsScreen
import fr.familia.app.feature.trips.enrich.EnrichReading
import fr.familia.app.feature.trips.enrich.EnrichTarget
import fr.familia.app.feature.trips.enrich.EnrichUiState
import fr.familia.app.feature.trips.enrich.ProposedDestination
import fr.familia.app.feature.trips.enrich.ProposedPlace
import fr.familia.app.feature.trips.enrich.SkipReason
import fr.familia.app.feature.trips.enrich.Skipped
import fr.familia.app.feature.trips.enrich.TripEnrichScreen
import fr.familia.app.feature.trips.enrich.allKeys
import fr.familia.app.feature.trips.enrich.enrichPrompt
import fr.familia.app.feature.trips.money.RatesState
import fr.familia.app.feature.trips.money.TripMoneyScreen
import fr.familia.app.feature.trips.packing.BagOwner
import fr.familia.app.feature.trips.packing.BagUiState
import fr.familia.app.feature.trips.packing.PackingActions
import fr.familia.app.feature.trips.packing.PackingUiState
import fr.familia.app.feature.trips.packing.TripPackingScreen
import fr.familia.app.feature.trips.phrases.TripPhrasesScreen
import fr.familia.app.feature.trips.trace.TraceContent
import fr.familia.app.feature.trips.trace.TraceName
import fr.familia.app.feature.trips.trace.TraceNames
import fr.familia.app.feature.trips.trace.TracePoint
import fr.familia.app.feature.trips.trace.TraceScreen
import fr.familia.app.feature.trips.trace.TraceStep
import fr.familia.app.feature.trips.trace.TraceSummary
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The tools of a trip that had no capture (VOY-3, 21/12), light and at 200 % font size: Valise,
 * Documents, « À savoir », « Mon tracé », Phrases utiles, Monnaie, Enrichir avec une IA. Fictional
 * data; no network, no voice of the phone, no Mapbox token.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class TripToolsScreenshotTest {
    private val trip = previewTripDetail()
    private val rates = RatesTable(mapOf("NOK" to 11.72, "GBP" to 0.86, "JPY" to 163.4), LocalDate.of(2027, 8, 2))

    private val packing: @Composable () -> Unit = {
        TripPackingScreen(
            state = trip,
            bags = PackingUiState(
                listOf(
                    BagUiState(BagOwner("a", "Camille", isMe = true), listOf(PackingLine("Papiers d'identité", done = true), PackingLine("Chargeur de téléphone"), PackingLine("Maillot de bain"), PackingLine("Lunettes de soleil"))),
                    BagUiState(BagOwner("c", "Noé", isMe = false), listOf(PackingLine("Doudou"), PackingLine("Pyjama"))),
                ),
            ),
            checklist = ChecklistActions(myId = "a"),
            actions = PackingActions(),
            open = "a",
            onBack = {},
        )
    }

    private fun documents(list: List<TripDocument>): @Composable () -> Unit = {
        TripDocumentsScreen(
            loading = false,
            allowed = true,
            state = DocumentsState.Ready(list),
            sending = false,
            problem = null,
            canDelete = { it.ownerId == "a" },
            onAdd = {},
            onOpen = {},
            onDelete = {},
            onDismissProblem = {},
            onBack = {},
            people = listOf(traveller("a", "Camille"), traveller("b", "Inès")),
            meId = "a",
            onShare = {},
        )
    }

    private fun traveller(id: String, firstName: String) =
        Member(id, firstName, null, LocalDate.of(1990, 5, 1), "h1", MemberProfile.Adult, isAdmin = false, parentIds = emptyList(), uid = null)

    private val someDocuments = documents(
        listOf(
            document("d1", "a", "Camille", "Billets d'avion", TripDocumentKind.Ticket, TripDocumentType.Pdf, listOf("a", "b")),
            document("d2", "b", "Inès", "Réservation du gîte", TripDocumentKind.Booking, TripDocumentType.Pdf, listOf("a", "b")),
            document("d3", "a", "Camille", "Carte d'identité", TripDocumentKind.Paper, TripDocumentType.Jpeg, listOf("a")),
        ),
    )

    private fun document(id: String, ownerId: String, owner: String, title: String, kind: TripDocumentKind, type: TripDocumentType, sharedWith: List<String>) =
        TripDocument(id, ownerId, owner, title, kind, type, 420_000L, Instant.parse("2027-07-20T10:00:00Z"), sharedWith)

    private fun about(name: String, country: String, extract: String): @Composable () -> Unit = {
        TripPage(title = "À savoir", subtitle = "Voyage d'été", onBack = {}) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                AboutPlaceCards("s1", name, country, rates, PlaceArticle(name, extract, "https://example.org"), speaker = null, links = AboutPlacesLinks({}, {}, {}))
            }
        }
    }

    private val aboutNorway = about("Bergen", "NO", "Bergen est la deuxième ville de Norvège, entourée de sept montagnes.")

    // VOY-1: a country without a table says so in the card Langue.
    private val aboutJapan = about("Kyoto", "JP", "Kyoto fut la capitale impériale du Japon pendant plus de mille ans.")

    private val trace: @Composable () -> Unit = {
        val line = listOf(41.92 to 8.74, 41.93 to 8.72, 41.95 to 8.71, 41.97 to 8.69, 42.0 to 8.70)
        TraceScreen(
            TraceContent(
                dayNumber = 2,
                date = LocalDate.of(2027, 8, 3),
                place = "Ajaccio",
                summary = TraceSummary(
                    start = TracePoint(41.92, 8.74, 552),
                    end = TracePoint(42.0, 8.70, 1120),
                    steps = listOf(TraceStep(41.93, 8.72, 605, 700, 2.3), TraceStep(41.97, 8.69, 790, 900, 5.1)),
                    kmToEnd = 3.6,
                    km = 11.0,
                ),
                line = line,
                loading = false,
                names = TraceNames(TraceName("Port", known = false), listOf(TraceName("Marché", known = false), TraceName("Plage du Sud", known = true)), TraceName("Gîte", known = true)),
                shared = false,
                running = false,
                token = "",
                failed = false,
            ),
            {}, {}, {}, {},
        )
    }

    private val phrases: @Composable () -> Unit = {
        TripPhrasesScreen(loading = false, countries = listOf("GR", "HR"), speaker = null, onBack = {}, tripTitle = "Croisière d'été")
    }

    private val money: @Composable () -> Unit = {
        TripMoneyScreen(
            loading = false,
            currency = Currencies.of("NOK"),
            suggestions = listOf(Currencies.of("GBP")),
            rates = RatesState.Ready(rates),
            saveFailed = false,
            onChange = {},
            onRetry = {},
            onBack = {},
        )
    }

    private val reading = EnrichReading.Read(
        listOf(
            ProposedDestination(
                "Bastia", null, LocalDate.of(2027, 8, 10), LocalDate.of(2027, 8, 12),
                listOf(
                    ProposedPlace(TripPlaceKind.Lodging, "Hôtel du Vieux Port", "1 quai du Port", LocalTime.of(16, 0), "Vue sur la mer.", 120.0),
                    ProposedPlace(TripPlaceKind.Restaurant, "La Table bleue", null, LocalTime.of(19, 30), null, 25.0),
                ),
            ),
        ),
        listOf(Skipped("Calvi", SkipReason.OutsideTrip)),
    )

    private fun enrich(state: EnrichUiState): @Composable () -> Unit = {
        TripEnrichScreen(
            loading = false,
            allowed = true,
            destinations = trip.steps,
            prompt = enrichPrompt(trip.trip, trip.steps, EnrichTarget.Trip),
            state = state,
            onTarget = {}, onAnswer = {}, onRead = {}, onToggle = {}, onAdd = {}, onBack = {},
        )
    }

    private val enrichCopy = enrich(EnrichUiState())
    private val enrichCheck = enrich(EnrichUiState(reading = reading, ticked = allKeys(reading)))

    @Test
    fun packingLight() = capture("voyage_valise_clair", packing)

    @Test
    @Config(fontScale = 2f)
    fun packingFontScale200() = capture("voyage_valise_police_200", packing)

    @Test
    fun documentsLight() = capture("voyage_documents_clair", someDocuments)

    @Test
    @Config(fontScale = 2f)
    fun documentsFontScale200() = capture("voyage_documents_police_200", someDocuments)

    @Test
    fun documentsEmptyLight() = capture("voyage_documents_vide_clair", documents(emptyList()))

    @Test
    @Config(fontScale = 2f)
    fun documentsEmptyFontScale200() = capture("voyage_documents_vide_police_200", documents(emptyList()))

    @Test
    @Config(qualifiers = "w360dp-h1100dp-xxhdpi")
    fun aboutLight() = capture("voyage_a_savoir_clair", aboutNorway)

    @Test
    @Config(qualifiers = "w360dp-h1800dp-xxhdpi", fontScale = 2f)
    fun aboutFontScale200() = capture("voyage_a_savoir_police_200", aboutNorway)

    @Test
    fun aboutNoPhrasesLight() = capture("voyage_a_savoir_sans_phrases_clair", aboutJapan)

    @Test
    @Config(qualifiers = "w360dp-h1400dp-xxhdpi", fontScale = 2f)
    fun aboutNoPhrasesFontScale200() = capture("voyage_a_savoir_sans_phrases_police_200", aboutJapan)

    @Test
    fun traceLight() = capture("voyage_mon_trace_clair", trace)

    @Test
    @Config(fontScale = 2f)
    fun traceFontScale200() = capture("voyage_mon_trace_police_200", trace)

    /** Tall: the Greek letters and the Croatian accents, whole (VOY-1). */
    @Test
    @Config(qualifiers = "w360dp-h2200dp-xxhdpi")
    fun phrasesLight() = capture("voyage_phrases_clair", phrases)

    @Test
    @Config(fontScale = 2f)
    fun phrasesFontScale200() = capture("voyage_phrases_police_200", phrases)

    @Test
    fun moneyLight() = capture("voyage_monnaie_clair", money)

    @Test
    @Config(fontScale = 2f)
    fun moneyFontScale200() = capture("voyage_monnaie_police_200", money)

    @Test
    fun enrichCopyLight() = capture("voyage_ia_prompt_clair", enrichCopy)

    @Test
    @Config(fontScale = 2f)
    fun enrichCopyFontScale200() = capture("voyage_ia_prompt_police_200", enrichCopy)

    @Test
    fun enrichCheckLight() = capture("voyage_ia_validation_clair", enrichCheck)

    @Test
    @Config(fontScale = 2f)
    fun enrichCheckFontScale200() = capture("voyage_ia_validation_police_200", enrichCheck)

    private val dates: @Composable () -> Unit = {
        fr.familia.app.feature.trips.edit.TripDatesScreen(LocalDate.of(2027, 8, 2), LocalDate.of(2027, 8, 9), { _, _ -> }, {})
    }

    /** VOA-16: the whole title, on its own line. */
    @Test
    fun datesLight() = capture("voyage_dates_clair", dates)

    @Test
    @Config(fontScale = 2f)
    fun datesFontScale200() = capture("voyage_dates_police_200", dates)

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            // Navy buttons, as the pages of Voyages give them.
            FamiliaTheme(darkTheme = false) { CompositionLocalProvider(LocalFamTone provides FamButtonTone.Trip) { content() } }
        }
    }
}
