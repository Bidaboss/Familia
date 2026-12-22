package fr.familia.app.feature.feed

import fr.familia.app.core.theme.Fam
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize

/** The shape of the mosaic of a card (spec-mosaique-v1, 30/11): how many tiles, and the « +N ». */
data class MosaicLayout(val tiles: Int, val more: Int)

/**
 * 2 photos side by side, 3 as a large one and two small ones, 4 and more as a grid of 4 whose last
 * says « +N » for the others. A single photo is no mosaic (null): it stays large, as before.
 */
fun mosaicLayout(count: Int): MosaicLayout? = when {
    count < 2 -> null
    count <= 4 -> MosaicLayout(count, 0)
    else -> MosaicLayout(4, count - 4)
}

private val MosaicHeight = 190.dp
private val MosaicGap = 3.dp
private val MosaicShape = FamRadius.CardShape

/** The brown veil of the « +N » tile (spec: « sur voile brun »). */
private val MoreVeil = Color(0xB33A2A1A)

/**
 * The photos of a card in the gazette, 2 to 4 tiles of a fixed height. It takes no touch of its
 * own: a touch anywhere on it is the card's, which opens the publication (not the album, not the
 * viewer). Said as one image: « 9 photos ».
 */
@Composable
internal fun FeedMosaic(paths: List<String>, modifier: Modifier = Modifier) {
    val layout = mosaicLayout(paths.size) ?: return
    val spoken = pluralStringResource(R.plurals.feed_mosaic_photos, paths.size, paths.size)
    val tile: @Composable (Int, Modifier) -> Unit = { index, m ->
        Box(m) {
            StorageImage(paths[index], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (index == 3 && layout.more > 0) {
                Box(Modifier.fillMaxSize().background(MoreVeil), contentAlignment = Alignment.Center) {
                    Text("+${layout.more}", color = Fam.OnDark, fontSize = FamSize.Hero, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(MosaicHeight)
            .clip(MosaicShape)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        when (layout.tiles) {
            2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(MosaicGap)) {
                tile(0, Modifier.weight(1f).fillMaxSize())
                tile(1, Modifier.weight(1f).fillMaxSize())
            }
            3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(MosaicGap)) {
                tile(0, Modifier.weight(1.4f).fillMaxSize())
                Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(MosaicGap)) {
                    tile(1, Modifier.weight(1f).fillMaxWidth())
                    tile(2, Modifier.weight(1f).fillMaxWidth())
                }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(MosaicGap)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MosaicGap)) {
                    tile(0, Modifier.weight(1f).fillMaxSize())
                    tile(1, Modifier.weight(1f).fillMaxSize())
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MosaicGap)) {
                    tile(2, Modifier.weight(1f).fillMaxSize())
                    tile(3, Modifier.weight(1f).fillMaxSize())
                }
            }
        }
    }
}
