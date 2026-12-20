package fr.familia.app.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportEverywhereTest {

    private class FakeVersions(private val fails: Boolean = false) : AppVersionRepository {
        val written = mutableListOf<Pair<String, Long>>()

        override suspend fun report(memberId: String, versionCode: Long, versionName: String) {
            if (fails) error("refusé")
            written += memberId to versionCode
        }

        override fun observeAll(): Flow<List<AppVersionSeen>> = emptyFlow()
    }

    @Test
    fun `the version goes to every family, under who the member is there`() = runBlocking {
        val open = FakeVersions()
        val other = FakeVersions()
        val count = reportEverywhere(listOf(VersionTarget(open, "m1"), VersionTarget(other, "x9")), 42, "1.0.42")
        assertEquals(2, count)
        assertEquals(listOf("m1" to 42L), open.written)
        assertEquals(listOf("x9" to 42L), other.written)
    }

    @Test
    fun `a family that refuses does not stop the others`() = runBlocking {
        val other = FakeVersions()
        val count = reportEverywhere(listOf(VersionTarget(FakeVersions(fails = true), "m1"), VersionTarget(other, "x9")), 42, "1.0.42")
        assertEquals(1, count)
        assertEquals(listOf("x9" to 42L), other.written)
    }
}
