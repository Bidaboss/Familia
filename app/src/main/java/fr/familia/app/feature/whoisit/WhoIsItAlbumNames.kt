package fr.familia.app.feature.whoisit

import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.album.PhotoSource
import fr.familia.app.core.data.WhoIsItRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * The faces and their names of a photo of the albums (maquette qui-est-ce-tags-FIGE-v2, écran 6),
 * read where « Qui est-ce ? » keeps them: a name its author corrects changes here too. Empty for any
 * other photo, one without faces, or when they cannot be read.
 */
fun albumFaces(repo: WhoIsItRepository?, photo: IndexedPhoto): Flow<List<WhoIsItNamedFace>> {
    val id = photo.sourcePath.takeIf { photo.source == PhotoSource.WhoIsIt }?.substringAfter("whoIsIt/", "").orEmpty()
    if (repo == null || id.isEmpty()) return flowOf(emptyList())
    return combine(repo.observePost(id), repo.observeAnswer(id)) { post, answer ->
        val names = answer?.names.orEmpty()
        post?.faces.orEmpty().zip(names) { face, name -> WhoIsItNamedFace(face, name) }
    }.catch { emit(emptyList()) }
}
