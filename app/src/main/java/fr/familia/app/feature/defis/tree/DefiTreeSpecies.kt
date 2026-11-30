package fr.familia.app.feature.defis.tree

/**
 * The five trees of the monthly challenges, one per year (December → November), in their
 * relay order: the olive tree first, then oak, cherry, maple and apple, then the olive again.
 *
 * Pure data (no Android types) so that [defiTreeLayout] stays testable on the JVM. Colours
 * are ARGB values; the shape values come from design/accueil/defis/arbres-defis-v2.html.
 */
enum class DefiTreeSpecies(
    /** Four leaf shades, from the mock-up. */
    internal val leaves: List<Long>,
    /** Bark: thick branches, then thin ones. */
    internal val bark: Long,
    internal val barkLight: Long,
    /** Half angle between two sister branches, in degrees. */
    internal val spreadDegrees: Float,
    /** Length of a child branch compared with its parent. */
    internal val lengthRatio: Float,
    /** The olive tree's branches droop a little. */
    internal val droops: Boolean,
    internal val fruit: DefiFruit,
    /** Fixed seed: the same species always grows the same tree. */
    internal val seed: Int,
) {
    OLIVE(listOf(0xFF8FA882, 0xFFA3BA96, 0xFF7B9670, 0xFFB8CAAB), 0xFF8B7B67, 0xFFA39380, 34f, 0.77f, true, DefiFruit.OLIVE, 5),
    OAK(listOf(0xFF5E8F3E, 0xFF6FA04A, 0xFF82B35A, 0xFF4E7F34), 0xFF6B4A2E, 0xFF8A6642, 24f, 0.76f, false, DefiFruit.ACORN, 11),
    CHERRY(listOf(0xFFF4B6C7, 0xFFF7C9D6, 0xFFEFA3B8, 0xFFFBDCE5), 0xFF5C3A32, 0xFF7C524A, 28f, 0.74f, false, DefiFruit.CHERRY, 23),
    MAPLE(listOf(0xFFD9622B, 0xFFE98A34, 0xFFC8431F, 0xFFF0A84A), 0xFF5E4030, 0xFF7A5642, 20f, 0.77f, false, DefiFruit.RED_LEAF, 31),
    APPLE(listOf(0xFF7DB45A, 0xFF8FC46A, 0xFF6AA04A, 0xFFA3D07B), 0xFF6E5038, 0xFF8A6A4E, 26f, 0.75f, false, DefiFruit.APPLE, 17),
    ;

    companion object {
        /** Tree of the given challenge year (1 = the first year), looping after five years. */
        fun ofYear(year: Int): DefiTreeSpecies = entries[Math.floorMod(year - 1, entries.size)]
    }
}

/** What a tree carries on a successful month. */
enum class DefiFruit(internal val color: Long) {
    OLIVE(0xFF4F5E2E),
    ACORN(0xFFB8863A),
    CHERRY(0xFFD93A5F),
    RED_LEAF(0xFFB8391F),
    APPLE(0xFFD8372F),
}

/**
 * The twelve guests of the tree. One more settles in after each successful month, always in
 * this order (a failed month brings nobody, the next success brings the next one).
 */
enum class DefiAnimal {
    BIRD, NEST, SQUIRREL, OWL, PARROT, SLOTH, MONKEY, FLAMINGO, KOALA, PENGUIN, CHAMELEON, PANDA;

    companion object {
        /** The first [count] guests (0 to 12). */
        fun firstOf(count: Int): List<DefiAnimal> = entries.take(count.coerceIn(0, entries.size))
    }
}
