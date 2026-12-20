package fr.familia.app.feature.tales

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/*
 * The three pictos of the tile of the story being written (maquette tuile-histoire-FIGE-v2), drawn
 * with one stroke of 2 on 24, in place of emojis: the bookmark, the quill of « Écrire la suite », the
 * hourglass of the two last authors. Drawn in black: the Icon that shows one gives its color.
 */

private fun stroked(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { d ->
            addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

/** « 2 phrases gardées secrètes »: a ribbon with a line. */
val TaleBookmarkPicto: ImageVector by lazy { stroked("marque-page", "M6 3h12v18l-6-4.5L6 21z", "M9.5 8h5") }

/** « Écrire la suite »: a pen. */
val TaleQuillPicto: ImageVector by lazy { stroked("plume", "M4 20l4-1L19 8a2.1 2.1 0 0 0-3-3L5 16z", "M14 7l3 3") }

/** « Tu pourras écrire après … »: an hourglass. */
val TaleHourglassPicto: ImageVector by lazy { stroked("sablier", "M7 3h10M7 21h10M8 3c0 5 8 5 8 9s-8 4-8 9M16 3c0 5-8 5-8 9s8 4 8 9") }
