package fr.familia.app.feature.albums

import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.AlbumPhotoPage
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.testing.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

/** REG-15: albums that could not be read are said, never shown as « aucun album ». */
class AlbumListFailureTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 18)
    private val album = IndexedAlbum(
        key = "custom:a1", kind = AlbumKind.Custom, refId = "a1", title = "Album", date = today,
        month = YearMonth.from(today), photoCount = 2,
    )

    private class Index(var fail: Boolean, private val albums: List<IndexedAlbum>) : AlbumIndexRepository {
        override fun observeAlbums(memberId: String): Flow<List<IndexedAlbum>> =
            if (fail) flow { throw IOException("offline") } else flowOf(albums)
        override fun observeAlbum(albumKey: String): Flow<IndexedAlbum?> = flowOf(null)
        override suspend fun photoPage(album: IndexedAlbum, memberId: String, after: Any?, size: Int) = AlbumPhotoPage(emptyList(), null)
        override suspend fun movePhotos(moves: Map<String, String>, memberId: String) = Unit
        override suspend fun createAlbum(title: String, memberId: String, today: LocalDate) = ""
        override suspend fun renameAlbum(albumKey: String, title: String) = Unit
        override suspend fun deleteAlbum(albumKey: String) = Unit
        override suspend fun deletePhotos(photos: List<IndexedPhoto>) = Unit
    }

    @Test
    fun `the albums fail, then Réessayer reads them again`() = runTest {
        val index = Index(fail = true, albums = listOf(album))
        val vm = AlbumListViewModel(index, null, "m1", today)
        backgroundScope.launch { vm.uiState.collect { } }
        runCurrent()
        assertTrue(vm.uiState.value.failed)
        assertTrue(vm.uiState.value.isEmpty)

        index.fail = false
        vm.retry()
        runCurrent()
        assertFalse(vm.uiState.value.failed)
        assertEquals(listOf(album), vm.uiState.value.albums)
    }

    @Test
    fun `no album at all is not a failure`() = runTest {
        val vm = AlbumListViewModel(Index(fail = false, albums = emptyList()), null, "m1", today)
        backgroundScope.launch { vm.uiState.collect { } }
        runCurrent()
        assertFalse(vm.uiState.value.failed)
        assertTrue(vm.uiState.value.isEmpty)
    }
}
