package fr.familia.app.feature.photothrow

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import fr.familia.app.core.theme.Fam
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * A rain of little stars that twinkle around the photo (écrans A, C, D, E). Still when the
 * animations are off on the phone ([still]). Silent for TalkBack: decoration only.
 */
@Composable
fun Sparkles(modifier: Modifier = Modifier, count: Int = 14, still: Boolean = false, seed: Int = 7) {
    val stars = remember(count, seed) {
        val random = Random(seed)
        List(count) { Star(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat(), random.nextFloat()) }
    }
    val phase = if (still) {
        0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "sparkles")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart),
            label = "twinkle",
        )
        value
    }
    Canvas(modifier) {
        stars.forEach { star ->
            val glow = 0.35f + 0.65f * ((sin(2 * PI * (phase + star.offset)) + 1) / 2).toFloat()
            drawStar(Offset(star.x * size.width, star.y * size.height), star.size * 7f * density * glow, glow)
        }
    }
}

private data class Star(val x: Float, val y: Float, val size: Float, val offset: Float)



private fun DrawScope.drawStar(center: Offset, radius: Float, alpha: Float) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, Fam.Highlight.copy(alpha = alpha.coerceIn(0f, 1f)))
}
