package fr.familia.app.feature.recap

import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.model.Family
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** REG-15: a week that could not be read is the error, never « Une semaine calme ». */
class RecapFailureTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 18)
    private val none = RecapParts(goodNews = false, trips = false, tree = false)

    @Test
    fun `nothing read because it failed, then Réessayer`() = runTest {
        val members = FakeMembers()
        var fail = true
        val failing = object : MemberRepository by members {
            // Cold, like Firestore: each listening asks again, so « Réessayer » reads anew.
            override fun observeFamily(): Flow<Family> = flow {
                if (fail) throw IOException("offline")
                emitAll(members.observeFamily())
            }
        }
        val vm = RecapViewModel(null, failing, null, null, "m1", none, today)
        backgroundScope.launch { vm.uiState.collect { } }
        runCurrent()
        assertEquals(RecapUiState.Error, vm.uiState.value)

        fail = false
        vm.retry()
        runCurrent()
        assertTrue(vm.uiState.value is RecapUiState.Ready)
    }
}
