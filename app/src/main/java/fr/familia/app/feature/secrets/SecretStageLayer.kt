package fr.familia.app.feature.secrets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamEmoji
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.feature.defis.tree.iconRes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** With the animations off on the phone, the emoji of a show stays this long, still. */
private const val STILL_MS = 2_000

/**
 * Draws the show of [stage] over the Accueil, then ends it. Nothing to touch: the fingers go through
 * to the Accueil. With the animations off on the phone, one still emoji takes its place.
 */
@Composable
fun SecretStageLayer(stage: SecretStage, modifier: Modifier = Modifier) {
    val show = stage.show
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        if (show == null) return@Box
        val context = LocalContext.current
        val still = remember(show) { animationsOff(context) }
        val progress = remember(show) { Animatable(0f) }
        LaunchedEffect(show) {
            if (still) {
                kotlinx.coroutines.delay(STILL_MS.toLong())
            } else {
                progress.animateTo(1f, tween(show.durationMs, easing = LinearEasing))
            }
            stage.end()
        }
        SecretFrame(show, if (still) 0.5f else progress.value, still, stage.bloomFrom?.minus(origin))
    }
}

/**
 * One frame of [show] at [progress] (0 to 1); [still]: the emoji alone. [logo]: where the leaves
 * fall from in this box (the 👋 of « Bonjour »). Drawn apart for the screenshots.
 */
@Composable
fun SecretFrame(show: SecretShow, progress: Float, still: Boolean, logo: Offset?, santa: LottieComposition? = null) {
    when (show) {
        SecretShow.Santa -> if (still) StillEmoji("🎅") else Santa(progress, santa)
        is SecretShow.Rain -> if (still) StillEmoji(show.kind.emoji) else Rain(show, progress)
        is SecretShow.Bloom -> if (still) StillEmoji("🌸") else Bloom(show.seed, progress, logo)
        SecretShow.Dizzy -> Bubble(R.string.secrets_dizzy, "😵‍💫", Alignment.Center, wobble = if (still) 0f else progress)
        SecretShow.Snore -> Bubble(R.string.secrets_all_read, "😴", Alignment.BottomCenter, wobble = 0f, snore = if (still) null else progress)
    }
}

@Composable
private fun StillEmoji(emoji: String) {
    Box(Modifier.fillMaxSize().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = FamEmoji.Still)
    }
}

/** One thing falling (or rising): where across, when it starts, how fast, how it sways and turns. */
private class Drop(val x: Float, val delay: Float, val span: Float, val scale: Float, val sway: Float, val turn: Float)

private fun drops(seed: Int, count: Int): List<Drop> {
    val random = Random(seed)
    return List(count) {
        Drop(
            x = random.nextFloat(),
            delay = random.nextFloat() * 0.35f,
            span = 0.5f + random.nextFloat() * 0.15f,
            scale = 0.7f + random.nextFloat() * 0.6f,
            sway = (random.nextFloat() - 0.5f) * 2f,
            turn = (random.nextFloat() - 0.5f) * 720f,
        )
    }
}

/** The colors of the confetti: the warm ones of the app. */
private val ConfettiColors = listOf(Fam.Accent, Fam.Highlight, Fam.BandGreen, Fam.BandBlue, Fam.Mention)

@Composable
private fun Rain(show: SecretShow.Rain, progress: Float) {
    val measurer = rememberTextMeasurer()
    val emoji = remember(show.kind) { measurer.measure(show.kind.emoji, TextStyle(fontSize = FamEmoji.Drop)) }
    val all = remember(show.seed) { drops(show.seed, 36) }
    Box(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        Canvas(Modifier.fillMaxSize()) {
            all.forEach { drop ->
                val t = ((progress - drop.delay) / drop.span).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) return@forEach
                val swayX = sin(t * PI.toFloat() * 3f) * drop.sway * 28.dp.toPx()
                val x = drop.x * size.width + swayX
                when (show.kind) {
                    RainKind.Bubbles -> {
                        val r = 10.dp.toPx() * drop.scale
                        val y = size.height + r - t * (size.height + 2 * r)
                        drawCircle(Color.White.copy(alpha = 0.35f), r, Offset(x, y))
                        drawCircle(Color.White.copy(alpha = 0.9f), r, Offset(x, y), style = Stroke(1.5.dp.toPx()))
                        drawCircle(Color.White, r * 0.22f, Offset(x - r * 0.4f, y - r * 0.4f))
                    }
                    RainKind.Confetti -> {
                        val w = 8.dp.toPx() * drop.scale
                        val y = -w + t * (size.height + 2 * w)
                        val color = ConfettiColors[(drop.x * 1000).toInt() % ConfettiColors.size]
                        rotate(drop.turn * t, Offset(x, y)) {
                            drawRect(color, Offset(x - w / 2, y - w / 4), Size(w, w / 2))
                        }
                    }
                    else -> fallingEmoji(emoji, Offset(x, -emoji.size.height + t * (size.height + 2 * emoji.size.height)), drop.scale, drop.turn * t)
                }
            }
        }
        BouncingAnimal(show, progress)
    }
}

private fun DrawScope.fallingEmoji(emoji: TextLayoutResult, at: Offset, scale: Float, turn: Float, alpha: Float = 1f) {
    val half = Offset(emoji.size.width / 2f, emoji.size.height / 2f)
    rotate(turn, at) {
        scale(scale, at) {
            drawText(emoji, topLeft = at - half, alpha = alpha)
        }
    }
}

/** The animal of the challenge tree, bouncing from left to right along the bottom. */
@Composable
private fun BouncingAnimal(show: SecretShow.Rain, progress: Float) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val size = 72.dp
        val sizePx = with(density) { size.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val jump = with(density) { 110.dp.toPx() }
        val x = -sizePx + progress * (widthPx + sizePx)
        val y = heightPx - sizePx - with(density) { 120.dp.toPx() } - abs(sin(progress * PI.toFloat() * 5f)) * jump
        Image(
            painterResource(show.animal.iconRes),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) },
        )
    }
}

/** Up, the ride, then down again: the share of the show each part takes. */
private const val SANTA_RISE = 0.14f

/**
 * Santa Claus on his unicorn (res/raw/secret_santa_unicorn.json, LottieFiles, free licence): he comes
 * up from below the bottom of the screen, plays his 3 s once, then goes back down. [given]: the
 * composition read already (screenshots); otherwise it is read here, in the background.
 */
@Composable
private fun Santa(progress: Float, given: LottieComposition?) {
    val loaded by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.secret_santa_unicorn))
    val composition = given ?: loaded
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { }, contentAlignment = Alignment.BottomCenter) {
        val side = minOf(maxWidth * 0.8f, 320.dp)
        val sidePx = with(LocalDensity.current) { side.toPx() }
        // 0 in place, 1 hidden below the bottom of the screen.
        val down = when {
            progress < SANTA_RISE -> 1f - progress / SANTA_RISE
            progress > 1f - SANTA_RISE -> (progress - (1f - SANTA_RISE)) / SANTA_RISE
            else -> 0f
        }.let { FastOutSlowInEasing.transform(it) }
        val ride = ((progress - SANTA_RISE) / (1f - 2 * SANTA_RISE)).coerceIn(0f, 1f)
        LottieAnimation(
            composition = composition,
            progress = { ride },
            modifier = Modifier
                .size(side)
                .graphicsLayer { translationY = down * sidePx },
        )
    }
}

/** The leaves fall from the 👋 during the first half, then flowers open around it. */
@Composable
private fun Bloom(seed: Int, progress: Float, logo: Offset?) {
    val measurer = rememberTextMeasurer()
    val leaf = remember { measurer.measure("🍃", TextStyle(fontSize = FamEmoji.Drop)) }
    val flower = remember { measurer.measure("🌸", TextStyle(fontSize = FamEmoji.Drop)) }
    val random = remember(seed) { Random(seed) }
    val leaves = remember(seed) { List(12) { Triple(random.nextFloat() - 0.5f, random.nextFloat() * 0.15f, random.nextFloat() * 360f) } }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val from = logo ?: Offset(48.dp.toPx(), 120.dp.toPx())
        leaves.forEach { (spread, delay, turn) ->
            val t = ((progress - delay) / 0.45f).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) return@forEach
            val x = from.x + spread * 160.dp.toPx() + sin(t * PI.toFloat() * 2f) * 16.dp.toPx()
            val y = from.y + t * 420.dp.toPx()
            fallingEmoji(leaf, Offset(x, y), 1f, turn + t * 240f, alpha = 1f - t)
        }
        if (progress >= 0.45f) {
            val t = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
            val open = (t / 0.3f).coerceAtMost(1f)
            val fade = if (t > 0.8f) (1f - t) / 0.2f else 1f
            repeat(8) { i ->
                val angle = i * PI.toFloat() / 4f
                val radius = (34 + (i % 2) * 18).dp.toPx()
                val at = from + Offset(cos(angle) * radius, sin(angle) * radius)
                fallingEmoji(flower, at, open * (0.8f + (i % 3) * 0.15f), i * 20f, alpha = fade)
            }
        }
    }
}

/**
 * A sentence in a cream bubble with its emoji: « Arrête, j'ai le tournis ! » in the middle, wobbling
 * ([wobble] goes from 0 to 1), or « Tu as tout lu » at the bottom with Zzz rising ([snore]).
 */
@Composable
private fun Bubble(text: Int, emoji: String, where: Alignment, wobble: Float, snore: Float? = null) {
    val sentence = stringResource(text)
    val fade = when {
        LocalInspectionMode.current -> 1f
        wobble > 0.85f -> (1f - wobble) / 0.15f
        snore != null && snore > 0.85f -> (1f - snore) / 0.15f
        else -> 1f
    }
    Box(Modifier.fillMaxSize().padding(bottom = if (where == Alignment.BottomCenter) 112.dp else 0.dp), contentAlignment = where) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .alpha(fade)
                .graphicsLayer { rotationZ = sin(wobble * PI.toFloat() * 8f) * 8f * (1f - wobble) }
                .creamGlass(radius = 24.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = sentence
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Text(emoji, fontSize = FamEmoji.Face, modifier = Modifier.padding(end = 18.dp, top = 10.dp))
                if (snore != null) {
                    val rise = (snore * 3f) % 1f
                    Text(
                        "Zzz",
                        fontSize = FamSize.Text,
                        fontWeight = FontWeight.ExtraBold,
                        color = Fam.InkSoft,
                        modifier = Modifier.offset(y = (-14 * rise).dp).alpha(1f - rise * 0.6f),
                    )
                }
            }
            Text(sentence, fontSize = FamSize.Lead, fontWeight = FontWeight.ExtraBold, color = Fam.Ink, textAlign = TextAlign.Center)
        }
    }
}
