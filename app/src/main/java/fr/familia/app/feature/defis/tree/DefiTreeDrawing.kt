package fr.familia.app.feature.defis.tree

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * The family's challenge tree (récit des défis du mois, design/accueil/defis/arbres-defis-v2):
 * drawn in Canvas, no data and no navigation of its own.
 *
 * @param species the tree of the year ([DefiTreeSpecies.ofYear]).
 * @param stage 1 (December's seed) to 12 (November's big tree): one step per month ended.
 * @param fruitedStages the months (1 to 12) whose challenge was won; they hang fruits.
 * @param animals how many guests live in the tree (0 to 12), in [DefiAnimal] order.
 * @param onAnimalTap called with the animal under the finger (56 dp target at least), so the
 *   screen can show its funny name ([DefiAnimal.nameRes]) in a bottom sheet.
 *
 * Fills the width and keeps the 360 × 285 ratio of the mock-up. Transparent background: the
 * card behind it gives the sky.
 */
@Composable
fun DefiTreeDrawing(
    species: DefiTreeSpecies,
    stage: Int,
    fruitedStages: Set<Int>,
    animals: Int,
    onAnimalTap: (DefiAnimal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = remember(species, stage, fruitedStages, animals) {
        defiTreeLayout(species, stage, fruitedStages, animals)
    }
    val painters: List<Painter> = layout.animals.map { slot ->
        key(slot.animal) { painterResource(slot.animal.iconRes) }
    }
    val names = layout.animals.map { stringResource(it.animal.nameRes) }
    val description = stringResource(R.string.defi_tree_description, stringResource(species.nameRes), layout.stage) +
        if (names.isEmpty()) "" else " " + stringResource(R.string.defi_tree_guests, names.joinToString(", "))
    val tap = rememberUpdatedState(onAnimalTap)
    val minTarget = with(LocalDensity.current) { 56.dp.toPx() }

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(DefiTreeLayout.WIDTH / DefiTreeLayout.HEIGHT)
            .semantics {
                contentDescription = description
                if (names.isNotEmpty()) {
                    customActions = layout.animals.mapIndexed { i, slot ->
                        CustomAccessibilityAction(names[i]) { tap.value(slot.animal); true }
                    }
                }
            }
            .pointerInput(layout) {
                detectTapGestures { offset ->
                    val k = size.width / DefiTreeLayout.WIDTH
                    animalAt(layout, offset, k, minTarget)?.let { tap.value(it) }
                }
            },
    ) {
        val k = size.width / DefiTreeLayout.WIDTH
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            drawGround(species, layout.growth)
            if (layout.stage == 1) drawSprout(layout) else drawCrown(species, layout)
            layout.fruits.forEach { drawFruit(species.fruit, it) }
        }
        // Animals are drawn in real pixels so their vectors stay sharp.
        layout.animals.forEachIndexed { i, slot ->
            val side = slot.size * k
            translate(slot.x * k - side / 2f, slot.y * k - side / 2f) {
                with(painters[i]) { draw(Size(side, side)) }
            }
        }
    }
}

/**
 * The guest under [offset] (pixels), if any. Each cell answers on at least [minTarget] pixels
 * (56 dp) around its centre; when two answers overlap on a tiny young tree, the nearest wins.
 */
internal fun animalAt(layout: DefiTreeLayout, offset: Offset, k: Float, minTarget: Float): DefiAnimal? =
    layout.animals
        .map { slot -> slot to hypot(offset.x - slot.x * k, offset.y - slot.y * k) }
        .filter { (slot, _) ->
            val halfW = max(slot.cellWidth * k, minTarget) / 2f
            val halfH = max(slot.cellHeight * k, minTarget) / 2f
            abs(offset.x - slot.x * k) <= halfW && abs(offset.y - slot.y * k) <= halfH
        }
        .minByOrNull { it.second }
        ?.first
        ?.animal

@get:DrawableRes
val DefiAnimal.iconRes: Int
    get() = when (this) {
        DefiAnimal.BIRD -> R.drawable.ic_animal_bird
        DefiAnimal.NEST -> R.drawable.ic_animal_nest
        DefiAnimal.SQUIRREL -> R.drawable.ic_animal_squirrel
        DefiAnimal.OWL -> R.drawable.ic_animal_owl
        DefiAnimal.PARROT -> R.drawable.ic_animal_parrot
        DefiAnimal.SLOTH -> R.drawable.ic_animal_sloth
        DefiAnimal.MONKEY -> R.drawable.ic_animal_monkey
        DefiAnimal.FLAMINGO -> R.drawable.ic_animal_flamingo
        DefiAnimal.KOALA -> R.drawable.ic_animal_koala
        DefiAnimal.PENGUIN -> R.drawable.ic_animal_penguin
        DefiAnimal.CHAMELEON -> R.drawable.ic_animal_chameleon
        DefiAnimal.PANDA -> R.drawable.ic_animal_panda
    }

/** The funny name shown when the animal is tapped. */
@get:StringRes
val DefiAnimal.nameRes: Int
    get() = when (this) {
        DefiAnimal.BIRD -> R.string.defi_animal_bird
        DefiAnimal.NEST -> R.string.defi_animal_nest
        DefiAnimal.SQUIRREL -> R.string.defi_animal_squirrel
        DefiAnimal.OWL -> R.string.defi_animal_owl
        DefiAnimal.PARROT -> R.string.defi_animal_parrot
        DefiAnimal.SLOTH -> R.string.defi_animal_sloth
        DefiAnimal.MONKEY -> R.string.defi_animal_monkey
        DefiAnimal.FLAMINGO -> R.string.defi_animal_flamingo
        DefiAnimal.KOALA -> R.string.defi_animal_koala
        DefiAnimal.PENGUIN -> R.string.defi_animal_penguin
        DefiAnimal.CHAMELEON -> R.string.defi_animal_chameleon
        DefiAnimal.PANDA -> R.string.defi_animal_panda
    }

/** « L’olivier », « Le chêne »… */
@get:StringRes
val DefiTreeSpecies.nameRes: Int
    get() = when (this) {
        DefiTreeSpecies.OLIVE -> R.string.defi_tree_olive
        DefiTreeSpecies.OAK -> R.string.defi_tree_oak
        DefiTreeSpecies.CHERRY -> R.string.defi_tree_cherry
        DefiTreeSpecies.MAPLE -> R.string.defi_tree_maple
        DefiTreeSpecies.APPLE -> R.string.defi_tree_apple
    }

// ---------------------------------------------------------------- drawing, in layout units

private val Shadow = Color(0xFF000000)
private val Soil = Color(0xFF8A6A48)
private val SoilDark = Color(0xFF6E5236)
private val Grass = Color(0xFF6F8F4A)
private val GrassBlade = Color(0xFF5E8F3E)
private val SproutStem = Color(0xFF7FBF6A)
private val SproutLeaves = listOf(Color(0xFF8FD07A), Color(0xFFA3DE8C))
private val Seed = Color(0xFF6B4A2E)

private fun DrawScope.drawGround(species: DefiTreeSpecies, g: Float) {
    val cx = DefiTreeLayout.CENTER_X
    drawOval(Shadow.copy(alpha = 0.14f), Offset(cx - (50f + 70f * g), 268f - (7f + 7f * g)), Size(2 * (50f + 70f * g), 2 * (7f + 7f * g)))
    val soil = Path().apply {
        moveTo(cx - 90f - 20f * g, 272f)
        quadraticTo(cx, 250f - 6f * g, cx + 90f + 20f * g, 272f)
        close()
    }
    drawPath(soil, Soil)
    val grass = Path().apply {
        moveTo(cx - 80f - 20f * g, 272f)
        quadraticTo(cx, 257f - 5f * g, cx + 80f + 20f * g, 272f)
        close()
    }
    drawPath(grass, Grass)
    drawLine(SoilDark.copy(alpha = 0.5f), Offset(cx - 100f - 20f * g, 272f), Offset(cx + 100f + 20f * g, 272f), 1.2f, StrokeCap.Round)
    for (i in 0 until 14) {
        val x = cx - 80f + i * 12f + rand(species.seed, -1L, i) * 8f
        val h = 5f + rand(species.seed, -2L, i) * 8f
        val lean = rand(species.seed, -3L, i) * 4f - 2f
        val blade = Path().apply {
            moveTo(x, 267f)
            quadraticTo(x - 2f, 267f - h, x + lean, 264f - h)
        }
        drawPath(blade, GrassBlade, style = Stroke(1.6f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawSprout(layout: DefiTreeLayout) {
    drawOval(Seed, Offset(DefiTreeLayout.CENTER_X - 16f, 255f), Size(32f, 18f))
    layout.branches.forEach { drawBranch(it, SproutStem, null) }
    layout.leaves.forEachIndexed { i, leaf -> drawLeaf(leaf, SproutLeaves[i % 2]) }
}

private fun DrawScope.drawCrown(species: DefiTreeSpecies, layout: DefiTreeLayout) {
    val shades = species.leaves.map { Color(it) }
    // Soft foliage masses behind the wood, then the wood, then the leaves: the branches show
    // through an airy crown.
    layout.blobs.forEach { drawCircle(shades[it.shade].copy(alpha = 0.4f), it.radius, Offset(it.x, it.y)) }
    val bark = Color(species.bark)
    val barkLight = Color(species.barkLight)
    layout.branches.sortedBy { -it.width }.forEach { b ->
        drawBranch(b, if (b.width > 4f) bark else barkLight, if (b.width > 5f) barkLight else null)
    }
    layout.leaves.forEach { drawLeaf(it, shades[it.shade]) }
}

private fun DrawScope.drawBranch(b: DefiTreeLayout.Branch, color: Color, highlight: Color?) {
    val path = Path().apply {
        moveTo(b.x0, b.y0)
        quadraticTo(b.cx, b.cy, b.x1, b.y1)
    }
    drawPath(path, color, style = Stroke(b.width, cap = StrokeCap.Round))
    if (highlight != null) {
        // A thin light line along the left side gives the thick wood its roundness.
        val shift = -b.width * 0.22f
        val light = Path().apply {
            moveTo(b.x0 + shift, b.y0)
            quadraticTo(b.cx + shift, b.cy, b.x1 + shift * 0.6f, b.y1)
        }
        drawPath(light, highlight.copy(alpha = 0.55f), style = Stroke(b.width * 0.22f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawLeaf(leaf: DefiTreeLayout.Leaf, color: Color) {
    rotate(leaf.degrees, pivot = Offset(leaf.x, leaf.y)) {
        drawOval(color, Offset(leaf.x - leaf.rx, leaf.y - leaf.ry), Size(leaf.rx * 2, leaf.ry * 2))
    }
}

private val White = Color(0xFFFFFFFF)
private val Stalk = Color(0xFF5E7A2E)
private val AcornCap = Color(0xFF7A5230)

private fun DrawScope.drawFruit(kind: DefiFruit, f: DefiTreeLayout.Fruit) {
    val c = Color(kind.color)
    when (kind) {
        DefiFruit.OLIVE -> rotate(f.degrees, pivot = Offset(f.x, f.y)) {
            drawOval(c, Offset(f.x - 2.4f, f.y - 3.4f), Size(4.8f, 6.8f))
            drawCircle(White.copy(alpha = 0.45f), 0.9f, Offset(f.x - 0.8f, f.y - 1.4f))
        }
        DefiFruit.ACORN -> {
            drawOval(c, Offset(f.x - 2.8f, f.y - 2.2f), Size(5.6f, 7.2f))
            drawOval(AcornCap, Offset(f.x - 3.3f, f.y - 3.6f), Size(6.6f, 3.6f))
            drawLine(AcornCap, Offset(f.x, f.y - 3.4f), Offset(f.x + 0.6f, f.y - 5.4f), 1f, StrokeCap.Round)
        }
        DefiFruit.CHERRY -> {
            val left = Offset(f.x - 2.6f, f.y + 2.4f)
            val right = Offset(f.x + 2.8f, f.y + 3.2f)
            val top = Offset(f.x + 0.4f, f.y - 5f)
            drawLine(Stalk, left, top, 0.9f, StrokeCap.Round)
            drawLine(Stalk, right, top, 0.9f, StrokeCap.Round)
            drawCircle(c, 3f, left)
            drawCircle(c, 3f, right)
            drawCircle(White.copy(alpha = 0.6f), 0.8f, left + Offset(-1f, -1f))
            drawCircle(White.copy(alpha = 0.6f), 0.8f, right + Offset(-1f, -1f))
        }
        DefiFruit.RED_LEAF -> rotate(40f + f.degrees, pivot = Offset(f.x, f.y)) {
            drawOval(c, Offset(f.x - 4.6f, f.y - 2.5f), Size(9.2f, 5f))
            drawLine(Color(0xFF8A2A15), Offset(f.x - 4f, f.y), Offset(f.x + 4f, f.y), 0.6f)
        }
        DefiFruit.APPLE -> {
            drawLine(Color(0xFF5E4030), Offset(f.x, f.y - 3.6f), Offset(f.x + 0.8f, f.y - 6.4f), 1f, StrokeCap.Round)
            rotate(-35f, pivot = Offset(f.x + 2.4f, f.y - 5.4f)) {
                drawOval(Color(0xFF6AA04A), Offset(f.x + 0.6f, f.y - 6.4f), Size(3.6f, 2f))
            }
            drawCircle(c, 4.6f, Offset(f.x, f.y))
            drawCircle(White.copy(alpha = 0.5f), 1.2f, Offset(f.x - 1.6f, f.y - 1.6f))
        }
    }
}
