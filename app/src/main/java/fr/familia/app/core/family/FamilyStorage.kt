package fr.familia.app.core.family

import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference

/**
 * Plusieurs familles (récit 145): the files (photos, videos, documents) of the open family. The
 * family of today keeps its folders at the root of Storage, exactly as before; another family has
 * the same folders under families/{fid}/ (storage.rules). The paths kept in the documents stay
 * relative to the family, so they never name another one.
 */
class FamilyStorage(
    private val storage: FirebaseStorage,
    private val open: OpenFamily,
    /** A storage bound to this family (AppContainer.forFamily), whatever family is open; null: the open one. */
    private val fixed: String? = null,
) {
    private val folder: String
        get() = fixed?.let { if (it == FamilyRoot.ROOT_FAMILY) "" else "${FamilyRoot.FAMILIES}/$it/" } ?: open.folder

    /** The folder of the open family, as [FirebaseStorage.getReference] for the family of today. */
    val reference: StorageReference
        get() = folder.trimEnd('/').let { folder -> if (folder.isEmpty()) storage.reference else storage.reference.child(folder) }
}
