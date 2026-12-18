package fr.familia.app.core.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import fr.familia.app.R
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/*
 * The festive image of an event or a birthday (carte C1 « guirlande de fanions », validated by the
 * admin on 01/12; mock-up design/partage/partage-evenement-c1-v3). A 4:5 card: a violet to orange
 * gradient, a garland of pennants, the date in full in a golden disc, the title, one or two lines,
 * « Rejoins-nous » and the logo.
 *
 * Every measure below is the one of the mock-up, drawn 340 × 425 and multiplied by [S]. The text
 * zone (from TEXT_TOP down to the foot) is kept free: no confetti and no streamer is ever drawn
 * there, so nothing passes behind the title, whatever its length.
 */

private const val WIDTH = 1080
private const val HEIGHT = 1350
private const val S = WIDTH / 340f

private const val GRADIENT_TOP = 0xFF4B2F8A.toInt()
private const val GRADIENT_MIDDLE = 0xFF7A3F8F.toInt()
private const val GRADIENT_BOTTOM = 0xFFC2552F.toInt()
private const val CREAM = 0xFFFFF8EC.toInt()
private const val GOLD = 0xFFF3D9A8.toInt()
private const val MINT = 0xFF9DD6B0.toInt()
private const val APRICOT = 0xFFF2A25C.toInt()
private const val SKY = 0xFF9DB2D6.toInt()
private const val RUST = 0xFFB5532A.toInt()
private const val BROWN = 0xFF7A4A12.toInt()
private const val INK = 0xFF3A2A1A.toInt()

/** Top of the text zone; the disc and every confetti end above it. */
private const val TEXT_TOP = 256f
private const val TEXT_SIDE = 28f
private const val FOOT_SIDE = 24f
private const val FOOT_BOTTOM = 20f

/** The pennants of the garland: three corners each, then the colour. */
private val PENNANTS = listOf(
    floatArrayOf(20f, 36f, 44f, 40f, 30f, 66f) to GOLD,
    floatArrayOf(62f, 48f, 86f, 52f, 72f, 78f) to MINT,
    floatArrayOf(104f, 56f, 128f, 58f, 114f, 84f) to CREAM,
    floatArrayOf(148f, 60f, 172f, 60f, 160f, 86f) to APRICOT,
    floatArrayOf(192f, 58f, 216f, 56f, 204f, 82f) to SKY,
    floatArrayOf(236f, 52f, 260f, 48f, 248f, 74f) to GOLD,
    floatArrayOf(278f, 44f, 302f, 38f, 290f, 64f) to MINT,
)

/** « JEUDI », « 31 », « DÉCEMBRE »: the date in full, as the golden disc shows it. */
internal fun discLabels(date: LocalDate): Triple<String, String, String> = Triple(
    date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRANCE).uppercase(Locale.FRANCE),
    date.dayOfMonth.toString(),
    date.month.getDisplayName(TextStyle.FULL, Locale.FRANCE).uppercase(Locale.FRANCE),
)

/** Draws the festive card of [content], whose [ShareContent.festiveDate] is set. */
internal fun drawEventShareCard(context: Context, content: ShareContent, date: LocalDate): Bitmap {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawPaint(Paint().apply { shader = backgroundGradient() })
    canvas.save()
    canvas.scale(S, S)

    val nunito = ResourcesCompat.getFont(context, R.font.nunito) ?: Typeface.SANS_SERIF
    val fraunces = ResourcesCompat.getFont(context, R.font.fraunces) ?: Typeface.SERIF

    drawGarland(canvas)
    drawConfetti(canvas)
    drawDisc(canvas, date, nunito)
    val footTop = drawFoot(canvas, context, nunito, fraunces)
    drawTexts(canvas, content, nunito, bottom = footTop - 6f)

    canvas.restore()
    return bitmap
}

/** The CSS linear-gradient(170deg, …) of the mock-up, over the whole image. */
private fun backgroundGradient(): LinearGradient {
    val angle = Math.toRadians(170.0)
    val dx = sin(angle).toFloat()
    val dy = -cos(angle).toFloat()
    val half = (WIDTH * kotlin.math.abs(dx) + HEIGHT * kotlin.math.abs(dy)) / 2
    val cx = WIDTH / 2f
    val cy = HEIGHT / 2f
    return LinearGradient(
        cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half,
        intArrayOf(GRADIENT_TOP, GRADIENT_MIDDLE, GRADIENT_BOTTOM),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )
}

private fun drawGarland(canvas: Canvas) {
    val string = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = CREAM
        alpha = (0.8f * 255).toInt()
    }
    canvas.drawPath(Path().apply { moveTo(-10f, 20f); quadTo(170f, 70f, 350f, 20f) }, string)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    for ((p, colour) in PENNANTS) {
        fill.color = colour
        canvas.drawPath(Path().apply { moveTo(p[0], p[1]); lineTo(p[2], p[3]); lineTo(p[4], p[5]); close() }, fill)
    }
}

/** Streamers and confetti, all above TEXT_TOP and beside the disc. */
private fun drawConfetti(canvas: Canvas) {
    val streamer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }
    streamer.color = MINT
    streamer.alpha = (0.55f * 255).toInt()
    canvas.drawPath(Path().apply { moveTo(285f, 140f); quadTo(307f, 155f, 293f, 178f); quadTo(279f, 201f, 315f, 208f) }, streamer)
    streamer.color = GOLD
    streamer.alpha = (0.5f * 255).toInt()
    canvas.drawPath(Path().apply { moveTo(22f, 150f); quadTo(16f, 172f, 36f, 184f); quadTo(56f, 196f, 32f, 214f) }, streamer)

    val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    dot.color = GOLD
    canvas.drawCircle(48f, 120f, 5f, dot)
    dot.color = CREAM
    canvas.drawCircle(300f, 105f, 4f, dot)
    drawRibbon(canvas, 258f, 228f, 30f, MINT)
    drawRibbon(canvas, 62f, 230f, -30f, APRICOT)
}

private fun drawRibbon(canvas: Canvas, x: Float, y: Float, degrees: Float, colour: Int) {
    canvas.save()
    canvas.rotate(degrees, x, y)
    canvas.drawRoundRect(RectF(x, y, x + 10f, y + 5f), 2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour })
    canvas.restore()
}

private fun drawDisc(canvas: Canvas, date: LocalDate, nunito: Typeface) {
    canvas.drawCircle(170f, 172f, 74f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD })
    canvas.drawCircle(
        170f, 172f, 66f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = RUST
            pathEffect = DashPathEffect(floatArrayOf(3f, 5f), 0f)
        },
    )
    val (weekday, day, month) = discLabels(date)
    canvas.drawText(weekday, 170f, 147f, heavy(nunito, 14f, BROWN, spacing = 2f).centered())
    canvas.drawText(day, 170f, 202f, heavy(nunito, 58f, INK).centered())
    canvas.drawText(month, 170f, 223f, heavy(nunito, 11f, BROWN, spacing = 1f).centered())
}

/** « Rejoins-nous » on the left and « Familia 🌳 » on the right. Returns the top of the foot. */
private fun drawFoot(canvas: Canvas, context: Context, nunito: Typeface, fraunces: Typeface): Float {
    val label = heavy(nunito, 13f, INK)
    val text = context.getString(R.string.share_card_join)
    val lineHeight = label.fontMetrics.let { it.descent - it.ascent }
    val pill = RectF(FOOT_SIDE, 0f, FOOT_SIDE + 16f * 2 + label.measureText(text), 0f)
    pill.bottom = 425f - FOOT_BOTTOM
    pill.top = pill.bottom - lineHeight - 9f * 2
    canvas.drawRoundRect(pill, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CREAM })
    canvas.drawText(text, pill.left + 16f, pill.centerY() - (label.fontMetrics.ascent + label.fontMetrics.descent) / 2, label)

    val logo = heavy(fraunces, 22f, CREAM_WHITE).apply { textAlign = Paint.Align.RIGHT }
    val brand = context.getString(R.string.share_card_brand, context.getString(R.string.app_name))
    canvas.drawText(brand, 340f - FOOT_SIDE, pill.centerY() - (logo.fontMetrics.ascent + logo.fontMetrics.descent) / 2, logo)
    return pill.top
}

/** The title on two lines at most, then each line of [ShareContent.lines] on one line, cut by « … ». */
private fun drawTexts(canvas: Canvas, content: ShareContent, nunito: Typeface, bottom: Float) {
    val width = 340f - 2 * TEXT_SIDE
    // Two lines at 25, or three at 22 when the title needs them (AUDIT-25, GAZ-34).
    fun titleLayout(size: Float, lines: Int): StaticLayout {
        val title = heavy(nunito, size, CREAM_WHITE)
        val natural = title.fontMetrics.let { it.descent - it.ascent }
        return StaticLayout.Builder.obtain(content.title, 0, content.title.length, title, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(lines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .setLineSpacing(0f, size * 1.08f / natural)
            .build()
    }
    val whole = titleLayout(25f, Int.MAX_VALUE)
    val layout = if (whole.lineCount <= 2) whole else titleLayout(22f, 3)
    canvas.save()
    canvas.translate(TEXT_SIDE, TEXT_TOP)
    layout.draw(canvas)
    canvas.restore()

    val line = heavy(nunito, 14.5f, CREAM_WHITE).centered()
    line.alpha = (0.95f * 255).toInt()
    val box = 14.5f * 1.25f
    val metrics = line.fontMetrics
    var top = TEXT_TOP + layout.height
    for (text in content.lines.filter { it.isNotBlank() }) {
        top += 7f
        if (top + box > bottom) break
        val shown = TextUtils.ellipsize(text, line, width, TextUtils.TruncateAt.END).toString()
        val baseline = top + (box - (metrics.descent - metrics.ascent)) / 2 - metrics.ascent
        canvas.drawText(shown, 170f, baseline, line)
        top += box
    }
}

/** Plain white, as the mock-up writes its texts on the gradient. */
private const val CREAM_WHITE = 0xFFFFFFFF.toInt()

/** Nunito or Fraunces at weight 800, as the mock-up (both fonts of the app are variable). */
private fun heavy(typeface: Typeface, size: Float, colour: Int, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = typeface
    fontVariationSettings = "'wght' 800"
    textSize = size
    color = colour
    if (spacing != 0f) letterSpacing = spacing / size
}

private fun TextPaint.centered() = apply { textAlign = Paint.Align.CENTER }
