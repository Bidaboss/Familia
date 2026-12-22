package fr.familia.app.feature.trips

import fr.familia.app.core.ui.form.endingOneLineField
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

/** The bottom button of a [TripPage]: the one full button of the screen (fiche F3). */
class TripPageAction(val text: String, val onClick: () -> Unit, val enabled: Boolean = true, val busy: Boolean = false)

/**
 * A page of a trip as the prototype draws them (fiches F3, F4): the light blue of the trips whatever
 * the theme, the white round back, the title in Fredoka with its [subtitle] (« Valise » over the trip),
 * the white round help when there is one, and the dark [action] fixed at the bottom.
 */
@Composable
internal fun TripPage(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    help: ScreenHelp? = null,
    action: TripPageAction? = null,
    /** A touch on the [subtitle] (« Tout le voyage ▾ », fiche F6) opens a choice; null: the subtitle is read only. */
    onSubtitle: (() -> Unit)? = null,
    subtitleLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Scaffold(
        containerColor = TripPathColors.Sky,
        contentColor = TripPathColors.Ink,
        topBar = {
            Row(
                Modifier.fillMaxWidth().background(TripPathColors.Sky).statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(shape = CircleShape, color = Color.White, contentColor = TripPathColors.Ink, shadowElevation = 2.dp) { BackButton(onClick = onBack) }
                val pick = if (onSubtitle != null && subtitle != null) {
                    Modifier.heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = subtitleLabel, onClick = onSubtitle)
                } else {
                    Modifier
                }
                Column(Modifier.weight(1f).then(pick).semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.Center) {
                    Text(
                        title,
                        fontFamily = titleFontFamily,
                        fontSize = if (subtitle == null) 22.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(if (onSubtitle != null) "$subtitle ▾" else subtitle, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = TripPathColors.Ink.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (help != null) Surface(shape = CircleShape, color = Color.White, contentColor = TripPathColors.Ink, shadowElevation = 2.dp) { HelpButton(help) }
            }
        },
        bottomBar = {
            if (action != null) {
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(inverseSurface = TripPathColors.Ink, inverseOnSurface = Color.White)) {
                    StickyActionBar(text = action.text, onClick = action.onClick, enabled = action.enabled, busy = action.busy)
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().heightIn(min = 0.dp), content = content)
    }
}

/** The white card of a [TripPage] (fiche F3: radius 26), in the ink of the trips. */
@Composable
internal fun TripPageCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = FamRadius.LargeShape, color = Color.White, contentColor = TripPathColors.Ink, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), content = content)
    }
}

/**
 * The 24 dp dark box of a line (fiche F3), drawn only: the whole line is the toggle, at least 56 dp
 * high, and says it is a checkbox.
 */
@Composable
internal fun TripPageCheck(checked: Boolean) {
    val shape = FamRadius.SmallShape
    Box(
        Modifier
            .size(24.dp)
            .background(if (checked) TripPathColors.Ink else Color.White, shape)
            .border(2.dp, TripPathColors.Ink, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/** « + Ajouter une ligne » at the foot of a card (fiche F3: 14 sp, 800), 56 dp high. */
@Composable
internal fun TripPageLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = TripPathColors.Ink),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 4.dp))
    }
}

/**
 * A field of a trip page (fiche F6): its [label] above in ink, a white box of 56 dp at least edged in
 * ink, the text in ink whatever the theme (the page is light blue in every theme).
 */
@Composable
internal fun TripPageField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 10,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /** A pasted answer is easier to read in a font of fixed width (enrichir B). */
    monospace: Boolean = false,
) {
    val shape = FamRadius.CardShape
    Column(modifier.fillMaxWidth()) {
        Text(label, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = TripPathColors.Ink, modifier = Modifier.padding(bottom = 4.dp))
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(if (singleLine) it.onOneLine() else it) },
            enabled = enabled,
            singleLine = singleLine && oneLineField(keyboardOptions.keyboardType),
            minLines = minLines,
            maxLines = if (singleLine) oneLineFieldMaxLines() else maxLines,
            keyboardOptions = if (singleLine) keyboardOptions.endingOneLineField() else keyboardOptions,
            textStyle = TextStyle(fontSize = if (monospace) 14.sp else 16.sp, color = TripPathColors.Ink, fontFamily = if (monospace) FontFamily.Monospace else null),
            cursorBrush = SolidColor(TripPathColors.Ink),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(Color.White, shape)
                        .border(1.5.dp, TripPathColors.Ink.copy(alpha = 0.35f), shape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { field() }
            },
        )
    }
}

/**
 * The search field of the trips (fiche F2 §3): white, 56 dp, rounded 20, the magnifier in ink and no
 * border, whatever the theme; [label] shows inside while it is empty and is read by TalkBack.
 */
@Composable
internal fun TripSearchField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = FamRadius.LargeShape
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = FamSize.Body, color = TripPathColors.Ink).inRunningFont(),
        cursorBrush = SolidColor(TripPathColors.Ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { field ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .shadow(2.dp, shape)
                    .background(Color.White, shape)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = TripPathColors.Ink)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(label, fontSize = FamSize.Body, color = Fam.InkSoft)
                    field()
                }
            }
        },
    )
}
