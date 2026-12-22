package fr.familia.app.feature.settings.appearance

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.Fam
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.ThemeChoice
import fr.familia.app.core.theme.ThemePhotoImage
import fr.familia.app.core.theme.ThemePhotos
import fr.familia.app.core.theme.specialLook
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.isLargeText
import java.time.LocalDate

/**
 * Réglages > Thème (règle 15, fiche A3): a gallery of 3 columns, « Selon la saison » first. Each
 * picture is 3:4 with 14 dp corners; the chosen one has a 2 dp edge of its accent and a round check;
 * under it, its name and a dot of its accent. A tap applies the theme at once. The row « Photos »,
 * then « Thèmes spéciaux » with the same thumbnails (planche 6 du 20/12); once an animal of « Animaux »
 * is chosen, the four animals in a row of the same thumbnails under it.
 * Folded at first to a few themes, the one chosen first (AUDIT-39).
 */
@Composable
internal fun ThemeGallery(current: ThemeChoice, today: LocalDate, startOpen: Boolean = false, onChoose: (ThemeChoice) -> Unit) {
    // 2 columns in large text, so that the names keep their words (AUDIT-25, REG-12).
    val columns = if (isLargeText()) 2 else GALLERY_COLUMNS
    val animal = (current as? ThemeChoice.Photo)?.theme?.takeIf { it.isAnimal }
    // « Animaux » shows the animal chosen, else the first one; a tap on it keeps the animal chosen.
    val specials = ThemeChoice.specials.map { choice ->
        if (animal != null && (choice as? ThemeChoice.Photo)?.theme?.isAnimal == true) ThemeChoice.Photo(animal) else choice
    }
    var open by rememberSaveable { mutableStateOf(startOpen) }
    if (!open) {
        val few = fewThemes(current, if (isLargeText()) 4 else GALLERY_COLUMNS)
        val others = ThemeChoice.photos.size + ThemeChoice.specials.size - few.size
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ThumbRows(few, columns, current, today, onChoose)
            }
            FamButton(
                stringResource(R.string.appearance_more_themes, others),
                onClick = { open = true },
                kind = FamButtonKind.Secondary,
                icon = Icons.Outlined.ExpandMore,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GalleryTitle(R.string.theme_photos_title)
        ThumbRows(ThemeChoice.photos, columns, current, today, onChoose)
        GalleryTitle(R.string.theme_specials_title)
        ThumbRows(specials, columns, current, today, onChoose, animalsAsOne = true)
        if (animal != null) {
            GalleryTitle(R.string.theme_animal_title)
            ThumbRows(ThemeChoice.animals, columns, current, today, onChoose)
        }
        FamButton(
            stringResource(R.string.appearance_less_themes),
            onClick = { open = false },
            kind = FamButtonKind.Secondary,
            icon = Icons.Outlined.ExpandLess,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The [count] themes of the folded gallery: the one chosen first, then a few photos (AUDIT-39). */
internal fun fewThemes(current: ThemeChoice, count: Int): List<ThemeChoice> =
    (listOf(current, ThemeChoice.Season) + FEW.map(ThemeChoice::Photo) + ThemeChoice.photos).distinct().take(count)

private val FEW = listOf(FamiliaThemeId.Sunset, FamiliaThemeId.Lavender, FamiliaThemeId.Coast)

private const val GALLERY_COLUMNS = 3

@Composable
private fun GalleryTitle(@StringRes title: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp).semantics { heading() })
}

/** [choices] in rows of [columns]; [animalsAsOne]: an animal is named « Animaux », the theme of the row. */
@Composable
private fun ThumbRows(
    choices: List<ThemeChoice>,
    columns: Int,
    current: ThemeChoice,
    today: LocalDate,
    onChoose: (ThemeChoice) -> Unit,
    animalsAsOne: Boolean = false,
) {
    choices.chunked(columns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            row.forEach { choice ->
                val asAnimals = animalsAsOne && (choice as? ThemeChoice.Photo)?.theme?.isAnimal == true
                // The animal chosen is ticked in its own row only: one tick on the whole page (REG-116).
                ThemeThumb(choice, choice == current && !asAnimals, today, { onChoose(choice) }, Modifier.weight(1f), asAnimals)
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ThemeThumb(choice: ThemeChoice, selected: Boolean, today: LocalDate, onClick: () -> Unit, modifier: Modifier, asAnimals: Boolean = false) {
    val shown = choice.on(today)
    val accent = Color(shown.accent ?: 0xFF5A3A2E)
    val dark = Color(shown.dark ?: 0xFF2B2B2B)
    val name = when {
        choice == ThemeChoice.Season -> stringResource(R.string.theme_season)
        asAnimals -> stringResource(R.string.theme_animals)
        else -> stringResource(shown.labelRes)
    }
    val spoken = when {
        choice == ThemeChoice.Season -> stringResource(R.string.theme_season_now, stringResource(shown.labelRes))
        asAnimals -> stringResource(shown.labelRes)
        else -> null
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(FamRadius.CardShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { if (spoken != null) stateDescription = spoken }
            .padding(bottom = 6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(shape)
                .then(if (selected) Modifier.border(2.dp, accent, shape) else Modifier),
        ) {
            ThemePhotoImage(shown, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(dark),
                ) { Icon(Icons.Filled.Check, contentDescription = null, tint = Fam.OnDark, modifier = Modifier.size(14.dp)) }
            }
        }
        // The dot on the first line of the name, the name whole on 3 lines (REG-12).
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 6.dp)) {
            Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(accent))
            Text(
                name,
                fontSize = FamSize.Note,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

/**
 * « Crédits des photos » (règles 12 et 19): closed at first, a 56 dp line with its chevron; open, one
 * line per photo, « Photo de X sur Unsplash », its license, and its page in the browser.
 */
@Composable
internal fun PhotoCredits() {
    var open by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (open) R.string.appearance_credits_open else R.string.appearance_credits_closed)
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = state },
        ) {
            Text(stringResource(R.string.appearance_credits), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
        }
        if (open) {
            val uri = LocalUriHandler.current
            ThemePhotos.credited.forEach { theme ->
                val credit = ThemePhotos.credit(theme) ?: return@forEach
                val title = stringResource(theme.labelRes)
                val by = elidedStringResource(R.string.appearance_credit_by, credit.author)
                val license = stringResource(R.string.appearance_credit_license)
                val opens = stringResource(R.string.appearance_credit_open, title)
                HorizontalDivider()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button) { uri.openUri(credit.page) }
                        .semantics { contentDescription = "$title. $by. $license. $opens" }
                        .padding(vertical = 8.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    Text("$by · $license", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // The special themes drawn with characters: who owns them (SOURCES.md), a line without a link.
            FamiliaThemeId.entries.forEach { theme ->
                val owners = specialLook(theme)?.owners ?: return@forEach
                HorizontalDivider()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics(mergeDescendants = true) {}
                        .padding(vertical = 8.dp),
                ) {
                    Text(stringResource(theme.labelRes), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(owners), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
