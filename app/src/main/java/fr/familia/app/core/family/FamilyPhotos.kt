package fr.familia.app.core.family

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.photo.PhotoStorage

/**
 * Plusieurs familles (récit 145): the files of a family, by its id; null for the open family. A
 * cover of a trip or of an album of another family is under families/{fid}/ (or at the root for the
 * family of today): read with the open family's storage, it was never found (07/12, « pas de photo »).
 */
val LocalFamilyPhotos = staticCompositionLocalOf<(String) -> PhotoStorage?> { { null } }

/** The lookup of [LocalFamilyPhotos] for [container]: one storage per family, kept. */
fun familyPhotosOf(container: AppContainer?): (String) -> PhotoStorage? {
    val kept = mutableMapOf<String, PhotoStorage?>()
    return { familyId ->
        if (container == null || familyId == container.openFamilyId) null
        else kept.getOrPut(familyId) { container.forFamily(familyId)?.photoStorage }
    }
}

/** [content] reads the photos of [familyId] (null or the open family: unchanged). */
@Composable
fun FamilyPhotos(familyId: String?, content: @Composable () -> Unit) {
    val storage = familyId?.let { LocalFamilyPhotos.current(it) }
    if (storage == null) content() else CompositionLocalProvider(LocalPhotoStorage provides storage, content = content)
}
