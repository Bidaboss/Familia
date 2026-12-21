package fr.familia.app.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

/**
 * A text that begins with an emoji (« 🗓️ Voir l'événement », « ⏳ jusqu'au 21 déc. »): when the set of
 * [Picto] has it, the app draws it, the same on every phone (never the « July 17 » of an old calendar,
 * audit design 20/12); else the text as it is. TalkBack reads it as before, emoji included.
 */
@Composable
fun PictoText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val space = text.indexOf(' ')
    val picto = if (space > 0) Picto.of(text.substring(0, space)) else null
    if (picto == null) {
        Text(text, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines, overflow = overflow, style = style)
        return
    }
    val shown = buildAnnotatedString {
        // The emoji itself as the text behind the picto (never empty): copied or read, the words stay the same.
        appendInlineContent(PICTO_ID, text.substring(0, space))
        append(text.substring(space))
    }
    val inline = mapOf(
        PICTO_ID to InlineTextContent(Placeholder(PICTO_EM.em * picto.ratio, PICTO_EM.em, PlaceholderVerticalAlign.TextCenter)) {
            Image(painterResource(picto.image), contentDescription = null, modifier = Modifier.fillMaxSize())
        },
    )
    Text(shown, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines, overflow = overflow, inlineContent = inline, style = style)
}

private const val PICTO_ID = "picto"

/** The picto as high as the capitals and a little more, like the emoji it replaces. */
private const val PICTO_EM = 1.15f
