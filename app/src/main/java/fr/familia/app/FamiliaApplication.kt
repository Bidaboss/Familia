package fr.familia.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import fr.familia.app.core.cache.CacheSweep
import fr.familia.app.core.photo.PhotoSendSweep
import fr.familia.app.core.video.KeptVideos
import fr.familia.app.core.crash.CrashCatcher
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.FirebaseAppContainer
import fr.familia.app.core.data.NetworkMonitor
import fr.familia.app.core.notifications.NotificationChannels
import fr.familia.app.core.place.WIKIMEDIA_USER_AGENT
import fr.familia.app.core.ui.UnsavedWork
import okhttp3.OkHttpClient

class FamiliaApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        // First, so a crash during the start is kept too (« Plantages », récit 6 sexies).
        CrashCatcher.install(this)
        UnsavedWork.init(this)
        container = FirebaseAppContainer(this)
        networkMonitor = NetworkMonitor(this)
        NotificationChannels.create(this)
        sweepCache()
    }

    /**
     * The photos taken and the films made more than a week ago leave the cache folder, away from the
     * start of the app (lot « appli plus rapide »): they were never emptied before.
     */
    private fun sweepCache() {
        val folders = CacheSweep.FOLDERS.map { cacheDir.resolve(it) }
        Thread({
            try {
                CacheSweep.sweep(folders, System.currentTimeMillis())
            } catch (e: Exception) {
                // A file that cannot be removed stays until the next start.
            }
            try {
                // The photos of a send cancelled and never tried again (AUDIT-8).
                PhotoSendSweep.sweep(this)
            } catch (e: Exception) {
                // Tried again at the next start.
            }
            try {
                KeptVideos.of(this).sweep(System.currentTimeMillis())
            } catch (e: Exception) {
                // Tried again at the next start.
            }
        }, "familia-cache-sweep").apply { priority = Thread.MIN_PRIORITY }.start()
    }

    /**
     * The image loader of the whole app. A photo of Storage never changes behind its link (a new
     * photo gets a new link), so a photo in the cache is shown without asking the server again,
     * whatever the server's cache headers say: no second download, and it shows offline. 250 Mo
     * holds several hundred photos and all their thumbnails (an album of the 21 is about 85 Mo).
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .respectCacheHeaders(false)
        // A photo that arrives fades in (audit design, 03/12): no hard jump from the clay background.
        // A photo already in the memory cache shows at once, without the fade.
        .crossfade(PHOTO_FADE_MILLIS)
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(IMAGE_CACHE_BYTES)
                .build()
        }
        .okHttpClient {
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    if (isWikimedia(request.url.host)) {
                        chain.proceed(request.newBuilder().header("User-Agent", WIKIMEDIA_USER_AGENT).build())
                    } else {
                        chain.proceed(request)
                    }
                }
                .build()
        }
        .build()

    companion object {
        const val IMAGE_CACHE_BYTES = 250L * 1024 * 1024

        /** The fade of a photo that arrives: short, so it never feels slow. */
        const val PHOTO_FADE_MILLIS = 150

        /**
         * The Wikimedia sites ask every client for a User-Agent that names it (retour E-47): the
         * images of Commons get ours, the generic one of the app; the other images keep the default.
         */
        fun isWikimedia(host: String): Boolean =
            WIKIMEDIA_HOSTS.any { host == it || host.endsWith(".$it") }

        private val WIKIMEDIA_HOSTS = listOf("wikimedia.org", "wikipedia.org", "wikivoyage.org")
    }
}
