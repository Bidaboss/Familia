package fr.familia.app.feature.trips.carnet

import fr.familia.app.core.data.TravelPlaceRepository
import fr.familia.app.core.model.TravelPlace
import fr.familia.app.core.place.Place
import fr.familia.app.core.place.PlaceLocator
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.trips.FakeTrips
import fr.familia.app.feature.trips.TestTrips
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** « Carnet de baroudeur » (récit 107): fed by the finished trips the member took part in, and the hand-added ones. */
class CarnetViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 24)

    /** Every point in Portugal west of -8.8, Morocco south of 35, France elsewhere. */
    private class FakeLocator : PlaceLocator {
        override suspend fun currentPosition(): Pair<Double, Double>? = null
        override suspend fun addressOf(lat: Double, lng: Double): String? = null
        override suspend fun countryCodeOf(lat: Double, lng: Double): String? = when {
            lat < 35 -> "ma"
            lng < -8.8 -> "pt"
            else -> "fr"
        }
        override suspend fun find(query: String): Place? = null
        override suspend fun expand(shortLink: String): String? = null
    }

    private class FakePlaces : TravelPlaceRepository {
        val places = MutableStateFlow<Map<String, List<TravelPlace>>>(emptyMap())
        private var made = 0
        override fun observePlaces(memberId: String): Flow<List<TravelPlace>> = places.map { it[memberId].orEmpty() }
        override suspend fun addPlace(memberId: String, place: TravelPlace) {
            places.value = places.value + (memberId to (places.value[memberId].orEmpty() + place.copy(id = "p${made++}")))
        }
        override suspend fun deletePlace(memberId: String, placeId: String) {
            places.value = places.value.mapValues { (_, list) -> list.filterNot { it.id == placeId } }
        }
        val left = mutableListOf<String>()
        override suspend fun leaveShared(memberId: String, tripKey: String, placeIds: List<String>) {
            left += tripKey
            deletePlaces(memberId, placeIds)
        }
    }

    private fun past(id: String, participants: List<String>) =
        TestTrips.trip(id = id, participants = participants, start = LocalDate.of(2025, 5, 1), end = LocalDate.of(2025, 5, 5))

    @Test
    fun `only the finished trips the member took part in count`() = runTest {
        val trips = FakeTrips(
            initial = listOf(
                past("t1", listOf("adult1")),
                past("t2", listOf("adult2")),
                TestTrips.trip(id = "t3", participants = listOf("adult1")),
            ),
            steps = mapOf(
                "t1" to listOf(TestTrips.step("s1", LocalDate.of(2025, 5, 1), lat = 38.7, lng = -9.1)),
                "t2" to listOf(TestTrips.step("s2", LocalDate.of(2025, 5, 1), lat = 31.6, lng = -8.0)),
            ),
        )
        val vm = CarnetViewModel(trips, null, FakePlaces(), FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.uiState.collect {} }
        val ready = vm.uiState.first { it is CarnetUiState.Ready } as CarnetUiState.Ready
        assertEquals(1, ready.carnet.trips)
        assertEquals(listOf("FR", "PT"), ready.carnet.stamps.map { it.code })
        assertEquals(5, ready.carnet.days)
        job.cancel()
    }

    @Test
    fun `a trip that ends today counts the same day, one that ends tomorrow not yet`() = runTest {
        val trips = FakeTrips(
            initial = listOf(
                TestTrips.trip(id = "t1", participants = listOf("adult1"), start = today.minusDays(3), end = today),
                TestTrips.trip(id = "t2", participants = listOf("adult1"), start = today.minusDays(3), end = today.plusDays(1)),
            ),
            steps = mapOf("t1" to listOf(TestTrips.step("s1", today.minusDays(3), lat = 38.7, lng = -9.1))),
        )
        val vm = CarnetViewModel(trips, null, FakePlaces(), FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.uiState.collect {} }
        val ready = vm.uiState.first { it is CarnetUiState.Ready } as CarnetUiState.Ready
        assertEquals(1, ready.carnet.trips)
        job.cancel()
    }

    @Test
    fun `a hand-added destination comes in the carnet with its country`() = runTest {
        val places = FakePlaces()
        val vm = CarnetViewModel(FakeTrips(initial = emptyList()), null, places, FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.uiState.collect {} }
        vm.add(Place(31.63, -8.0, address = "Marrakech, Maroc"), LocalDate.of(2019, 4, 2), 5)
        assertEquals(AddState.Saved, vm.adding.value)
        val saved = places.places.value["adult1"].orEmpty().single()
        assertEquals("Marrakech", saved.name)
        assertEquals("MA", saved.countryCode)
        val ready = vm.uiState.first { (it as? CarnetUiState.Ready)?.manual?.isNotEmpty() == true } as CarnetUiState.Ready
        assertEquals(listOf("FR", "MA"), ready.carnet.stamps.map { it.code })
        assertEquals(0, ready.carnet.km)
        assertEquals(1, ready.carnet.manualPoints.size)
        assertTrue(Continent.Africa in ready.carnet.continents)
        vm.remove(saved.id)
        assertTrue(places.places.value["adult1"].orEmpty().isEmpty())
        job.cancel()
    }

    @Test
    fun `a trip of several places counts once, its places one after the other`() = runTest {
        val places = FakePlaces()
        val vm = CarnetViewModel(FakeTrips(initial = emptyList()), null, places, FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.uiState.collect {} }
        val start = LocalDate.of(2025, 9, 6)
        vm.addTrip(
            "Les îles",
            start,
            listOf(
                Place(31.63, -8.0, address = "Marrakech, Maroc") to 3,
                Place(33.57, -7.59, address = "Casablanca, Maroc") to 3,
                Place(34.02, -6.84, address = "Rabat, Maroc") to 2,
            ),
        )
        assertEquals(AddState.Saved, vm.adding.value)
        val saved = places.places.value["adult1"].orEmpty()
        assertEquals(listOf(start, start.plusDays(3), start.plusDays(6)), saved.map { it.date })
        assertTrue(saved.all { it.tripName == "Les îles" })
        val ready = vm.uiState.first { (it as? CarnetUiState.Ready)?.manual?.size == 3 } as CarnetUiState.Ready
        assertEquals(1, ready.carnet.trips)
        assertEquals(8, ready.carnet.days)
        assertEquals(3, ready.carnet.destinations)
        vm.removeTrip(manualGroups(ready.manual).single())
        assertTrue(places.places.value["adult1"].orEmpty().isEmpty())
        job.cancel()
    }

    @Test
    fun `editing a trip replaces its places, renamed, reordered, with the days changed`() = runTest {
        val places = FakePlaces()
        val vm = CarnetViewModel(FakeTrips(initial = emptyList()), null, places, FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.uiState.collect {} }
        val start = LocalDate.of(2025, 9, 6)
        vm.addTrip(
            null,
            start,
            listOf(
                Place(31.63, -8.0, address = "Samoure 281 00, Maroc") to 1,
                Place(33.57, -7.59, address = "Camilles, Maroc") to 1,
            ),
        )
        val before = vm.uiState.first { (it as? CarnetUiState.Ready)?.manual?.size == 2 } as CarnetUiState.Ready
        val trip = manualGroups(before.manual).single()
        vm.resetAdding()
        vm.addTrip(
            "Le grand tour",
            start.minusDays(1),
            listOf(
                Place(33.57, -7.59, name = "Camilles", countryCode = "MA") to 2,
                Place(31.63, -8.0, name = "Samoure", countryCode = "MA") to 3,
                Place(38.7, -9.1, address = "Noé, Portugal") to 1,
            ),
            replacing = trip,
        )
        assertEquals(AddState.Saved, vm.adding.value)
        val saved = places.places.value["adult1"].orEmpty()
        assertEquals(listOf("Camilles", "Samoure", "Noé"), saved.map { it.name })
        assertTrue(saved.none { it.id in trip.places.map { old -> old.id } })
        assertEquals(listOf(start.minusDays(1), start.plusDays(1), start.plusDays(4)), saved.map { it.date })
        assertTrue(saved.all { it.tripName == "Le grand tour" })
        val ready = vm.uiState.first { (it as? CarnetUiState.Ready)?.manual?.size == 3 } as CarnetUiState.Ready
        assertEquals(1, ready.carnet.trips)
        assertEquals(6, ready.carnet.days)
        assertEquals(listOf("FR", "MA", "PT"), ready.carnet.stamps.map { it.code })
        job.cancel()
    }

    @Test
    fun `« Avec qui ? » offers every member, with the app or not, me aside`() = runTest {
        val vm = CarnetViewModel(FakeTrips(initial = emptyList()), null, FakePlaces(), FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.companions.collect {} }
        val family = vm.companions.first { it != null }!!
        assertEquals(listOf("admin1", "adult2", "kid1", "kid2"), family.members.map { it.id }.sorted())
        job.cancel()
    }

    @Test
    fun `a child may only pick its parents and other children`() = runTest {
        val vm = CarnetViewModel(FakeTrips(initial = emptyList()), null, FakePlaces(), FakeMembers(), FakeLocator(), "kid1", flowOf(today))
        val job = launch { vm.companions.collect {} }
        val family = vm.companions.first { it != null }!!
        assertEquals(listOf("adult1", "kid2"), family.members.map { it.id }.sorted())
        job.cancel()
    }

    @Test
    fun `the companions go on the places of the trip, and a shared trip leaves my carnet only`() = runTest {
        val places = FakePlaces()
        val vm = CarnetViewModel(FakeTrips(initial = emptyList()), null, places, FakeMembers(), FakeLocator(), "adult1", flowOf(today))
        val job = launch { vm.uiState.collect {} }
        vm.addTrip(null, LocalDate.of(2019, 4, 2), listOf(Place(31.63, -8.0, address = "Marrakech, Maroc") to 5), companionIds = setOf("adult2", "adult1"))
        vm.adding.first { it == AddState.Saved }
        assertEquals(listOf("adult2"), places.places.value["adult1"].orEmpty().single().companionIds)
        val shared = TravelPlace("c1", "Rome", "Italie", "IT", 41.9, 12.5, LocalDate.of(2023, 4, 10), 3, tripId = "adult2_t1", sharedById = "adult2", sharedByName = "Adult2")
        places.places.value = places.places.value + ("adult1" to (places.places.value["adult1"].orEmpty() + shared))
        val trip = manualGroups(listOf(shared)).single()
        vm.removeTrip(trip)
        places.places.first { list -> list["adult1"].orEmpty().none { it.id == "c1" } }
        assertEquals(listOf("adult2_t1"), places.left)
        job.cancel()
    }
}
