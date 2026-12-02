package fr.familia.app.feature.trips.place

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.feature.trips.TripPageCard
import fr.familia.app.feature.trips.TripPageField
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.enrich.EnrichReading

/** The violet of the excursions (récit 138), for the link card and the marks « ✨ IA ». */
private val Violet = Color(0xFF4A3D8F)
private val VioletSoft = Color(0xFFE8E6F7)
private val VioletEdge = Color(0xFFC9BDF2)
private val SkyBlue = Color(0xFFDCEEF6)
private val RefusedPink = Color(0xFFFCE4E4)
private val ErrorRed = Color(0xFFB3261E)
private val DoneGreenText = Color(0xFF1E6B3A)

/** A label of the form, with « ✨ IA » after it when the AI filled that field (maquette excursions-ia-v1, écran 3). */
@Composable
internal fun AiLabel(text: String, ai: Boolean) {
    if (!ai) {
        FormLabel(text)
        return
    }
    val said = stringResource(R.string.excursion_ai_mark_description)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FormLabel(text)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = VioletSoft,
            modifier = Modifier.semantics { contentDescription = said },
        ) {
            Text(
                stringResource(R.string.excursion_ai_mark),
                color = Violet,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * Écran 1: « 🔗 Gain de temps · Lien de l'excursion » above the form of a new excursion, its field
 * and « ✨ Remplir avec une IA ». Optional: everything can be typed by hand. The link is kept only
 * while the page is open, never saved.
 */
@Composable
internal fun ExcursionLinkCard(link: String, onLink: (String) -> Unit, onFill: () -> Unit) {
    val valid = excursionLink(link) != null
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(2.dp, VioletEdge),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.excursion_ai_link_title),
                color = Violet,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.semantics { heading() },
            )
            TripPageField(
                label = stringResource(R.string.excursion_ai_link_label),
                value = link,
                onValueChange = { onLink(it.take(ExcursionAi.MAX_LINK + 1)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            if (link.isNotBlank() && !valid) FormHint(stringResource(R.string.excursion_ai_link_invalid), isError = true)
            OutlinedButton(
                onClick = onFill,
                enabled = valid,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.5.dp, Color(0xFF9DB7C4)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = TripPathColors.Ink),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.excursion_ai_fill), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
            FormHint(stringResource(R.string.excursion_ai_never_filled))
        }
    }
}

/**
 * Écran 2, « Remplir avec une IA »: « 1 · Copie le prompt » (it carries the link), « 2 · Colle la
 * réponse de l'IA », then « Remplir le formulaire ». A refused answer says why, in red, with the
 * words of « Enrichir avec une IA »; a good one fills the form and closes.
 */
@Composable
internal fun ExcursionAiDialog(link: String, currency: String?, onFill: (ExcursionFill) -> Unit, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val prompt = excursionPrompt(link, currency)
    var copied by rememberSaveable(prompt) { mutableStateOf(false) }
    var answer by rememberSaveable { mutableStateOf("") }
    var refused by rememberSaveable { mutableStateOf<EnrichReading.Refused?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = SkyBlue, contentColor = TripPathColors.Ink, modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.excursion_ai_title),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.excursion_ai_close))
                    }
                }
                TripPageCard {
                    Text(stringResource(R.string.excursion_ai_copy_title), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
                    Text(stringResource(R.string.excursion_ai_copy_hint), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().background(Color(0xFFF3F0FB), RoundedCornerShape(14.dp)).padding(12.dp)) {
                        Text(prompt, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 6)
                    }
                }
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(prompt))
                        copied = true
                    },
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TripPathColors.Ink, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.enrich_copy), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
                if (copied) {
                    Row(
                        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = DoneGreenText, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.enrich_copied), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DoneGreenText)
                    }
                }
                TripPageCard {
                    Text(stringResource(R.string.excursion_ai_paste_title), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
                    TripPageField(
                        label = stringResource(R.string.enrich_answer),
                        value = answer,
                        onValueChange = {
                            answer = it.take(ExcursionAi.MAX_ANSWER + 1)
                            refused = null
                        },
                        singleLine = false,
                        minLines = 5,
                        maxLines = 12,
                        monospace = true,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                refused?.let { why ->
                    Surface(shape = RoundedCornerShape(18.dp), color = RefusedPink, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(refusedText(why)),
                            color = ErrorRed,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        when (val reading = readExcursionAnswer(answer)) {
                            is ExcursionReading.Read -> onFill(reading.fill)
                            is ExcursionReading.Refused -> refused = reading.why
                        }
                    },
                    enabled = answer.isNotBlank(),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(2.dp, TripPathColors.Ink),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFFFF8EC), contentColor = TripPathColors.Ink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.excursion_ai_apply), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

private fun refusedText(refused: EnrichReading.Refused): Int = when (refused) {
    EnrichReading.Refused.Empty -> R.string.enrich_refused_empty
    EnrichReading.Refused.TooLong -> R.string.enrich_refused_too_long
    EnrichReading.Refused.NotJson -> R.string.enrich_refused_not_json
    EnrichReading.Refused.NothingToAdd -> R.string.enrich_refused_nothing
}
