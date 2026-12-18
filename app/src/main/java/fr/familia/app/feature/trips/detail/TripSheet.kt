package fr.familia.app.feature.trips.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.feature.trips.map.backdropSheetShare

/**
 * The sheet of Voyages follows the finger (AUDIT-8, audit design du 17/12): while it is held its
 * height is the one under the finger, then it goes to one of its three heights (22 / 48 / 100 %,
 * DESIGN-98 A) and the screen keeps that height as its `level`. One per sheet: the list of the
 * trips, the page of a trip, and the backdrop of the forms.
 */
@Stable
internal class SheetMotion {
    /** The height under the finger, in dp, while the sheet is held; null once it is let go. */
    var heldDp by mutableStateOf<Float?>(null)
        private set

    /** True while the sheet is held or still going to its height: the map and the globe wait for it to be put down. */
    var moving by mutableStateOf(false)
        internal set

    /** The three heights in dp, from the last layout. */
    internal var anchorsDp: List<Float> = listOf(0f, 0f, 0f)

    /** The height shown at the last layout, where a new hold starts from. */
    internal var shownDp: Float = 0f

    /** Where the sheet was let go, for the animation to start there and not jump. */
    internal var releasedFromDp: Float? = null

    /** The finger moved [deltaPx] (down is positive): the sheet follows it, never past its lowest or highest height. */
    fun drag(deltaPx: Float, density: Float) {
        val from = heldDp ?: shownDp
        heldDp = (from - deltaPx / density).coerceIn(anchorsDp[0], anchorsDp[2])
        moving = true
    }

    /** The finger is lifted at [velocityDp] dp/s (down is positive): the height the sheet goes to, from [level]. */
    fun release(level: Int, velocityDp: Float): Int {
        val held = heldDp ?: return level
        releasedFromDp = held
        heldDp = null
        return sheetLevelAfterLiveDrag(anchorsDp, level, held, velocityDp)
    }
}

/**
 * AUDIT-17: the height of the sheet of the trip shown last (0, 1 or 2). A page opened from it (Valise,
 * Documents, a place…) opens at the same height; going back, the trip keeps its own.
 */
internal object TripSheetHeight {
    @Volatile var level: Int = 1
}

@Composable
internal fun rememberSheetMotion(): SheetMotion = remember { SheetMotion() }

/**
 * The height of the sheet in a box of [maxHeight]: under the finger while it is held, otherwise going
 * to the height of [level] ([sheeted] false: the whole box). With the animations of the phone off,
 * it is put there at once.
 */
@Composable
internal fun SheetMotion.height(maxHeight: Dp, level: Int, sheeted: Boolean = true): Dp {
    anchorsDp = (0..2).map { maxHeight.value * backdropSheetShare(it) }
    val target = if (sheeted) maxHeight * backdropSheetShare(level) else maxHeight
    val context = LocalContext.current
    val instant = remember { animationsOff(context) }
    val animated = remember { Animatable(target, Dp.VectorConverter) }
    val held = heldDp
    // AUDIT-17: the map coming (the steps loaded) or going is a new layout, not a move: no animation then.
    var lastSheeted by remember { mutableStateOf(sheeted) }
    val layoutChanged = lastSheeted != sheeted
    LaunchedEffect(target, held == null, sheeted) {
        if (held != null) return@LaunchedEffect
        releasedFromDp?.let { animated.snapTo(it.dp) }
        releasedFromDp = null
        if (animated.value != target) {
            moving = true
            if (instant || layoutChanged) animated.snapTo(target) else animated.animateTo(target)
        }
        lastSheeted = sheeted
        moving = false
    }
    val shown = if (held != null) held.dp else animated.value
    shownDp = shown.value
    return shown
}

/**
 * The handle of the sheet (règles 7 and 8, retour E-59): the whole width × 72 dp at the top of the
 * sheet. It follows the finger; let go after 32 dp or a quick flick, it goes one height further or
 * back; a touch goes to the next height (low → middle → whole screen, whole screen → middle); on
 * the whole screen an arrow of 56 dp in its middle lowers it.
 */
@Composable
internal fun SheetHandle(level: Int, motion: SheetMotion, onLevel: (Int) -> Unit) {
    val density = LocalDensity.current.density
    val currentLevel by rememberUpdatedState(level)
    val label = stringResource(if (level == 2) R.string.trip_sheet_lower else R.string.trip_sheet_raise)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_HANDLE_HEIGHT)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { motion.drag(it, density) },
                onDragStopped = { velocity -> onLevel(motion.release(currentLevel, velocity / density)) },
            )
            .clickable(role = Role.Button, onClickLabel = label) { onLevel(sheetLevelAfterTap(level)) },
        contentAlignment = Alignment.Center,
    ) {
        // Fiche F1 §2: a grey bar of 44 × 5 dp; on the whole screen the arrow down in its place, in the
        // middle of the handle (AUDIT-10), the top left corner being ← now.
        if (level < 2) Box(Modifier.size(width = 44.dp, height = 5.dp).clip(FamRadius.Circle).background(Fam.Edge))
        if (level == 2) {
            androidx.compose.material3.IconButton(onClick = { onLevel(1) }, modifier = Modifier.align(Alignment.Center).size(56.dp)) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Filled.ArrowDownward,
                    contentDescription = stringResource(R.string.trip_sheet_lower),
                    tint = TripPathColors.Ink,
                )
            }
        }
    }
}

/** E-59: the zone of the handle, the whole width of the sheet. */
internal val SHEET_HANDLE_HEIGHT = 72.dp

/** E-59: a drag of this many dp, or a flick this fast (dp per second), goes to the next height. */
internal const val SHEET_DRAG_DP = 32f
internal const val SHEET_FLICK_DP_PER_S = 600f

/** Pure rule (E-59): the height after a drag of [draggedDp] (up is negative) ending at [velocityDp] dp/s. */
internal fun sheetLevelAfterDrag(level: Int, draggedDp: Float, velocityDp: Float): Int {
    val up = draggedDp <= -SHEET_DRAG_DP || velocityDp <= -SHEET_FLICK_DP_PER_S
    val down = draggedDp >= SHEET_DRAG_DP || velocityDp >= SHEET_FLICK_DP_PER_S
    return when {
        up && !down -> (level + 1).coerceAtMost(2)
        down && !up -> (level - 1).coerceAtLeast(0)
        else -> level
    }
}

/**
 * Pure rule (AUDIT-8): the sheet held at [positionDp] from the bottom, from [level], let go at
 * [velocityDp] (down is positive). Under 32 dp and slow it goes back to [level]; otherwise to the
 * next height in the way of the finger, past the ones the finger already went by.
 */
internal fun sheetLevelAfterLiveDrag(anchorsDp: List<Float>, level: Int, positionDp: Float, velocityDp: Float): Int {
    val step = sheetLevelAfterDrag(level, anchorsDp[level] - positionDp, velocityDp)
    return when {
        step > level -> anchorsDp.indexOfFirst { it > positionDp + 0.5f }.let { if (it < 0) anchorsDp.lastIndex else maxOf(it, step) }
        step < level -> anchorsDp.indexOfLast { it < positionDp - 0.5f }.let { if (it < 0) 0 else minOf(it, step) }
        else -> level
    }
}

/** Pure rule (E-59, AUDIT-8): a touch on the handle goes to the next height, and back to the middle from the whole screen. */
internal fun sheetLevelAfterTap(level: Int): Int = if (level >= 2) 1 else level + 1

/**
 * Pure rule (AUDIT-8): what the sheet takes of a drag the list inside it left ([leftY], down is
 * positive). At the top of the list, a finger going down pulls the sheet down; at the bottom of the
 * list, a finger going up no longer lifts the sheet.
 */
internal fun sheetTakesAfterList(leftY: Float): Float = if (leftY > 0f) leftY else 0f

/**
 * E-59, AUDIT-8: a drag in the sheet goes to its list first; once the list is at its top, the rest
 * of a drag down moves the sheet under the finger. Held lower than its height, a finger going up
 * lifts it back before the list scrolls.
 */
internal fun Modifier.sheetDrag(motion: SheetMotion, level: Int, onLevel: (Int) -> Unit): Modifier = composed {
    val density = LocalDensity.current.density
    val currentLevel = rememberUpdatedState(level)
    val currentOnLevel = rememberUpdatedState(onLevel)
    val connection = remember(motion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val held = motion.heldDp ?: return Offset.Zero
                if (source != NestedScrollSource.UserInput || available.y >= 0f) return Offset.Zero
                val roomPx = (motion.anchorsDp[currentLevel.value] - held) * density
                if (roomPx <= 0f) return Offset.Zero
                val used = maxOf(available.y, -roomPx)
                motion.drag(used, density)
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val taken = sheetTakesAfterList(available.y)
                if (taken == 0f) return Offset.Zero
                motion.drag(taken, density)
                return Offset(0f, taken)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (motion.heldDp == null) return Velocity.Zero
                currentOnLevel.value(motion.release(currentLevel.value, available.y / density).coerceIn(0, 2))
                return available
            }
        }
    }
    nestedScroll(connection)
}
