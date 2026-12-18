package fr.familia.app.core.share

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/*
 * AUDIT-29 (TRA-04, GAZ-06, 18/12): the texts of the share images. A title cut by StaticLayout
 * ends in the middle of a word (« gra… »); here it ends after the last word that fits, then « … ».
 * And every white text posed on a photo gets a dark veil under it, so it reads at 4,5:1 at least.
 */

private const val ELLIPSIS = "…"

/**
 * [text] on [maxLines] lines at most in [width], cut after a whole word with « … » when it does not
 * fit. A single word longer than the line is the only one cut inside, as nothing else can be done.
 */
internal fun wordLayout(
    text: String,
    paint: TextPaint,
    width: Int,
    maxLines: Int,
    lineHeight: Float,
    alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
): StaticLayout {
    fun build(value: String) = StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
        .setAlignment(alignment)
        .setIncludePad(false)
        .setLineSpacing(0f, lineHeight / paint.fontMetrics.let { it.descent - it.ascent })
        .build()
    val full = build(text)
    if (full.lineCount <= maxLines) return full
    return build(fitWords(text, maxLines) { build(it).lineCount })
}

/**
 * The longest start of [text], cut between two words, that with « … » takes [maxLines] lines at
 * most according to [lines]. Pure, so that it is tested without drawing.
 */
internal fun fitWords(text: String, maxLines: Int, lines: (String) -> Int): String {
    val words = text.trim().split(Regex("\\s+"))
    for (count in words.size - 1 downTo 1) {
        val candidate = words.take(count).joinToString(" ").trimEnd(',', ';', ':', '.', '-', '·') + ELLIPSIS
        if (lines(candidate) <= maxLines) return candidate
    }
    // One word longer than every line: cut it by letters, as nothing else fits.
    val word = words.first()
    for (end in word.length - 1 downTo 1) {
        val candidate = word.take(end) + ELLIPSIS
        if (lines(candidate) <= maxLines) return candidate
    }
    return ELLIPSIS
}

/**
 * A black veil from clear at [from] to [alpha] at [to], then [alpha] down to [bottom]: under the
 * white texts of a photo (« voile dégradé noir 55 % »). With 55 %, white reads at 4,7:1 even on a
 * white photo.
 */
internal fun drawTextVeil(canvas: Canvas, left: Float, right: Float, from: Float, to: Float, bottom: Float, alpha: Float = 0.55f) {
    val dark = ((alpha * 255).toInt() shl 24)
    val shader = LinearGradient(0f, from, 0f, to, intArrayOf(0x00000000, dark), null, Shader.TileMode.CLAMP)
    canvas.drawRect(left, from, right, bottom, Paint().apply { this.shader = shader })
}
