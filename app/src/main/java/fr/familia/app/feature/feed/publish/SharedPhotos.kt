package fr.familia.app.feature.feed.publish

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import fr.familia.app.core.model.GazettePost

/**
 * Photos shared to Familia from the gallery or another app (récit 146): « Publier dans Familia » in
 * the share menu of the phone opens « Publier dans la gazette » with them already chosen. Null when
 * [this] holds no photo (a link goes to « Mes envies », récit 50).
 */
fun Intent.sharedPhotos(ownPackage: String): List<String>? {
    val streams = when (action) {
        Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))
        Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        else -> return null
    }
    // The ClipData holds the same photos when an app forgets EXTRA_STREAM.
    val clips = clipData?.let { clip -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }.orEmpty()
    return sharedPhotoUris(type, (streams + clips).map { it.toString() }, ownPackage)
}

/**
 * The photos kept from a share: only images, only content://, each once, 6 at most like « Publier »
 * (PRD 119 b). Never one of Familia's own providers ([ownPackage].photos…): another app could
 * otherwise make Familia publish one of its private files. Null when none is left.
 */
internal fun sharedPhotoUris(type: String?, uris: List<String>, ownPackage: String): List<String>? {
    if (type?.startsWith("image/") != true) return null
    return uris
        .filter { it.startsWith("content://") && !contentAuthority(it).isOwnedBy(ownPackage) }
        .distinct()
        .take(GazettePost.PHOTOS_MAX)
        .takeIf { it.isNotEmpty() }
}

/** The provider of a content:// address, without the user (« 10@… ») some phones put first. */
private fun contentAuthority(uri: String): String =
    uri.removePrefix("content://").substringBefore('/').substringAfterLast('@').lowercase()

private fun String.isOwnedBy(ownPackage: String): Boolean {
    val own = ownPackage.lowercase()
    return this == own || startsWith("$own.")
}
