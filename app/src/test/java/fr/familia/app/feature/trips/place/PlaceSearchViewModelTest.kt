package fr.familia.app.feature.trips.place

import androidx.lifecycle.SavedStateHandle
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.place.FoundPlace
import fr.familia.app.core.place.PlaceSearch
import fr.familia.app.core.place.PlaceSearchAnswer
import fr.familia.app.core.place.SearchFailure
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Récit 103, règle 20: the search dedicated to each kind of place, around the destination. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaceSearchViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(dispatcher)

    private class FakeSearch(var answer: List<FoundPlace>? = emptyList()) : PlaceSearch {
        val asked = mutableListOf<Pair<TripPlaceKind, String>>()
        override suspend fun search(lat: Double, lng: Double, kind: TripPlaceKind, text: String, onNear: (List<FoundPlace>) -> Unit): PlaceSearchAnswer {
            asked += kind to text
            return answer?.let { PlaceSearchAnswer.Found(it) } ?: PlaceSearchAnswer.Failed(SearchFailure.Busy)
        }
    }

    private val port = FoundPlace("Le Bistrot du Port", "Restaurant", null, 41.9192, 8.7386, 350)

    private fun vm(search: FakeSearch?, lat: Double? = 41.92, lng: Double? = 8.74, saved: SavedStateHandle = SavedStateHandle()) =
        PlaceSearchViewModel(search, TripPlaceKind.Restaurant, lat, lng, waitMillis = 600, savedState = saved)

    private fun passTheWait() {
        dispatcher.scheduler.advanceTimeBy(601)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `it opens on the places of its kind around the destination`() {
        val search = FakeSearch(listOf(port))
        val vm = vm(search)
        assertEquals(listOf(TripPlaceKind.Restaurant to ""), search.asked)
        assertEquals(PlaceSearchResults.Found(listOf(port)), vm.uiState.value.results)
    }

    @Test
    fun `typing asks once, a short while after the last key`() {
        val search = FakeSearch(listOf(port))
        val vm = vm(search)
        vm.type("bis")
        vm.type("bistrot")
        // VOB-01: the places found stay while the new question goes, never an empty page.
        assertEquals(PlaceSearchResults.Found(listOf(port)), vm.uiState.value.results)
        assertTrue(vm.uiState.value.searching)
        passTheWait()
        assertFalse(vm.uiState.value.searching)
        assertEquals(listOf("", "bistrot"), search.asked.map { it.second })
        assertEquals(PlaceSearchResults.Found(listOf(port)), vm.uiState.value.results)
    }

    /** A search that never answers, to see the wait explained. */
    private class HangingSearch : PlaceSearch {
        override suspend fun search(lat: Double, lng: Double, kind: TripPlaceKind, text: String, onNear: (List<FoundPlace>) -> Unit): PlaceSearchAnswer =
            kotlinx.coroutines.awaitCancellation()
    }

    /** Two places close by, then never an end to the search further. */
    private inner class NearThenHanging : PlaceSearch {
        override suspend fun search(lat: Double, lng: Double, kind: TripPlaceKind, text: String, onNear: (List<FoundPlace>) -> Unit): PlaceSearchAnswer {
            onNear(listOf(port))
            kotlinx.coroutines.awaitCancellation()
        }
    }

    @Test
    fun `the places close by show while the search goes on further (VOB-104)`() {
        val vm = PlaceSearchViewModel(NearThenHanging(), TripPlaceKind.Restaurant, 41.92, 8.74)
        assertEquals(PlaceSearchResults.Found(listOf(port)), vm.uiState.value.results)
        assertTrue(vm.uiState.value.searching)
    }

    @Test
    fun `the words typed before the destination is read start the search (VOB-103)`() {
        val search = FakeSearch()
        val vm = PlaceSearchViewModel(search, TripPlaceKind.Restaurant, 41.92, 8.74, startText = "pizza")
        assertEquals("pizza", vm.uiState.value.text)
        assertEquals(listOf(TripPlaceKind.Restaurant to "pizza"), search.asked)
    }

    @Test
    fun `a long wait is explained after 4 s, and Réessayer comes after 10 s`() {
        val vm = PlaceSearchViewModel(HangingSearch(), TripPlaceKind.Restaurant, 41.92, 8.74)
        assertEquals(PlaceSearchResults.Loading, vm.uiState.value.results)
        assertEquals(SearchWait.Short, vm.uiState.value.wait)
        dispatcher.scheduler.advanceTimeBy(SLOW_SEARCH_MS + 1)
        dispatcher.scheduler.runCurrent()
        assertEquals(SearchWait.Long, vm.uiState.value.wait)
        dispatcher.scheduler.advanceTimeBy(STUCK_SEARCH_MS - SLOW_SEARCH_MS)
        dispatcher.scheduler.runCurrent()
        assertEquals(SearchWait.VeryLong, vm.uiState.value.wait)
    }

    @Test
    fun `a space at the end asks nothing new`() {
        val search = FakeSearch(listOf(port))
        val vm = vm(search)
        vm.type("port")
        passTheWait()
        vm.type("port ")
        passTheWait()
        assertEquals(listOf("", "port"), search.asked.map { it.second })
        assertEquals("port ", vm.uiState.value.text)
    }

    @Test
    fun `no answer says so, and retrying asks again`() {
        val search = FakeSearch(answer = null)
        val vm = vm(search)
        assertEquals(PlaceSearchResults.Failed(SearchFailure.Busy), vm.uiState.value.results)
        search.answer = listOf(port)
        vm.retry()
        assertEquals(PlaceSearchResults.Found(listOf(port)), vm.uiState.value.results)
    }

    @Test
    fun `a destination without point only lets a name be typed`() {
        val search = FakeSearch(listOf(port))
        assertEquals(PlaceSearchResults.NoPoint, vm(search, lat = null).uiState.value.results)
        assertEquals(PlaceSearchResults.NoPoint, vm(null).uiState.value.results)
        assertTrue(search.asked.isEmpty())
    }

    @Test
    fun `the typed words come back when Android recreates the page`() {
        val saved = SavedStateHandle()
        vm(FakeSearch(), saved = saved).type("pizza")
        val search = FakeSearch()
        val again = vm(search, saved = saved)
        assertEquals("pizza", again.uiState.value.text)
        assertEquals(listOf("pizza"), search.asked.map { it.second })
    }
}
