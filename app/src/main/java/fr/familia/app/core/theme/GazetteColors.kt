package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Shape

/**
 * The roundings of the tiles of the gazette, style « ticket » v2 (spec-tuiles-gazette-v2). Their
 * colors are in [Fam] since 11/12 (AUDIT-10: bands Fam.Band*, the rest on the common tokens).
 */
object FamGazetteShapes {
    /** A tile (spec §1). */
    val Tile: Shape = FamRadius.LargeShape // 26 → 24 dp (AUDIT-10)

    /** A photo in the body, a recipe, the mystery of a Qui est-ce ? (spec §5). */
    val Photo: Shape = FamRadius.CardShape

    /** The yellow label of a light band (spec §4). */
    val Label: Shape = FamRadius.SmallShape // 11 → 12 dp

    /** A button of the foot, its touch. */
    val Button: Shape = FamRadius.SmallShape // 14 → 12 dp

    /** The pill of the reactions, 40 high (spec §6). */
    val Pill: Shape = FamRadius.Circle // 40 high: round, as 20 dp

    /** A pill of answer, 44 high (spec §5). */
    val Answer: Shape = FamRadius.Circle // 44 high: round, as 22 dp

    /** The bar of progress of the défi, 10 high. */
    val Bar: Shape = FamRadius.Circle // 10 high: round, as 5 dp
}
