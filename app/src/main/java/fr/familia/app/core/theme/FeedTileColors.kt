package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Color

/**
 * The colors of the tiles of the members in the gazette (maquettes tuiles-membres-v2 and
 * tuiles-envies-v4, 04/12): the same in light and dark mode, they sit on their own background.
 */
object FamTiles {
    /** The cream of the tiles: the body of the ticket, the pills on the photos. */
    val Cream = Color(0xFFFFF8EE)

    /** The cream outline of the photo tile, at 90 %. */
    val PhotoEdge = Color(0xE6FFF8EE)

    /** The soft brown ink on the cream. */
    val SoftInk = Color(0xFF6B4A1F)

    /** « 📷 Photos · +19 »: lilac, its ink violet. */
    val PhotoPill = Color(0xFFEFE8FA)
    val PhotoPillInk = Color(0xFF4B2F8A)

    /** The veil over the photos: 15 % black at the top, a dark plum at 85 % at the bottom. */
    val VeilTop = Color(0x26000000)
    val VeilBottom = Color(0xD91E1432)

    /** The soft shadow of the white texts on a photo. */
    val TextShadow = Color(0x59000000)

    /** The gold band of the wishes, from left to right; its gold is also the dot of a wish. */
    val GoldStart = Color(0xFFB8761B)
    val GoldEnd = Color(0xFFE5A93C)

    /** The line between two wishes. */
    val WishRule = Color(0xFFF1E4C9)

    /** The brown of the link « + 4 autres envies » and of J'aime and Commenter on their gold pill. */
    val WishLink = Color(0xFF8A5A0E)
    val WishPill = Color(0xFFFBEFD2)

    /** The blue band of an event, from left to right (maquette tuiles-compact-v1, 04/12). */
    val EventStart = Color(0xFF2E4A8A)
    val EventEnd = Color(0xFF5A7FCB)

    /** J'aime and Commenter on their blue pill, and the line over them. */
    val EventPill = Color(0xFFDDE6F7)
    val EventInk = Color(0xFF1F3A7A)
    val EventRule = Color(0xFFEADBC2)

    /** « Dimanche 6 décembre · 15 h 30 » under the title. */
    val EventWhen = Color(0xFF6B5A46)
}
