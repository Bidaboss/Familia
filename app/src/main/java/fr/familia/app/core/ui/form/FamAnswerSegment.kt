package fr.familia.app.core.ui.form

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inLabelFont
import fr.familia.app.core.theme.specialDark

/*
 * « Je viens · Peut-être · Non » on one line (AUDIT-3 of 19/12, maquette gazette-allegee-reponse-FIGE-v2,
 * section 4, rules 9 to 16): one component for À la une, the tile of an event in the gazette, the page
 * of the event and the poll « Trouver une date ».
 */

private val TrackShape = RoundedCornerShape(28.dp)
private val PartShape = RoundedCornerShape(24.dp)
private val TrackEdge = 1.5.dp
private val TrackInset = 3.dp
private val PartMargin = 2.dp
private val PartPadding = 2.dp

/** The words of the parts: 15 sp, weight 900 (rule 10). */
private val AnswerWordStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(fontSize = FamSize.Text, fontWeight = FontWeight.Black, textAlign = TextAlign.Center).inLabelFont()

/**
 * The room a word has in one of the [parts] parts of a track [width] wide (rule 10): three for « Je viens »,
 * two for « 🙋 Je peux · Je ne peux pas » of a coup de main (maquette coup-de-main-FIGE-v1, rule 6).
 */
internal fun answerPartRoom(width: Dp, parts: Int = 3): Dp =
    (width - (TrackEdge + TrackInset) * 2) / parts.coerceAtLeast(1) - (PartMargin + PartPadding) * 2 -
        if (parts < 3) TwoPartBreath * 2 else 0.dp

/**
 * On a track of two parts the long words (« Je ne peux pas ») touched the round ends of the dark pill at
 * 130 % (passe design du 21/12, P2): each side keeps 6 more, or the parts are stacked.
 */
private val TwoPartBreath = 6.dp

/**
 * Two or three equal parts ([words]) in a track of 56 (coins 28, edge 1.5 [Fam.AnswerEdge], [Fam.AnswerTrack], 3 inside),
 * a decorative line between two parts (hidden beside the chosen one), the chosen part filled
 * [Fam.AnswerChosen] with white text. When one of the [words] does not fit on one line in its part
 * (font of the phone, real width), the parts are stacked as buttons of 56, 8 apart (rule 13):
 * the same words and the same width make the same choice for every track of a screen.
 *
 * A touch chooses; a touch on the part already chosen does nothing (rule 14). [enabled] false: the track
 * shows, inactive at 45 % (Voir comme, Mode présentation). TalkBack: a group of radio buttons,
 * « Noé : Je viens, sélectionné, 1 sur 3 » ([labels]: what is read of each part, who included).
 */
@Composable
fun FamAnswerSegment(
    words: List<String>,
    chosen: Int?,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labels: List<String> = words,
    enabled: Boolean = true,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val wordStyle = AnswerWordStyle
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = with(density) { answerPartRoom(maxWidth, words.size).toPx() }
        val stacked = remember(words, room, density.fontScale, wordStyle) {
            words.any { measurer.measure(it, wordStyle, softWrap = false, maxLines = 1).size.width > room }
        }
        val choose: (Int) -> Unit = { index ->
            if (enabled && index != chosen) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChoose(index)
            }
        }
        val group = Modifier.selectableGroup().semantics { collectionInfo = CollectionInfo(rowCount = words.size, columnCount = 1) }
        if (stacked) {
            Column(group.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                words.forEachIndexed { index, word ->
                    val on = index == chosen
                    val fill = animatedFill(on)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(TrackShape)
                            .background(fill)
                            .then(if (on) Modifier else Modifier.border(TrackEdge, Fam.AnswerEdge, TrackShape))
                            .part(index, on, enabled, labels[index]) { choose(index) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) { Word(word, on, faded = !enabled && !on) }
                }
            }
            return@BoxWithConstraints
        }
        Row(
            group
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = 56.dp)
                .clip(TrackShape)
                .background(Fam.AnswerTrack)
                .border(TrackEdge, Fam.AnswerEdge, TrackShape)
                // Only on the sides: each part is touched on the whole 56 of the track (relecture B1).
                .padding(horizontal = TrackEdge + TrackInset),
        ) {
            words.forEachIndexed { index, word ->
                val on = index == chosen
                // The line on the left of a part, hidden beside the chosen one (rule 10).
                val line = index > 0 && !on && chosen != index - 1
                val fill = animatedFill(on, track = true)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        // The touch first, on the whole height; the pill is drawn inside, with its margins.
                        .part(index, on, enabled, labels[index]) { choose(index) }
                        .drawBehind {
                            if (line) {
                                val inset = 12.dp.toPx()
                                drawLine(Fam.AnswerFilet, Offset(0f, inset), Offset(0f, size.height - inset), 1.dp.toPx())
                            }
                        }
                        .padding(horizontal = PartMargin, vertical = TrackEdge + TrackInset + PartMargin),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .clip(PartShape)
                            .background(fill)
                            .padding(horizontal = PartPadding, vertical = 4.dp),
                    ) { Word(word, on, faded = !enabled && !on) }
                }
            }
        }
    }
}

/** The fill of a part: dark when chosen, in a fade of 150 ms (cut by « Supprimer les animations »). */
@Composable
private fun animatedFill(on: Boolean, track: Boolean = false): Color {
    val rest = if (track) Color.Transparent else Fam.AnswerTrack
    // Thèmes spéciaux: only the part chosen takes the dark of the theme; the track and the words stay.
    return animateColorAsState(if (on) specialDark(Fam.AnswerChosen) else rest, tween(150), label = "answer").value
}

@Composable
private fun Word(word: String, on: Boolean, faded: Boolean) {
    // Closed: what I answered stays dark, only the others fade (GAZ-130).
    Text(word, modifier = Modifier.alpha(if (faded) 0.6f else 1f), style = AnswerWordStyle, color = if (on) Color.White else Fam.AnswerChosen, maxLines = 2)
}

/** One radio button of the group, with its place « 1 sur 3 ». The Material ripple comes with it. */
private fun Modifier.part(index: Int, on: Boolean, enabled: Boolean, label: String, onClick: () -> Unit): Modifier =
    selectable(selected = on, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .semantics {
            contentDescription = label
            collectionItemInfo = CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
        }
