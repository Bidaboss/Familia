package fr.familia.app.core.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * A photo of Unsplash (règle 19): its id, the name of its file on the images server of Unsplash, and
 * who took it. Shown from Unsplash itself, never copied into the app or the public repository
 * (DESIGN-159 B); Coil keeps it in its disk cache, so it is downloaded once per phone and still shows
 * offline ([prefetchThemePhotos] fetches them all at the start).
 */
data class ThemePhoto(val id: String, val file: String, val author: String) {
    /** The page of the photo, for « Crédits des photos ». */
    val page: String get() = "https://unsplash.com/photos/$id"

    /**
     * The picture itself, 1080 px wide in JPEG: enough for a phone, light on the data plan. Straight
     * from images.unsplash.com, the hotlink Unsplash asks for: the « /download » link of the page is
     * for browsers only and gave no photo in the app (retour d'essai, APK 0.2.618).
     */
    val url: String get() = "https://images.unsplash.com/$file?w=1080&q=80&fm=jpg&fit=max"
}

/** The photo of each theme: the one table of the photos (règle 17: data, added without touching the screens). */
object ThemePhotos {
    private val photos: Map<FamiliaThemeId, ThemePhoto> = mapOf(
        FamiliaThemeId.Clouds to ThemePhoto("KOJ3CIrt1j8", "photo-1516366353199-ed694fec414f", "Fabrizio Conti"),
        FamiliaThemeId.Alps to ThemePhoto("qAD0TbXt5Ys", "photo-1783586856710-18073cc55d4d", "Daniel J. Schwarz"),
        FamiliaThemeId.Sunset to ThemePhoto("uQDRDqpYJHI", "photo-1559494007-9f5847c49d94", "Cristofer Maximilian"),
        FamiliaThemeId.Christmas to ThemePhoto("1PWlPce_ng4", "photo-1768209911442-770f3df80dc2", "Vitalijs Barilo"),
        FamiliaThemeId.Autumn to ThemePhoto("kP-LMhUp4Sw", "photo-1759675001595-7b1e5ff997f0", "Nenad Radojčić"),
        FamiliaThemeId.Lake to ThemePhoto("lpjb_UMOyx8", "photo-1439853949127-fa647821eba0", "Daniel Roe"),
        FamiliaThemeId.Lavender to ThemePhoto("2aGaN2oDPQI", "photo-1593715857983-5531aa640471", "Thomas Despeyroux"),
        FamiliaThemeId.Coast to ThemePhoto("yfQRbv7oYCg", "photo-1500828131278-8de6878641b8", "José Duarte"),
    )

    /**
     * The Unsplash photos under the pictures of the special themes (SOURCES.md): their picture is in the
     * app (ThemePicture), never downloaded, but their author is credited all the same (règle 19).
     */
    private val specials: Map<FamiliaThemeId, ThemePhoto> = mapOf(
        FamiliaThemeId.AnimalFox to ThemePhoto("tIfrzHxhPYQ", "photo-1516934024742-b461fba47600", "Sunguk Kim"),
        FamiliaThemeId.AnimalRedPanda to ThemePhoto("OApeDBma_zY", "photo-1542880941-1abfea46bba6", "Julien Mussard"),
        FamiliaThemeId.AnimalOtter to ThemePhoto("f4eIym3dD1U", "photo-1708273434243-06393bf41ec5", "Jakub Neskora"),
        FamiliaThemeId.AnimalSnowFox to ThemePhoto("L6_MQVHz3Eg", "photo-1639182946622-7de9d7efa6b4", "Jeremy Hynes"),
        FamiliaThemeId.Pirate to ThemePhoto("6NjswWHgQoY", "photo-1625509976131-86d1ba268e09", "Raimond Klavins"),
    )

    fun url(theme: FamiliaThemeId): String? = photos[theme]?.url

    fun credit(theme: FamiliaThemeId): ThemePhoto? = photos[theme] ?: specials[theme]

    /** The themes credited in « Crédits des photos », in the order of Réglages > Thème. */
    val credited: List<FamiliaThemeId> get() = FamiliaThemeId.entries.filter { it in photos || it in specials }

    /** Every photo, for [prefetchThemePhotos]. */
    val urls: List<String> get() = photos.values.map { it.url }
}

/**
 * Puts the 8 photos in the disk cache of Coil once (retour d'essai du 25/11: « charger les photos une
 * fois pour toutes »): a photo already there is not downloaded again, so a change of theme or a season
 * shows its photo at once, even offline. About 2 Mo in all. Called when the Accueil shows a photo, and
 * only on a network that is not metered (Wi-Fi): on mobile data, only the photo shown is loaded. Never
 * under Robolectric, where these requests would wait for a network that is not there.
 */
fun prefetchThemePhotos(context: android.content.Context) {
    if (android.os.Build.FINGERPRINT == "robolectric") return
    val connectivity = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return
    if (connectivity.activeNetwork == null || connectivity.isActiveNetworkMetered) return
    val loader = coil.Coil.imageLoader(context)
    ThemePhotos.urls.forEach { url ->
        loader.enqueue(coil.request.ImageRequest.Builder(context).data(url).memoryCachePolicy(coil.request.CachePolicy.DISABLED).build())
    }
}

/** The photo of [theme] (or the picture of a special theme), cropped to fill, over the gradient of its two colors until it is loaded. */
@Composable
fun ThemePhotoImage(theme: FamiliaThemeId, modifier: Modifier = Modifier) {
    val accent = Color(theme.accent ?: return)
    val dark = Color(theme.dark ?: return)
    Box(modifier) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(dark, accent, dark))))
        // A special theme: its picture is in the app (DESIGN-2, l'admin 19/12), shown at once, offline too.
        theme.picture?.let { picture -> ThemePicture(picture, Modifier.fillMaxSize()) }
        ThemePhotos.url(theme)?.let { url ->
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * The picture of a special theme, read from the app at about the size shown: a thumbnail of Réglages
 * never holds the whole 1080 × 2340 picture. Decoded once per size and kept ([SpecialPictures]).
 */
@Composable
private fun ThemePicture(@androidx.annotation.DrawableRes picture: Int, modifier: Modifier) {
    val resources = androidx.compose.ui.platform.LocalContext.current.resources
    BoxWithConstraints(modifier) {
        val wanted = with(LocalDensity.current) { maxWidth.toPx() }.toInt()
        val bitmap = remember(picture, wanted) { SpecialPictures.get(resources, picture, wanted) }
        if (bitmap != null) {
            androidx.compose.foundation.Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The pictures of the special themes already read, by picture and step of size (a few Mo at most). */
internal object SpecialPictures {
    private val cache = object : android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: androidx.compose.ui.graphics.ImageBitmap) = value.width * value.height * 4
    }

    /** [picture] read at the largest power of 2 under its 1080 px still at least [wanted] px wide. */
    fun get(resources: android.content.res.Resources, picture: Int, wanted: Int): androidx.compose.ui.graphics.ImageBitmap? {
        val sample = sampleFor(PICTURE_WIDTH, wanted)
        val key = "$picture:$sample"
        cache.get(key)?.let { return it }
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = android.graphics.BitmapFactory.decodeResource(resources, picture, options) ?: return null
        return bitmap.asImageBitmap().also { cache.put(key, it) }
    }

    /** The width of every picture of a special theme (dev-fonds, 1080 × 2340). */
    private const val PICTURE_WIDTH = 1080

    /** The power of 2 that keeps [width] at least [wanted] wide (1 when nothing is wanted). */
    fun sampleFor(width: Int, wanted: Int): Int {
        if (wanted <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= wanted) sample *= 2
        return sample
    }
}

/** How far the Accueil has scrolled, for the photo behind it to glide (règle 9). */
@Stable
class PhotoScroll {
    var offset by mutableFloatStateOf(0f)
        private set

    fun reset() {
        offset = 0f
    }

    /** Follows any list under it: what it scrolled, down or up, never above its top. */
    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            offset = (offset - consumed.y).coerceAtLeast(0f)
            return Offset.Zero
        }
    }
}

/** The photo is this much taller than the screen (A5): what it has left to glide. */
private const val PHOTO_HEIGHT = 1.18f

/** The photo moves at this part of the speed of the content. */
private const val PARALLAX = 0.25f

/**
 * The photo of [theme] behind the whole Accueil (règles 9 à 11): 118 % of the screen, gliding up
 * slowly as [scroll] goes down, under a light dark veil, darker at the top and the bottom, for the
 * white titles. Until the photo is loaded, or offline the first time, a gradient of the two colors of
 * the theme.
 */
@Composable
fun PhotoBackdrop(
    theme: FamiliaThemeId,
    scroll: PhotoScroll,
    modifier: Modifier = Modifier,
    /** False on the light paper of Manga, on the Accueil only: its texts are then in ink ([LocalPhotoInk]). */
    veil: Boolean = true,
) {
    if (!theme.isPhoto) return
    val density = LocalDensity.current
    val top = LocalPhotoExtent.current == PhotoExtent.Top
    val haze = LocalPhotoHaze.current
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .then(if (top) Modifier.background(TopOnlyCream) else Modifier)
            // What the glass cards blur, on Android 12 and newer (photoCard).
            .then(if (haze != null && !top) Modifier.hazeSource(haze) else Modifier),
    ) {
        // « Le haut seulement »: the photo covers the top 380 dp and melts into the cream.
        // The keyboard takes the bottom of the screen: the photo keeps its size behind it, it never shrinks.
        val screen = LocalConfiguration.current
        val tallest = remember(screen) { TallestHeight() }.also { it.value = maxOf(it.value, maxHeight) }
        val shown: Dp = if (top) TOP_ONLY_HEIGHT else tallest.value
        val height: Dp = shown * PHOTO_HEIGHT
        val room = with(density) { (height - shown).toPx() }
        // How far requiredHeight lifts the box, taller than the room it has (the keyboard takes some of it).
        val lift = if (top) room / 2 else with(density) { (height - maxHeight).toPx() / 2 }
        Box(
            Modifier
                .fillMaxWidth()
                .requiredHeight(height)
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    // requiredHeight centers the taller box: put its top at the top, then glide.
                    translationY = lift - (scroll.offset * PARALLAX).coerceAtMost(room)
                },
        ) {
            ThemePhotoImage(theme, Modifier.fillMaxSize())
            if (top) Box(Modifier.fillMaxSize().background(TopOnlyVeil))
        }
        if (!top && veil) Box(Modifier.fillMaxSize().background(PhotoVeil))
    }
}

/** The tallest the photo has been on this screen. */
private class TallestHeight(var value: Dp = 0.dp)

/**
 * How much of the Accueil the photo covers (l'admin, 25/11 10 h 42), a choice of each phone: the whole
 * screen (v36, the default) or the top only, the tiles then white cards and the titles dark.
 */
enum class PhotoExtent(val key: String) {
    Full("full"),
    Top("top"),
    ;

    companion object {
        fun fromKey(key: String?): PhotoExtent = entries.firstOrNull { it.key == key } ?: Full
    }
}

/** The extent chosen on this phone; Réglages > Thème sets it. */
val LocalPhotoExtent = staticCompositionLocalOf { PhotoExtent.Full }

/** « Le haut seulement »: the height of the photo, and the cream it melts into. */
private val TOP_ONLY_HEIGHT = 380.dp
private val TopOnlyCream = Color(0xFFFAFAF7)

/** A lighter veil at the top for the white header, then the photo melts into the cream from 52 %. */
private val TopOnlyVeil = Brush.verticalGradient(
    0f to Color(0x59140C05),
    0.3f to Color(0x1A140C05),
    0.52f to Color(0x00FAFAF7),
    1f to TopOnlyCream,
)

/**
 * The titles of section: white with a shadow on the photo, dark brown on the cream of « Le haut
 * seulement », and the ink of the theme without a photo theme (AUDIT-29, CAD-03): « Contraste fort »
 * and « Classique » draw a light background, where white read at 1,1:1.
 */
val PhotoSectionText: Color
    @Composable @ReadOnlyComposable
    get() = when {
        LocalPhotoTheme.current == null -> MaterialTheme.colorScheme.onBackground
        LocalPhotoExtent.current == PhotoExtent.Top -> Color(0xFF3A2A1A)
        else -> LocalPhotoInk.current ?: Color.White
    }

val PhotoSectionShadow: Shadow?
    @Composable @ReadOnlyComposable
    get() = if (LocalPhotoTheme.current == null || LocalPhotoExtent.current == PhotoExtent.Top || LocalPhotoInk.current != null) null else PhotoTitleShadow

/**
 * The ink of the texts written straight on the picture, where it has no veil: Manga on the Accueil
 * (thèmes spéciaux, brief du 20/12: « bonjour et traits du jour en encre »). Null: white with a shadow.
 * Provided by the Accueil only, under « Tout l'écran ».
 */
val LocalPhotoInk = staticCompositionLocalOf<Color?> { null }

/** [LocalPhotoInk] for the Accueil on [theme]: the ink of a special theme without veil, else null. */
@Composable
@ReadOnlyComposable
fun accueilInk(): Color? = if (LocalPhotoExtent.current == PhotoExtent.Full) LocalSpecialLook.current?.ink else null

/** The veil of A5: rgba(20,12,5) at .45, .2 at 30 %, .24 at 60 %, .45 at the bottom. */
private val PhotoVeil = Brush.verticalGradient(
    0f to Color(0x73140C05),
    0.3f to Color(0x33140C05),
    0.6f to Color(0x3D140C05),
    1f to Color(0x73140C05),
)

/**
 * A card on the photo (règle 10, A5): frosted cream with a light white edge. On Android 12 and newer
 * (RenderEffect), the photo behind is really blurred (16 dp) under a cream at 62 %, as in A5; before,
 * and while nothing provides [LocalPhotoHaze], a cream at 85 % without blur, which keeps every text
 * readable whatever the photo. « Le haut seulement »: white cards at 92 % with a cream edge, never a
 * blur (the cards lie on the cream, not on the photo).
 */
@Composable
fun Modifier.photoCard(radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    if (LocalPhotoExtent.current == PhotoExtent.Top) {
        return clip(shape).background(Color.White.copy(alpha = 0.92f)).border(1.dp, Color(0xFFF1EADF), shape)
    }
    val haze = LocalPhotoHaze.current
    val edge = Color.White.copy(alpha = 0.5f)
    return if (haze != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        clip(shape).hazeEffect(haze, PhotoGlassStyle).border(1.dp, edge, shape)
    } else {
        clip(shape).background(PhotoCardColor).border(1.dp, edge, shape)
    }
}

/**
 * The body of a tile of the Accueil (gazette, « À la une ») on a photo or special theme, in glass
 * (DEV-1 de l'admin, 20/12: « les tuiles cachent tout »): the same shape, only its fill changes. On
 * Android 12 and newer the photo is blurred behind a cream at 55 %, so its colors show through and the
 * text stays readable; before, without blur, the 85 % cream of [photoCard]. Without a photo, or with
 * « Le haut seulement » (the tiles lie on the cream), the [opaque] fill as before.
 */
@Composable
fun Modifier.photoTile(shape: androidx.compose.ui.graphics.Shape, opaque: Color): Modifier {
    val haze = LocalPhotoHaze.current
    return when {
        LocalPhotoTheme.current == null || LocalPhotoExtent.current == PhotoExtent.Top -> clip(shape).background(opaque)
        haze != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S ->
            clip(shape).hazeEffect(haze, TileGlassStyle).border(1.dp, Color.White.copy(alpha = 0.5f), shape)
        else -> clip(shape).background(PhotoCardColor).border(1.dp, Color.White.copy(alpha = 0.5f), shape)
    }
}

/** True when the tiles of the Accueil are in glass ([photoTile]): then they cast no shadow, which would darken them. */
val tilesInGlass: Boolean
    @Composable @ReadOnlyComposable
    get() = LocalPhotoTheme.current != null && LocalPhotoExtent.current == PhotoExtent.Full

/** The glass of A5 with the real blur: 16 dp of blur under a cream at 62 %, no grain. */
private val PhotoGlassStyle = HazeStyle(
    backgroundColor = Color(0xFFFFFAF2),
    tint = HazeTint(Color(0x9EFFFAF2)),
    blurRadius = 16.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color(0xD9FFFAF2)),
)

/**
 * The blur shared by [PhotoBackdrop] (what is blurred) and [photoCard] (where), provided by the app
 * around the screens that lie on the photo. Null: no blur, the 85 % cream.
 */
val LocalPhotoHaze = staticCompositionLocalOf<HazeState?> { null }

/** The cream of the cards on the photo, 85 % opaque. */
val PhotoCardColor = Color(0xD9FFFAF2)

/** The glass of the tiles: more of the photo than [PhotoGlassStyle] (55 % of cream, 20 dp of blur). */
private val TileGlassStyle = HazeStyle(
    backgroundColor = PhotoCardColor.copy(alpha = 1f),
    tint = HazeTint(PhotoCardColor.copy(alpha = 0.55f)),
    blurRadius = 20.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(PhotoCardColor),
)

/** The white titles on the photo (règle 11), with their shadow. */
val PhotoTitleShadow = Shadow(color = Color(0x99000000), offset = Offset(0f, 2f), blurRadius = 6f)
