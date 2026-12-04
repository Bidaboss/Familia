package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The colors of the tiles of the gazette, style « ticket » v2 (spec-tuiles-gazette-v2, validated by
 * the admin on 04/12/2026): three colors of band with white text, the cream body and its dark mode.
 * The bands stay the same in dark mode.
 */
object FamGazette {
    /** What a member publishes: text, recipe, wishes, album, Qui est-ce, event. */
    val Terracotta = Color(0xFFA8552E)

    /** Image du jour, Défi du mois, the whole trip. */
    val Blue = Color(0xFF2F6486)

    /** The memories: capsule, Il y a un an, Notre année. */
    val Green = Color(0xFF2F7A4E)

    /** The label of a light band: a date or a place, its ink. */
    val Label = Color(0xFFF5C518)
    val LabelInk = Color(0xFF3A2A1A)

    /** The cream of the light tiles: body and foot, their texts and lines. */
    val Body = Color(0xFFFFF8EE)
    val Text = Color(0xFF3A2A1A)
    val SoftText = Color(0xFF7A6A55)
    val Rule = Color(0xFFEBDFC9)
    val ThinRule = Color(0xFFF1E4C9)
    val CommentText = Color(0xFF5A4A3A)
    val ReactionsPill = Color(0xFFFBEFD2)
    val ReactionsInk = Color(0xFF7A6A55)
    val Bullet = Color(0xFFC8962B)
    val Link = Color(0xFF8A5A0E)
    val Chip = Color(0xFFFFFFFF)
    val ChipEdge = Color(0xFFE5D5B5)
    val Track = Color(0xFFEBDFC9)

    /** The same in dark mode (spec §7). */
    val DarkBody = Color(0xFF2B211A)
    val DarkText = Color(0xFFF3E9D8)
    val DarkSoftText = Color(0xFFC9B89B)
    val DarkRule = Color(0xFF4A3B2E)
    val DarkCommentText = Color(0xFFE5D6BD)
    val DarkReactionsPill = Color(0xFF3A2D23)
    val DarkReactionsInk = Color(0xFFE5D6BD)
    val DarkLink = Color(0xFFE3B15C)
    val DarkChip = Color(0xFF3A2D23)
    val DarkChipEdge = Color(0xFF5A4636)

    /** The rim of the avatar in a band. */
    val AvatarRim = Color(0xFFFFF8EE)

    /** The shadow of a tile: 0 6 16 at 28 % black. */
    val Shadow = Color(0x47000000)

    /** The veil of the last photo of a mosaic under « +n »: 55 % black, white over any photo. */
    val MosaicVeil = Color(0x8C000000)

    /** The soft shadow of the white texts of a band. */
    val TextShadow = Color(0x4D000000)

    /**
     * A member without a photo: a pastel round of their own and a dark initial (never near the
     * terracotta of the band). Pairs of background and ink.
     */
    val Pastels = listOf(
        Color(0xFFCFE6C2) to Color(0xFF2B3A22),
        Color(0xFFE8D3F2) to Color(0xFF4B2A5C),
        Color(0xFFDAD2F6) to Color(0xFF3A2D6B),
        Color(0xFFCDE7F0) to Color(0xFF1F4A5C),
        Color(0xFFF6E7B0) to Color(0xFF4F3F0A),
        Color(0xFFD5EDE4) to Color(0xFF1F4A3A),
        Color(0xFFE2E2F0) to Color(0xFF2E2E52),
        Color(0xFFF3D9E6) to Color(0xFF5C2A43),
    )
}

/** The roundings of the tiles of the gazette, style « ticket » v2 (spec-tuiles-gazette-v2). */
object FamGazetteShapes {
    /** A tile (spec §1). */
    val Tile = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)

    /** A photo in the body, a recipe, the mystery of a Qui est-ce ? (spec §5). */
    val Photo = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)

    /** The yellow label of a light band (spec §4). */
    val Label = androidx.compose.foundation.shape.RoundedCornerShape(11.dp)

    /** A button of the foot, its touch. */
    val Button = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)

    /** The pill of the reactions, 40 high (spec §6). */
    val Pill = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)

    /** A pill of answer, 44 high (spec §5). */
    val Answer = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)

    /** The bar of progress of the défi, 10 high. */
    val Bar = androidx.compose.foundation.shape.RoundedCornerShape(5.dp)
}
