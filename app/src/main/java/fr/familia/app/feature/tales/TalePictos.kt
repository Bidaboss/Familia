package fr.familia.app.feature.tales

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/*
 * The pictos of the tile of the story being written (maquette tuile-histoire-FIGE-v2), drawn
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

/** « Plus que 3 phrases avant la fin », « Demain, on écrit la fin »: a bell (concours de fins). */
val TaleBellPicto: ImageVector by lazy { stroked("cloche", "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z", "M10 20.5a2 2 0 0 0 4 0") }

/** « 5 fins à départager »: a ballot box with its ticked paper. */
val TaleUrnPicto: ImageVector by lazy { stroked("urne", "M4 13h16v7H4z", "M8 13V5h8v8", "M10 9l1.6 1.6L14.5 7.5") }

/** « Ton vote est enregistré »: a tick. */
val TaleTickPicto: ImageVector by lazy { stroked("coche", "M5 12.5l4.5 4.5L19 7.5") }
