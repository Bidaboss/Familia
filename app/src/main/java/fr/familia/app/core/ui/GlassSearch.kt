package fr.familia.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamSize
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.LocalPhotoTheme
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * A heading between the cards (« Novembre 2026 », « Pour commencer »): on a small cream glass over a
 * photo, as in « Capsules » (white letters on the light parts of Lac read at 2:1); the usual ink on a
 * plain theme.
 */
@Composable
fun PhotoHeading(text: String, modifier: Modifier = Modifier) {
    val onPhoto = LocalPhotoTheme.current != null
    val glass = if (onPhoto) Modifier.creamGlass(16.dp).padding(horizontal = 14.dp, vertical = 6.dp) else Modifier.padding(start = 4.dp)
    Text(
        text,
        color = if (onPhoto) GlassColors.Brown else MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.ExtraBold,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier.padding(top = 8.dp).then(glass).semantics { heading() },
    )
}

/** The cream pill of the glass pages: 🔍, the hint, ✕ once something is typed. */
@Composable
fun GlassSearchField(query: String, onQuery: (String) -> Unit, hint: String) {
    val focus = LocalFocusManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .shadow(4.dp, FamRadius.Circle, clip = false)
            .clip(FamRadius.Circle)
            .background(GlassColors.Cream)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = GlassColors.Soft, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(hint, color = GlassColors.Soft, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = usefulTextMaxLines(), overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = GlassColors.Brown, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(GlassColors.Brown),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery("") }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.albums_search_clear), tint = GlassColors.Brown)
            }
        } else {
            Box(Modifier.size(56.dp))
        }
    }
}
