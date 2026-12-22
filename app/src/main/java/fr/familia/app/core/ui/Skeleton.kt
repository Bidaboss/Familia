package fr.familia.app.core.ui

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.photo.LocalOnline
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import kotlinx.coroutines.delay

/*
 * Loading in grey cards instead of the wheel (AUDIT-4, maquette « palette et états », partie 3).
 * The skeleton has the shape of what comes: a list, photos, posts. It breathes slowly (1.2 s, back
 * and forth) and stays still when the phone turned animations off. The wheel stays only in a button
 * while something is being sent.
 */

/** Past this, a skeleton says that the network is slow, under its first block. */
internal const val SKELETON_SLOW_MILLIS = 8_000L

/** Offline, past this, nothing of the screen is on this phone: it says so. */
internal const val SKELETON_OFFLINE_MILLIS = 3_000L

private const val BREATH_MILLIS = 1_200

/** The color of every block of one skeleton, so they breathe together. */
private val LocalSkeletonColor = compositionLocalOf { Fam.Skeleton }

/**
 * A whole loading screen: [content] drawn with the blocks below, read by TalkBack as one element,
 * « Chargement », and nothing to touch. After [SKELETON_SLOW_MILLIS], the slow line comes under the
 * first block. Offline, what this phone kept comes within a moment; after [SKELETON_OFFLINE_MILLIS]
 * there is nothing, and the grey olive tree says so instead ([LoadingState], REG-104).
 */
@Composable
fun Skeleton(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val online = LocalOnline.current
    var offlineLong by remember { mutableStateOf(false) }
    LaunchedEffect(online) {
        offlineLong = false
        if (!online) {
            delay(SKELETON_OFFLINE_MILLIS)
            offlineLong = true
        }
    }
    if (!online && offlineLong) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingState(nothingSaved = true) }
        return
    }
    val color = skeletonColor()
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_SLOW_MILLIS)
        slow = true
    }
    val loading = stringResource(R.string.skeleton_loading)
    Column(modifier) {
        if (slow) {
            Text(
                stringResource(R.string.loading_slow),
                style = MaterialTheme.typography.bodyMedium,
                color = Fam.InkSoft,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        CompositionLocalProvider(LocalSkeletonColor provides color) {
            Column(Modifier.clearAndSetSemantics { contentDescription = loading }, content = content)
        }
    }
}

/** #EFE5D8 to #F7F0E6 and back in 1.2 s; still when animations are off, or in a preview. */
@Composable
private fun skeletonColor(): Color {
    val context = LocalContext.current
    val still = LocalInspectionMode.current ||
        remember { animationsOff(context) }
    if (still) return Fam.Skeleton
    val breath = rememberInfiniteTransition(label = "skeleton")
    val color by breath.animateColor(
        initialValue = Fam.Skeleton,
        targetValue = Fam.SkeletonLight,
        animationSpec = infiniteRepeatable(tween(BREATH_MILLIS), RepeatMode.Reverse),
        label = "skeletonColor",
    )
    return color
}

/** One grey block, of any shape. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = FamRadius.SmallShape) {
    Box(modifier.clip(shape).background(LocalSkeletonColor.current))
}

/** A line of text: 14 dp high and round. Use 70, 90 and 45 % of the width to look natural. */
@Composable
fun SkeletonLine(fraction: Float, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    SkeletonBlock(modifier.fillMaxWidth(fraction).height(height), RoundedCornerShape(50))
}

/** A title: 20 dp high, 55 % of the width by default. */
@Composable
fun SkeletonTitle(modifier: Modifier = Modifier, fraction: Float = 0.55f) = SkeletonLine(fraction, modifier, height = 20.dp)

/** An avatar: a circle of 44 dp. */
@Composable
fun SkeletonAvatar(modifier: Modifier = Modifier, size: Dp = 44.dp) = SkeletonBlock(modifier.size(size), FamRadius.Circle)

/** The real cream card ([FamRadius.Card], padding 14 × 16) that holds grey content: no jump of color when the page comes (REG-40). */
@Composable
fun SkeletonCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(1.dp, FamRadius.CardShape)
            .background(Fam.Cream, FamRadius.CardShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** A row of a list (Cadeaux, Sondages…): a circle and two lines in a white card. */
@Composable
fun SkeletonListRow(modifier: Modifier = Modifier) {
    SkeletonCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SkeletonAvatar()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonTitle(fraction = 0.6f)
                SkeletonLine(0.4f)
            }
        }
    }
}

/** A list loading: [count] list rows, 12 dp apart. */
@Composable
fun SkeletonList(modifier: Modifier = Modifier, count: Int = 4) {
    Skeleton(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { repeat(count) { SkeletonListRow() } }
    }
}

/** A whole page loading, whatever it holds: [count] cards at the margins of the pages (TRA-15). */
@Composable
fun SkeletonPage(count: Int = 3) = SkeletonList(Modifier.fillMaxSize().padding(16.dp), count)

/**
 * A tile of the gazette loading (GAZ-11), in the shape of the real « ticket »: the cream tile of
 * radius 24, a sand band of 64 dp with a grey avatar and name, three lines, then a foot of 56 dp.
 * No jump in shape or height when the tiles come.
 */
@Composable
fun SkeletonGazetteTile(modifier: Modifier = Modifier) {
    val shape = FamGazetteShapes.Tile
    Column(
        modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(Fam.Cream),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).background(Fam.Sand).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonAvatar(size = 40.dp)
            SkeletonTitle(fraction = 0.5f)
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonLine(0.9f, height = 16.dp)
            SkeletonLine(0.8f, height = 16.dp)
            SkeletonLine(0.6f, height = 16.dp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Fam.Sand))
        // « J'aime » and « Commenter »: the tile keeps its height when the real one comes (GAZ-126).
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) { Box(Modifier.weight(1f).height(56.dp).clip(FamRadius.Circle).background(Fam.Sand)) }
        }
    }
}

/** The gazette loading: three tiles in the shape of the real ones (GAZ-11), 18 dp apart like them. */
@Composable
fun SkeletonFeed(modifier: Modifier = Modifier, count: Int = 3) {
    Skeleton(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) { repeat(count) { SkeletonGazetteTile() } }
    }
}

/** An album loading: 3 columns 4 dp apart, [count] square cells (4 rows). */
@Composable
fun SkeletonGrid(modifier: Modifier = Modifier, count: Int = 12, columns: Int = 3) {
    Skeleton(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat((count + columns - 1) / columns) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(columns) { column ->
                        if (row * columns + column < count) {
                            SkeletonBlock(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@FamiliaPreviews
@Composable
private fun SkeletonPreview() {
    FamiliaTheme {
        Column(Modifier.background(Fam.Cream).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SkeletonFeed(count = 1)
            SkeletonList(count = 2)
            SkeletonGrid(count = 6)
        }
    }
}
