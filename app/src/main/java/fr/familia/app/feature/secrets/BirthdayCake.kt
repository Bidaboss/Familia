package fr.familia.app.feature.secrets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamEmoji
import fr.familia.app.core.ui.animationsOff
import kotlinx.coroutines.launch

private val Plate = Fam.Cream
private val Icing = Fam.Fait
private val Sponge = Fam.FaitTrait
private val Candle = Fam.BandGreen
private val Flame = Fam.BringFree
private val Smoke = Fam.Edge

/**
 * The cake of the birthday tile (récit 159 ter, secret 4): a touch blows the candles out, and a
 * little smoke rises. Nothing says it can be touched, and nothing is told to the reader of the
 * screen: it is a secret. [blownAt] for the screenshots (0 lit, 1 blown and the smoke gone).
 */
@Composable
fun BirthdayCake(modifier: Modifier = Modifier, blownAt: Float? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val blow = remember { Animatable(blownAt ?: 0f) }
    var blown by remember { mutableStateOf(blownAt != null && blownAt > 0f) }
    val still = remember { animationsOff(context) }
    Box(
        modifier
            .size(56.dp)
            .clearAndSetSemantics { }
            .pointerInput(Unit) {
                detectTapGestures {
                    if (blown) return@detectTapGestures
                    blown = true
                    scope.launch {
                        if (still) blow.snapTo(1f) else blow.animateTo(1f, tween(2_000, easing = LinearEasing))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val t = blow.value
        Canvas(Modifier.size(48.dp)) {
            val w = size.width
            val h = size.height
            // The plate, two layers of sponge under the icing.
            drawRoundRect(Plate, Offset(w * 0.04f, h * 0.86f), Size(w * 0.92f, h * 0.08f), CornerRadius(h * 0.04f))
            drawRoundRect(Sponge, Offset(w * 0.14f, h * 0.52f), Size(w * 0.72f, h * 0.34f), CornerRadius(w * 0.08f))
            drawRoundRect(Icing, Offset(w * 0.12f, h * 0.48f), Size(w * 0.76f, h * 0.14f), CornerRadius(w * 0.07f))
            repeat(3) { i ->
                val x = w * (0.3f + i * 0.2f)
                drawRect(Candle, Offset(x - w * 0.03f, h * 0.26f), Size(w * 0.06f, h * 0.22f))
                // The flame goes out in the first fifth, then the smoke rises and fades.
                val flame = (1f - t / 0.2f).coerceIn(0f, 1f)
                if (flame > 0f) drawCircle(Flame, w * 0.05f * flame, Offset(x, h * 0.2f))
                if (t > 0.1f && t < 1f && !still) {
                    val rise = (t - 0.1f) / 0.9f
                    drawCircle(Smoke.copy(alpha = 0.6f * (1f - rise)), w * (0.03f + 0.04f * rise), Offset(x + w * 0.04f * kotlin.math.sin(rise * 9f), h * (0.18f - 0.18f * rise)))
                }
            }
        }
        if (still && blown) Text("💨", fontSize = FamEmoji.Small, modifier = Modifier.align(Alignment.TopEnd))
    }
}
