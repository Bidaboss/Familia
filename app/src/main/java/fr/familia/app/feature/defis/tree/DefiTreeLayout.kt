package fr.familia.app.feature.defis.tree

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Geometry of the challenge tree, computed once and drawn by [DefiTreeDrawing].
 *
 * Everything is in a fixed box of [WIDTH] × [HEIGHT] units (the 360 × 285 view box of
 * design/accueil/defis/arbres-defis-v2.html), the trunk standing at x = 180.
 *
 * The random draws are fixed: each branch gets its numbers from (species, branch path), never
 * from the clock. So the tree is the same at every opening, and month after month it keeps its
 * shape: the stage only makes it taller, thicker and adds a level of branches and leaves.
 */
data class DefiTreeLayout(
    val stage: Int,
    /** 0 (seed) to 1 (full tree in November). */
    val growth: Float,
    val branches: List<Branch>,
    val blobs: List<Blob>,
    val leaves: List<Leaf>,
    val fruits: List<Fruit>,
    val animals: List<AnimalSlot>,
) {
    /** A curved branch from (x0, y0) to (x1, y1), bent through the control point (cx, cy). */
    data class Branch(
        val x0: Float, val y0: Float, val cx: Float, val cy: Float, val x1: Float, val y1: Float,
        val width: Float, val depth: Int,
    )

    /** A soft, see-through mass of foliage behind the branches. */
    data class Blob(val x: Float, val y: Float, val radius: Float, val shade: Int)

    /** One small leaf: an ellipse turned by [degrees]. [shade] picks one of the four species shades. */
    data class Leaf(val x: Float, val y: Float, val rx: Float, val ry: Float, val degrees: Float, val shade: Int)

    /** A fruit hung for a successful [month] (1 to 12). */
    data class Fruit(val x: Float, val y: Float, val month: Int, val degrees: Float)

    /**
     * A reserved place in the crown: a 4 × 3 grid, one cell per guest, so two animals never
     * overlap. The animal is drawn [size] wide, centred on (x, y), never larger than its cell.
     */
    data class AnimalSlot(
        val animal: DefiAnimal, val x: Float, val y: Float, val size: Float,
        val cellWidth: Float, val cellHeight: Float,
    )

    companion object {
        const val WIDTH = 360f
        const val HEIGHT = 285f
        const val CENTER_X = 180f
        const val GROUND_Y = 266f
        const val STAGES = 12
        const val MAX_ANIMAL_SIZE = 46f
    }
}

/**
 * Lays out [species] at [stage] (1 = December's seed … 12 = November's big tree).
 * Fruits hang only for the months in [fruitedStages] that are already reached, and the first
 * [animals] guests (0 to 12) take the most central cells of the 4 × 3 grid.
 */
fun defiTreeLayout(
    species: DefiTreeSpecies,
    stage: Int,
    fruitedStages: Set<Int> = emptySet(),
    animals: Int = 0,
): DefiTreeLayout {
    val m = stage.coerceIn(1, DefiTreeLayout.STAGES)
    val raw = rawLayout(species, m, fruitedStages, animals)
    // A wide crown is shrunk to fit the box. The factor is the smallest one any later stage
    // will need, so that a month's shrinking never makes the tree look smaller than before.
    val k = fitFactors.getOrPut(species) {
        val own = (1..DefiTreeLayout.STAGES).map { rawLayout(species, it, emptySet(), 0).fitFactor() }
        List(own.size) { i -> own.subList(i, own.size).min() }
    }[m - 1]
    return raw.scaled(k)
}

private val fitFactors = java.util.concurrent.ConcurrentHashMap<DefiTreeSpecies, List<Float>>()

private fun rawLayout(
    species: DefiTreeSpecies,
    m: Int,
    fruitedStages: Set<Int>,
    animals: Int,
): DefiTreeLayout {
    val growth = (m / 12f).pow(0.75f)
    val seed = species.seed

    if (m == 1) return sprout(growth, fruitedStages, animals)

    // Height of the whole tree. The trunk is a larger share of a young tree, and the share
    // shrinks smoothly so that the trunk itself never gets shorter from one month to the next.
    val height = 30f + 128f * growth
    val trunkShare = 0.40f + 0.12f * (12 - m) / 10f
    val trunk = height * trunkShare
    // A new level of branches starts short and lengthens over the next months, so that every
    // stage looks different from the one before, not only bigger.
    val depthLevel = 1f + m * 0.45f
    val maxDepth = min(6, ceil(depthLevel).toInt())
    val newLevelShare = if (maxDepth == 6 && depthLevel >= 6f) 1f else (depthLevel - (maxDepth - 1)).coerceIn(0.35f, 1f)
    val baseWidth = 3f + 13f * growth
    val spread = Math.toRadians(species.spreadDegrees.toDouble()).toFloat()

    val branches = mutableListOf<DefiTreeLayout.Branch>()
    val tips = mutableListOf<Tip>()

    fun grow(x: Float, y: Float, angle: Float, length: Float, width: Float, depth: Int, path: Long) {
        val x2 = x + sin(angle) * length
        val y2 = y - cos(angle) * length
        val bend = angle + (rand(seed, path, 1) - 0.5f) * 0.25f
        val cx = x + sin(bend) * length * 0.5f
        val cy = y - cos(bend) * length * 0.5f
        branches += DefiTreeLayout.Branch(x, y, cx, cy, x2, y2, width, depth)
        if (depth >= maxDepth) {
            tips += Tip(x2, y2, path)
            return
        }
        val sp = spread * (0.85f + rand(seed, path, 2) * 0.4f)
        val nextLength = length * species.lengthRatio * (0.9f + rand(seed, path, 3) * 0.2f)
        val nextWidth = max(1f, width * 0.66f)
        val children = if (depth == 0) 2 else if (rand(seed, path, 4) < 0.35f) 3 else 2
        for (i in 0 until children) {
            val childPath = path * 4 + i + 1
            val offset = if (children == 3) {
                (i - 1) * sp * 1.05f
            } else {
                (if (i == 0) -1 else 1) * sp * (0.9f + rand(seed, childPath, 5) * 0.3f)
            }
            val droop = if (species.droops && depth > 0) 0.18f * (rand(seed, childPath, 6) - 0.4f) else 0f
            val childLength = if (depth + 1 == maxDepth) nextLength * newLevelShare else nextLength
            grow(x2, y2, angle + offset + droop, childLength, nextWidth, depth + 1, childPath)
        }
    }
    grow(DefiTreeLayout.CENTER_X, DefiTreeLayout.GROUND_Y, 0f, trunk, baseWidth, 0, 0L)

    // Foliage: a soft mass and a handful of small leaves around each branch tip. The crown gets
    // airier than a full blob so that the branches stay readable at every stage.
    val leafCount = min(7, 2 + (m * 0.45f).roundToInt())
    val leafSize = 3.5f + 3.5f * min(1f, m / 6f)
    val clusterSize = (12f + 30f * growth) * (if (m < 3) 0.6f else 1f)
    val blobs = mutableListOf<DefiTreeLayout.Blob>()
    val leaves = mutableListOf<DefiTreeLayout.Leaf>()
    val fruits = mutableListOf<DefiTreeLayout.Fruit>()
    tips.forEachIndexed { index, tip ->
        blobs += DefiTreeLayout.Blob(tip.x, tip.y, clusterSize * 0.72f, index % 4)
        for (j in 0 until leafCount) {
            val lx = tip.x + (rand(seed, tip.path, 10 + j * 3) - 0.5f) * clusterSize * 2f
            val ly = tip.y + (rand(seed, tip.path, 11 + j * 3) - 0.5f) * clusterSize * 1.7f
            val turn = floor(rand(seed, tip.path, 12 + j * 3) * 180f)
            leaves += DefiTreeLayout.Leaf(lx, ly, leafSize, leafSize * 0.5f, turn, (rand(seed, tip.path, 40 + j) * 4).toInt().coerceIn(0, 3))
        }
        // Each tip belongs to one month of the year so far: its fruit shows if that month was won.
        // The more months won, the more fruits, and a fruit never moves once it is there.
        val month = 1 + (rand(seed, tip.path, 60) * m).toInt().coerceIn(0, m - 1)
        if (month in fruitedStages && rand(seed, tip.path, 61) < 0.85f) {
            val fx = tip.x + (rand(seed, tip.path, 62) - 0.5f) * clusterSize
            val fy = tip.y + (rand(seed, tip.path, 63) - 0.2f) * clusterSize * 0.8f
            fruits += DefiTreeLayout.Fruit(fx, fy, month, (rand(seed, tip.path, 64) - 0.5f) * 60f)
        }
    }

    return DefiTreeLayout(
        stage = m,
        growth = growth,
        branches = branches,
        blobs = blobs,
        leaves = leaves,
        fruits = fruits,
        animals = animalSlots(tips, animals),
    )
}

/** How much the crown must shrink, around the foot of the trunk, to stay in the box (≤ 1). */
private fun DefiTreeLayout.fitFactor(): Float {
    val margin = 4f
    val cx = DefiTreeLayout.CENTER_X
    val cy = DefiTreeLayout.GROUND_Y
    val left = min(blobs.minOfOrNull { it.x - it.radius } ?: cx, leaves.minOfOrNull { it.x - it.rx } ?: cx)
    val right = max(blobs.maxOfOrNull { it.x + it.radius } ?: cx, leaves.maxOfOrNull { it.x + it.rx } ?: cx)
    val top = min(blobs.minOfOrNull { it.y - it.radius } ?: cy, leaves.minOfOrNull { it.y - it.rx } ?: cy)
    return minOf(
        1f,
        (cx - margin) / max(1f, cx - left),
        (DefiTreeLayout.WIDTH - margin - cx) / max(1f, right - cx),
        (cy - margin) / max(1f, cy - top),
    )
}

private fun DefiTreeLayout.scaled(k: Float): DefiTreeLayout {
    if (k >= 1f) return this
    val cx = DefiTreeLayout.CENTER_X
    val cy = DefiTreeLayout.GROUND_Y
    fun x(v: Float) = cx + (v - cx) * k
    fun y(v: Float) = cy + (v - cy) * k
    return copy(
        branches = branches.map { it.copy(x0 = x(it.x0), y0 = y(it.y0), cx = x(it.cx), cy = y(it.cy), x1 = x(it.x1), y1 = y(it.y1), width = it.width * k) },
        blobs = blobs.map { it.copy(x = x(it.x), y = y(it.y), radius = it.radius * k) },
        leaves = leaves.map { it.copy(x = x(it.x), y = y(it.y), rx = it.rx * k, ry = it.ry * k) },
        fruits = fruits.map { it.copy(x = x(it.x), y = y(it.y)) },
        animals = animals.map {
            it.copy(x = x(it.x), y = y(it.y), size = it.size * k, cellWidth = it.cellWidth * k, cellHeight = it.cellHeight * k)
        },
    )
}

/** December: a seed in the soil and its first two leaves. */
private fun sprout(growth: Float, fruitedStages: Set<Int>, animals: Int): DefiTreeLayout {
    val x = DefiTreeLayout.CENTER_X
    val stem = DefiTreeLayout.Branch(x, 258f, x + 1f, 232f, x, 206f, 5f, 0)
    val tips = listOf(Tip(x, 206f, 0L))
    return DefiTreeLayout(
        stage = 1,
        growth = growth,
        branches = listOf(stem),
        blobs = emptyList(),
        leaves = listOf(
            DefiTreeLayout.Leaf(x - 12f, 206f, 15f, 7f, -30f, 1),
            DefiTreeLayout.Leaf(x + 13f, 202f, 15f, 7f, 30f, 3),
        ),
        fruits = if (1 in fruitedStages) {
            listOf(DefiTreeLayout.Fruit(x + 4f, 216f, 1, 0f))
        } else {
            emptyList()
        },
        animals = animalSlots(tips, animals),
    )
}

private data class Tip(val x: Float, val y: Float, val path: Long)

/** The 4 × 3 grid in the crown's frame; the first guests take the most central cells. */
private fun animalSlots(tips: List<Tip>, count: Int): List<DefiTreeLayout.AnimalSlot> {
    val guests = DefiAnimal.firstOf(count)
    if (guests.isEmpty() || tips.isEmpty()) return emptyList()
    val x0 = tips.minOf { it.x }
    val x1 = tips.maxOf { it.x }
    val y0 = tips.minOf { it.y }
    val y1 = tips.maxOf { it.y }
    val w = max(60f, x1 - x0 + 30f)
    val h = max(46f, y1 - y0 + 24f)
    val cx = (x0 + x1) / 2f
    val cy = (y0 + y1) / 2f - 4f
    val dx = w / 4f
    val dy = h / 3f
    val size = min(DefiTreeLayout.MAX_ANIMAL_SIZE, min(dx, dy) * 0.98f)
    val cells = buildList {
        for (row in 0 until 3) for (col in 0 until 4) {
            val ox = (col - 1.5f) * dx
            val oy = (row - 1f) * dy
            add(Triple(cx + ox, cy + oy, hypot(ox * 0.7f, oy * 1.2f)))
        }
    }.sortedBy { it.third }
    return guests.mapIndexed { i, animal ->
        val (x, y) = cells[i]
        DefiTreeLayout.AnimalSlot(animal, x, y, size, dx, dy)
    }
}

/** A fixed number in [0, 1) for (seed, branch path, salt): a SplitMix64 hash, no state. */
internal fun rand(seed: Int, path: Long, salt: Int): Float {
    var z = seed * GOLDEN + path * PATH_MIX + salt * SALT_MIX
    z = (z xor (z ushr 30)) * MIX_1
    z = (z xor (z ushr 27)) * MIX_2
    z = z xor (z ushr 31)
    return (z ushr 40).toFloat() / (1L shl 24).toFloat()
}

private const val GOLDEN = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
private const val PATH_MIX = 0x2545F4914F6CDD1DL
private const val SALT_MIX = 0x5851F42D4C957F2DL
private const val MIX_1 = -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
private const val MIX_2 = -0x6b2fb644ecceee15L // 0x94D049BB133111EB
