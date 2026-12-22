package fr.familia.app.core.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import fr.familia.app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Partage d'un voyage v1 (validé le 03/12, design/partage/partage-voyage-v1.html): a square image.
 * A: the photo of the trip, full frame, a dark veil at the bottom. B: without it, the blue of the
 * Voyages and a globe drawn here, the same for every trip: nothing more than the title and the dates.
 * The mock-up is 340 px wide; everything below is written in its units, then scaled to 1080.
 */

private const val SIZE = 1080
private const val S = SIZE / 340f

private const val CREAM = 0xFFFFF8EC.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val INK = 0xFF3A2A1A.toInt()
private const val INK_SOFT = 0xFF53443D.toInt()
private const val BLUE = 0xFFDDEFF7.toInt()
private const val SEA = 0xFF7FB6D6.toInt()
private const val LAND = 0xFFCFE6C8.toInt()
private const val RUST = 0xFFB5541C.toInt()

/** The logo on the blue of B (AUDIT-29, TRA-04): a deep rust, 5,9:1 on the blue (4,2:1 with RUST). */
private const val RUST_DEEP = 0xFF9A3C17.toInt()

private const val SIDE = 24f
private const val TEXT_BOTTOM = 62f
private const val FOOT_BOTTOM = 18f

/** VOB-12: past this many letters, the title of the card is written smaller, on 3 lines at most. */
private const val LONG_TITLE = 40

private val dayMonth = DateTimeFormatter.ofPattern("d\u00A0MMMM", Locale.FRANCE)
private val dayMonthYear = DateTimeFormatter.ofPattern("d\u00A0MMMM yyyy", Locale.FRANCE)

/**
 * The dates of the card on one line: « 30 août → 12 septembre 2027 », the year once when both days
 * share it, « 30 décembre 2026 → 3 janvier 2027 » otherwise, « 30 août 2027 » for one day. « 1er »
 * as French writes the first of the month.
 */
fun tripCardDates(start: LocalDate, end: LocalDate): String {
    fun first(text: String, date: LocalDate) = if (date.dayOfMonth == 1) "1er" + text.removePrefix("1") else text
    val last = first(end.format(dayMonthYear), end)
    return when {
        start == end -> last
        start.year == end.year -> "${first(start.format(dayMonth), start)} → $last"
        else -> "${first(start.format(dayMonthYear), start)} → $last"
    }
}

/** Draws the card of a trip, whose [ShareContent.tripTag] is set: with its [ShareContent.photo], or the globe. */
internal fun drawTripShareCard(context: Context, content: ShareContent, tag: String): Bitmap {
    val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val photo = content.photo
    if (photo != null) drawFullPhoto(canvas, photo) else canvas.drawColor(BLUE)
    canvas.save()
    canvas.scale(S, S)

    val nunito = ResourcesCompat.getFont(context, R.font.nunito) ?: Typeface.SANS_SERIF
    val fraunces = ResourcesCompat.getFont(context, R.font.fraunces) ?: Typeface.SERIF
    val onPhoto = photo != null

    val texts = tripTexts(content, nunito, fraunces, onPhoto)
    if (onPhoto) {
        // AUDIT-29 (TRA-04): the veil is dark from just above the title down to the foot, whatever the photo.
        drawTextVeil(canvas, 0f, 340f, from = texts.top - 48f, to = texts.top - 4f, bottom = 340f, alpha = 0.6f)
    } else {
        // The globe a little smaller and higher, so that a title on two lines never runs over it; smaller
        // still when the title takes more room (VOB-12, audit 18/12).
        val scale = globeScale(texts.top)
        canvas.save()
        canvas.scale(scale, scale, 170f, 38f)
        drawGlobe(canvas)
        canvas.restore()
    }

    // The kind, top left.
    drawPill(canvas, tag, heavy(nunito, 13f, INK), left = 22f, top = 20f, padX = 14f, padY = 7f, fill = if (onPhoto) CREAM else WHITE)

    // The foot: « Découvre le carnet » and « Familia 🌳 ».
    val label = heavy(nunito, 13f, INK)
    val pillHeight = lineHeight(label) + 8f * 2
    val pillBottom = 340f - FOOT_BOTTOM
    drawPill(canvas, context.getString(R.string.share_trip_card_open), label, left = SIDE, top = pillBottom - pillHeight, padX = 15f, padY = 8f, fill = if (onPhoto) CREAM else WHITE)
    val logo = heavy(fraunces, 22f, if (onPhoto) WHITE else RUST_DEEP).apply { textAlign = Paint.Align.RIGHT }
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

/** The globe of B drawn at this scale at most, from the top of the image: its bottom at 182. */
private const val GLOBE_SCALE = 0.88f

/**
 * VOB-12: the scale of the globe (around y 38) that keeps its bottom, stroke included, 10 above the title
 * whose top is [titleTop]: 0,88 for a short title, down to 0,6 for a long one on 3 lines.
 */
internal fun globeScale(titleTop: Float): Float = ((titleTop - 10f - 38f) / (GLOBE_BOTTOM - 38f)).coerceIn(0.6f, GLOBE_SCALE)

/** The bottom of the globe drawn at full size: centre 120, radius 82, stroke 1,5. */
private const val GLOBE_BOTTOM = 203.5f

/** The title laid out above the dates; [top] is the top of the title, where the veil starts. */
private class TripTexts(val title: StaticLayout, val top: Float, val dates: String?, val datesPaint: TextPaint, val datesBaseline: Float) {
    fun draw(canvas: Canvas) {
        if (dates != null) canvas.drawText(dates, SIDE, datesBaseline, datesPaint)
        canvas.save()
        canvas.translate(SIDE, top)
        title.draw(canvas)
        canvas.restore()
    }
}

/**
 * The title on two lines, three for a long one in 26 instead of 30 (VOB-12), cut after a whole word
 * (AUDIT-29); the dates on one line under it, just above the foot.
 */
private fun tripTexts(content: ShareContent, nunito: Typeface, fraunces: Typeface, onPhoto: Boolean): TripTexts {
    val width = 340f - 2 * SIDE
    val dates = heavy(nunito, 15f, if (onPhoto) WHITE else INK_SOFT, weight = 700)
    val datesBottom = 340f - TEXT_BOTTOM
    val datesText = content.lines.firstOrNull { it.isNotBlank() }
    val shown = datesText?.let { TextUtils.ellipsize(it, dates, width, TextUtils.TruncateAt.END).toString() }
    val titleBottom = if (datesText != null) datesBottom - lineHeight(dates) - 8f else datesBottom
    val long = content.title.length > LONG_TITLE
    val size = if (long) 26f else 30f
    val title = heavy(fraunces, size, if (onPhoto) WHITE else INK)
    val layout = wordLayout(content.title.replace('\'', '’'), title, width.toInt(), if (long) 3 else 2, size * 1.05f)
    return TripTexts(layout, titleBottom - layout.height, shown, dates, datesBottom - dates.fontMetrics.descent)
}

/** The globe of B, as the mock-up draws it: the sea, two lands, a dotted route and three rounds. */
private fun drawGlobe(canvas: Canvas) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = SEA
    canvas.drawCircle(170f, 120f, 82f, paint)
    paint.color = LAND
    canvas.drawPath(
        Path().apply {
            moveTo(120f, 80f)
            rQuadTo(30f, -14f, 52f, 6f)
            rQuadTo(22f, 18f, 40f, -4f)
            rLineTo(10f, 30f)
            rQuadTo(-26f, 22f, -52f, 12f)
            rQuadTo(-30f, -10f, -50f, 14f)
            close()
        },
        paint,
    )
    canvas.drawPath(
        Path().apply {
            moveTo(110f, 118f)
            rQuadTo(-10f, 24f, 8f, 40f)
            rQuadTo(16f, -4f, 14f, -26f)
            close()
        },
        paint,
    )
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = WHITE
    }
    canvas.drawCircle(170f, 120f, 82f, stroke)
    // « Q150 90 176 100 T214 84 »: the second control point mirrors the first around (176, 100).
    stroke.color = RUST
    stroke.strokeCap = Paint.Cap.ROUND
    stroke.pathEffect = DashPathEffect(floatArrayOf(2f, 6f), 0f)
    canvas.drawPath(Path().apply { moveTo(132f, 138f); quadTo(150f, 90f, 176f, 100f); quadTo(202f, 110f, 214f, 84f) }, stroke)
    stroke.pathEffect = null
    for ((x, y) in listOf(132f to 138f, 176f to 100f)) {
        paint.color = WHITE
        canvas.drawCircle(x, y, 7f, paint)
        canvas.drawCircle(x, y, 7f, stroke)
    }
    paint.color = RUST
    canvas.drawCircle(214f, 84f, 7f, paint)
}

/** A rounded pill of [text], [top] left at ([left], [top]). */
private fun drawPill(canvas: Canvas, text: String, paint: TextPaint, left: Float, top: Float, padX: Float, padY: Float, fill: Int) {
    val height = lineHeight(paint) + padY * 2
    val box = RectF(left, top, left + padX * 2 + paint.measureText(text), top + height)
    canvas.drawRoundRect(box, height / 2, height / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
    canvas.drawText(text, box.left + padX, box.centerY() - (paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2, paint)
}

/** Fills the whole image with [photo], cropped to its centre. */
private fun drawFullPhoto(canvas: Canvas, photo: Bitmap) {
    val scale = maxOf(SIZE.toFloat() / photo.width, SIZE.toFloat() / photo.height)
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate((SIZE - photo.width * scale) / 2, (SIZE - photo.height * scale) / 2)
    }
    val shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
    canvas.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
}

private fun lineHeight(paint: TextPaint): Float = paint.fontMetrics.let { it.descent - it.ascent }

/** Nunito or Fraunces at [weight], as the mock-up (both fonts of the app are variable). */
private fun heavy(typeface: Typeface, size: Float, colour: Int, weight: Int = 800) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = typeface
    fontVariationSettings = "'wght' $weight"
    textSize = size
    color = colour
}
