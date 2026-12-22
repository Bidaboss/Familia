package fr.familia.app.core.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import fr.familia.app.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Récit 141, partages v1 (validés le 03/12, design/partage/partage-tous-v1.html): the square card
 * of a poll, a good news, « Mes envies »… The same frame as the trip: a pill top left, a big emoji,
 * the title on two lines at most, a line or three under it, a cream button and « Familia 🌳 ».
 * The mock-up is 340 px wide; everything below is written in its units, then scaled to 1080.
 */

private const val SIZE = 1080
private const val S = SIZE / 340f

private const val CREAM = 0xFFFFF8EC.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val INK = 0xFF3A2A1A.toInt()

private const val SIDE = 24f
private const val TEXT_BOTTOM = 62f
private const val FOOT_BOTTOM = 18f

/** The background of a square card. */
sealed interface SquareLook {
    /** The CSS linear-gradient(170deg, …) of the mock-up: [colours] at [stops]. */
    data class Gradient(val colours: List<Int>, val stops: List<Float>) : SquareLook

    /** [ShareContent.photo] full frame, a dark veil at the bottom; the gradient [fallback] without it. */
    data class Photo(val fallback: Gradient) : SquareLook

    /** « Inviter dans Familia » (carte 6 of the mock-up): cream, the tree in a golden round, centred texts, a rust button. */
    data object Invite : SquareLook
}

/**
 * What a square card shows beyond [ShareContent.title]: its [tag] (« 📊 Sondage »), its [icon], the
 * [body] under the title (at most [bodyLines] lines, then « … ») and the words of its [button].
 */
data class SquareCard(
    val tag: String,
    val icon: String?,
    val body: String?,
    /** What to do with the message; null when there is nothing to do but follow its link (CAD-47). */
    val button: String?,
    val look: SquareLook,
    val bodyLines: Int = 3,
    /** The title on the image when it differs from the one of the message (« Une bonne nouvelle de … »). */
    val title: String? = null,
)

/**
 * Bordeaux to orange of a good news (g2 of the mock-up), under its photo when it may go out. It
 * ends on a deep orange (AUDIT-29, GAZ-06): the white logo read at 2,2:1 on the light #E8A15A, 5,45:1 now.
 */
val GoodNewsLook = SquareLook.Photo(SquareLook.Gradient(listOf(0xFF8A3A5C.toInt(), 0xFFC2552F.toInt(), 0xFFB04A28.toInt()), listOf(0f, 0.7f, 1f)))

/** Violet to orange of « Mes envies » (g4 of the mock-up), ending on the deep orange where white reads at 5,45:1. */
val WishesLook = SquareLook.Gradient(listOf(0xFF4B2F8A.toInt(), 0xFF7A3F8F.toInt(), 0xFFB04A28.toInt()), listOf(0f, 0.55f, 1f))

/**
 * Blue of the poll (g1 of the mock-up), kept deep down to the bottom (AUDIT-29, GAZ-06): the white
 * title and logo read at 1,95:1 on the light #7FC4D6, 4,8:1 at least now.
 */
val PollLook = SquareLook.Gradient(listOf(0xFF1F5A7A.toInt(), 0xFF2A6F8C.toInt(), 0xFF2E7A99.toInt()), listOf(0f, 0.6f, 1f))

/** Draws the square card [card] of [content]. No network, no data beyond what the image shows. */
internal fun drawSquareShareCard(context: Context, content: ShareContent, card: SquareCard): Bitmap {
    if (card.look == SquareLook.Invite) return drawInviteCard(context, content, card)
    val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val photo = content.photo.takeIf { card.look is SquareLook.Photo }
    when {
        photo != null -> drawFullPhoto(canvas, photo)
        else -> {
            val gradient = when (val look = card.look) {
                is SquareLook.Gradient -> look
                is SquareLook.Photo -> look.fallback
                SquareLook.Invite -> error("drawn by drawInviteCard")
            }
            canvas.drawPaint(Paint().apply { shader = gradient170(gradient) })
        }
    }
    canvas.save()
    canvas.scale(S, S)

    val nunito = ResourcesCompat.getFont(context, R.font.nunito) ?: Typeface.SANS_SERIF
    val fraunces = ResourcesCompat.getFont(context, R.font.fraunces) ?: Typeface.SERIF

    val texts = squareTexts(card.title ?: content.title, card, nunito, fraunces)
    if (photo != null) {
        // AUDIT-29 (GAZ-06): the veil is dark from just above the title down to the foot, whatever the photo.
        drawTextVeil(canvas, 0f, 340f, from = texts.top - 48f, to = texts.top - 4f, bottom = 340f, alpha = 0.6f)
    } else if (card.icon != null) {
        // The big emoji, centred, its box from 44 to 128.
        val icon = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 84f
            textAlign = Paint.Align.CENTER
        }
        val metrics = icon.fontMetrics
        canvas.drawText(card.icon, 170f, 44f + (84f - (metrics.descent - metrics.ascent)) / 2 - metrics.ascent, icon)
    }

    squarePill(canvas, card.tag, squarePaint(nunito, 13f, INK), left = 22f, top = 20f, padX = 14f, padY = 7f, fill = CREAM)

    val label = squarePaint(nunito, 13f, INK)
    val pillHeight = squareLineHeight(label) + 8f * 2
    val pillBottom = 340f - FOOT_BOTTOM
    if (card.button != null) squarePill(canvas, card.button, label, left = SIDE, top = pillBottom - pillHeight, padX = 15f, padY = 8f, fill = CREAM)
    val logo = squarePaint(fraunces, 22f, WHITE).apply { textAlign = Paint.Align.RIGHT }
    val centre = pillBottom - pillHeight / 2
    canvas.drawText(
        context.getString(R.string.share_card_brand, context.getString(R.string.app_name)),
        340f - SIDE,
        centre - (logo.fontMetrics.ascent + logo.fontMetrics.descent) / 2,
        logo,
    )

    texts.draw(canvas)
    canvas.restore()
    return bitmap
}

private const val INVITE_CREAM = 0xFFFFF6F0.toInt()
private const val INVITE_GOLD = 0xFFF3D9A8.toInt()
private const val INVITE_RUST = 0xFFB5541C.toInt()
private const val INVITE_INK = 0xFF231A16.toInt()
private const val INVITE_SOFT = 0xFF53443D.toInt()

/**
 * « Inviter dans Familia »: the tree in its golden round with four rust dots, the title and the line
 * centred, the rust button « Installe Familia » centred at the bottom. No token, no link on it.
 */
private fun drawInviteCard(context: Context, content: ShareContent, card: SquareCard): Bitmap {
    val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(INVITE_CREAM)
    canvas.save()
    canvas.scale(S, S)
    val nunito = ResourcesCompat.getFont(context, R.font.nunito) ?: Typeface.SANS_SERIF
    val fraunces = ResourcesCompat.getFont(context, R.font.fraunces) ?: Typeface.SERIF

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = INVITE_GOLD
    canvas.drawCircle(170f, 112f, 64f, paint)
    paint.color = INVITE_RUST
    paint.alpha = (0.85f * 255).toInt()
    for ((x, y, r) in listOf(Triple(86f, 62f, 6f), Triple(262f, 78f, 5f), Triple(64f, 150f, 4f), Triple(282f, 150f, 6f))) canvas.drawCircle(x, y, r, paint)
    card.icon?.let { icon ->
        val tree = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 68f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(icon, 170f, 134f, tree)
    }

    // The button, centred at the bottom.
    val label = squarePaint(nunito, 13f, WHITE)
    val pillHeight = squareLineHeight(label) + 8f * 2
    val button = card.button.orEmpty()
    val pillWidth = 15f * 2 + label.measureText(button)
    squarePill(canvas, button, label, left = 170f - pillWidth / 2, top = 340f - FOOT_BOTTOM - pillHeight, padX = 15f, padY = 8f, fill = INVITE_RUST)

    // The texts, centred, ending 70 above the bottom.
    val width = (340f - 2 * SIDE).toInt()
    val body = card.body?.takeIf { it.isNotBlank() }?.let { wordLayout(it, squarePaint(nunito, 15f, INVITE_SOFT, weight = 700), width, card.bodyLines, 15f * 1.3f, Layout.Alignment.ALIGN_CENTER) }
    val title = wordLayout(card.title ?: content.title, squarePaint(fraunces, 27f, INVITE_INK), width, 2, 27f * 1.07f, Layout.Alignment.ALIGN_CENTER)
    val bottom = 340f - 70f
    val bodyTop = if (body != null) bottom - body.height else bottom
    val titleTop = (if (body != null) bodyTop - 8f else bottom) - title.height
    canvas.save()
    canvas.translate(SIDE, titleTop)
    title.draw(canvas)
    canvas.restore()
    if (body != null) {
        canvas.save()
        canvas.translate(SIDE, bodyTop)
        body.draw(canvas)
        canvas.restore()
    }
    canvas.restore()
    return bitmap
}

/** The title and the body laid out, [top] being the top of the title: the veil starts above it. */
private class SquareTexts(val title: StaticLayout, val titleTop: Float, val body: StaticLayout?, val bodyTop: Float) {
    val top: Float get() = titleTop

    fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(SIDE, titleTop)
        title.draw(canvas)
        canvas.restore()
        if (body != null) {
            canvas.save()
            canvas.translate(SIDE, bodyTop)
            body.draw(canvas)
            canvas.restore()
        }
    }
}

/**
 * The title on two lines at most, cut after a whole word (AUDIT-29, TRA-04), the body under it on
 * [SquareCard.bodyLines] at most, both ending above the foot.
 */
private fun squareTexts(titleText: String, card: SquareCard, nunito: Typeface, fraunces: Typeface): SquareTexts {
    val width = (340f - 2 * SIDE).toInt()
    val bodyText = card.body?.takeIf { it.isNotBlank() }
    val body = bodyText?.let { wordLayout(it, squarePaint(nunito, 15f, WHITE, weight = 700), width, card.bodyLines, 15f * 1.3f) }
    // Two lines at 28, or three at 24 when the title needs them, always cut after a word (AUDIT-25, GAZ-34).
    val whole = wordLayout(titleText, squarePaint(fraunces, 28f, WHITE), width, Int.MAX_VALUE, 28f * 1.07f)
    val title = if (whole.lineCount <= 2) whole else wordLayout(titleText, squarePaint(fraunces, 24f, WHITE), width, 3, 24f * 1.07f)
    val bottom = 340f - TEXT_BOTTOM
    val bodyTop = if (body != null) bottom - body.height else bottom
    val titleTop = (if (body != null) bodyTop - 8f else bottom) - title.height
    return SquareTexts(title, titleTop, body, bodyTop)
}

/** The CSS linear-gradient(170deg, …) over the whole square. */
private fun gradient170(look: SquareLook.Gradient): LinearGradient {
    val angle = Math.toRadians(170.0)
    val dx = sin(angle).toFloat()
    val dy = -cos(angle).toFloat()
    val half = (SIZE * abs(dx) + SIZE * abs(dy)) / 2
    val c = SIZE / 2f
    return LinearGradient(c - dx * half, c - dy * half, c + dx * half, c + dy * half, look.colours.toIntArray(), look.stops.toFloatArray(), Shader.TileMode.CLAMP)
}

private fun squarePill(canvas: Canvas, text: String, paint: TextPaint, left: Float, top: Float, padX: Float, padY: Float, fill: Int) {
    val height = squareLineHeight(paint) + padY * 2
    val box = RectF(left, top, left + padX * 2 + paint.measureText(text), top + height)
    canvas.drawRoundRect(box, height / 2, height / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
    canvas.drawText(text, box.left + padX, box.centerY() - (paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2, paint)
}

/** Fills the whole square with [photo], cropped to its centre. */
private fun drawFullPhoto(canvas: Canvas, photo: Bitmap) {
    val scale = maxOf(SIZE.toFloat() / photo.width, SIZE.toFloat() / photo.height)
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate((SIZE - photo.width * scale) / 2, (SIZE - photo.height * scale) / 2)
    }
    val shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
    canvas.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
}

private fun squareLineHeight(paint: TextPaint): Float = paint.fontMetrics.let { it.descent - it.ascent }

private fun squarePaint(typeface: Typeface, size: Float, colour: Int, weight: Int = 800) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = typeface
    fontVariationSettings = "'wght' $weight"
    textSize = size
    color = colour
}
