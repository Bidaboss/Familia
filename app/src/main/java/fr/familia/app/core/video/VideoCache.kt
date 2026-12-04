package fr.familia.app.core.video

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.io.File

/**
 * The videos already seen, kept on the phone (lot « appli plus rapide »): a video of the gazette, an
 * album or a story is downloaded once, then plays from the phone, even on a weak network. One cache
 * for the whole app (a folder can only have one), 200 Mo, the oldest seen go first.
 */
@OptIn(UnstableApi::class)
object VideoCache {
    const val MAX_BYTES = 200L * 1024 * 1024

    @Volatile
    private var cache: SimpleCache? = null

    private fun cache(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(context.applicationContext.cacheDir, "video_cache"),
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                StandaloneDatabaseProvider(context.applicationContext),
            ).also { cache = it }
        }

    /**
     * A player for [url]. A video of the server goes through the cache; a file of the phone (a video
     * not yet sent) is read as it is, never copied.
     */
    fun player(context: Context, url: String): ExoPlayer {
        val builder = ExoPlayer.Builder(context)
        if (url.startsWith("https://") || url.startsWith("http://")) {
            val cached = CacheDataSource.Factory()
                .setCache(cache(context))
                .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context))
                // A broken file of the cache never stops a video: it is read from the server.
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            builder.setMediaSourceFactory(DefaultMediaSourceFactory(cached))
        }
        return builder.build()
    }

    /** Another member signs in on this phone: none of the videos stay (as the images, LocalTraces). */
    fun clear(context: Context) {
        // Never made yet in this launch: it is made, so the videos of the member before go too.
        val videos = cache(context)
        try {
            videos.keys.toList().forEach { videos.removeResource(it) }
        } catch (e: Exception) {
            // A video playing right now stays; the others are gone.
        }
    }
}
