package fr.familia.app.core.data

import fr.familia.app.core.money.ExchangeRates
import fr.familia.app.core.money.OpenExchangeRates
import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumPhotoRepository
import fr.familia.app.core.album.FirestoreAlbumIndexRepository
import fr.familia.app.core.album.FirestoreAlbumPhotoRepository
import fr.familia.app.core.cache.CacheSweep
import fr.familia.app.core.photo.CoilSentPhotoCache
import fr.familia.app.core.video.VideoCache
import fr.familia.app.core.photo.FirebasePhotoStorage
import fr.familia.app.core.photo.PhotoEncoder
import fr.familia.app.core.photo.PhotoLinks
import fr.familia.app.core.photo.PhotoStorage
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.photo.PreferencesLinks
import fr.familia.app.core.photo.StoragePhotoUploader
import fr.familia.app.core.place.AndroidPlaceLocator
import fr.familia.app.core.place.NearbyPlaces
import fr.familia.app.core.place.OverpassNearbyPlaces
import fr.familia.app.core.place.OverpassPlaceSearch
import fr.familia.app.core.place.PlaceSearch
import fr.familia.app.core.place.PlaceArticles
import fr.familia.app.core.place.WIKIPEDIA_HOST
import fr.familia.app.core.place.WikimediaPlaceArticles
import fr.familia.app.core.place.OpenMeteoWeather
import fr.familia.app.core.place.PlaceWeather
import fr.familia.app.core.place.PlacePhotos
import fr.familia.app.core.place.WikimediaPlacePhotos
import fr.familia.app.core.usage.UsageTracker
import fr.familia.app.core.video.Media3PhotoFilmMaker
import fr.familia.app.core.video.PhotoFilmMaker
import fr.familia.app.feature.auth.AuthRepository
import fr.familia.app.feature.auth.FirebaseAuthRepository
import fr.familia.app.feature.auth.GoogleCredentialProvider
import java.io.File

/**
 * Manual dependency injection: everything the screens reach, built once by
 * [fr.familia.app.FamiliaApplication] ([FirebaseAppContainer]). Each repository is null when
 * Firebase is not configured yet.
 *
 * « Voir comme » (PRD, rôles) gives the screens a [fr.familia.app.core.viewas.ViewAsContainer]
 * instead, where every write is refused. A new field goes here, in [FirebaseAppContainer] and in
 * ViewAsContainer (the compiler asks for all three), with a read-only version there.
 */
interface AppContainer {
    val authRepository: AuthRepository?
    val memberRepository: MemberRepository?
    val linkPreviewRepository: LinkPreviewRepository
    val memberPhotoRepository: MemberPhotoRepository?
    /** La fiche de chaque membre (récit 7 bis). */
    val memberCardRepository: MemberCardRepository?
    val eventRepository: EventRepository?
    val rsvpRepository: RsvpRepository?
    val bringRepository: BringRepository?

    /** « Ma valise » (récit 62). */
    val packingRepository: PackingRepository? get() = null

    /** The surprises (brief Cadeaux et Surprise du 25/11). */
    val surpriseRepository: SurpriseRepository? get() = null
    val eventCommentRepository: EventCommentRepository?

    /** The comments of a good news (récit 67), with the same calls as those of an event. */
    val goodNewsCommentRepository: EventCommentRepository? get() = null

    /** La gazette (récits 115, 116): the J'aime of a card, and the comments of the cards without their own. */
    val gazetteThreadRepository: GazetteThreadRepository? get() = null
    val gazetteCommentRepository: EventCommentRepository? get() = null

    /** Les publications de la gazette (récit 117). */
    val gazettePostRepository: GazettePostRepository? get() = null
    val tripRepository: TripRepository?

    /** « Le mot de l'étape » (récit 88). */
    val tripWordRepository: TripWordRepository? get() = null

    /** The accommodations, restaurants and spots of the destinations (récit 103). */
    val tripPlaceRepository: TripPlaceRepository? get() = null

    /** The destinations added by hand to « Carnet de baroudeur » (récit 107). */
    val travelPlaceRepository: TravelPlaceRepository? get() = null

    /** « À savoir sur… » (récit 96): a short article about the place of a step. */
    val placeArticles: PlaceArticles? get() = null

    /** The anecdote of a destination (récit 105, règle 45): a few lines of Wikipédia. */
    val placeAnecdotes: PlaceArticles? get() = null

    /** The weather and the local time of a destination (récit 105, règle 45). */
    val placeWeather: PlaceWeather? get() = null

    /** The photo of the place of a trip (règle 12, PRODUIT-153), from Wikimedia Commons. */
    val placePhotos: PlacePhotos? get() = null

    /** « Autour de l'étape » (récit 96): restaurants and sites around the place of a step. */
    val nearbyPlaces: NearbyPlaces? get() = null

    /** The search of a place of a trip by kind (récit 103, règle 20); null in tests and previews. */
    val placeSearch: PlaceSearch? get() = null

    /** « Monnaie » (récit 105): the exchange rates from the euro, with their date. */
    val exchangeRates: ExchangeRates? get() = null

    /** « Documents » (récit 105, règle 41): tickets, bookings and papers, for those who go. Null in « Voir comme ». */
    val tripDocumentRepository: TripDocumentRepository? get() = null

    /** Notes vocales (récit 104, règle 35), recorded during the trip. Null in « Voir comme ». */
    val tripVoiceNoteRepository: TripVoiceNoteRepository? get() = null

    /** Films de la journée (récit 108, PRD 156), published for the followers. Null in « Voir comme ». */
    val tripFilmRepository: TripFilmRepository? get() = null

    /** La story du jour (récit 142), one a day for the whole trip. Null in « Voir comme ». */
    val tripStoryRepository: TripStoryRepository? get() = null

    /** Le film du voyage (récit 142, fin de voyage), published by its creator. Null in « Voir comme ». */
    val tripEndFilmRepository: TripEndFilmRepository? get() = null
    val expenseRepository: ExpenseRepository?
    val recipeRepository: RecipeRepository?
    val capsuleRepository: CapsuleRepository?
    val goodNewsRepository: GoodNewsRepository?
    val genealogyRepository: GenealogyRepository?

    /** « Qui est-ce ? » (récit 43). */
    val whoIsItRepository: WhoIsItRepository? get() = null
    val souvenirRepository: SouvenirRepository?
    val birthdayCardRepository: BirthdayCardRepository?
    /** « On y va ensemble » (récit 52). */
    val carpoolRepository: CarpoolRepository? get() = null

    /** « Me le rappeler » (récit 56): private, so « Voir comme » keeps it null. */
    val eventReminderRepository: EventReminderRepository? get() = null

    /** « Mes notes » (récit 114): private, so « Voir comme » keeps it null. */
    val memberNoteRepository: MemberNoteRepository? get() = null

    /** « Événements qui reviennent » (récit 54). */
    val eventSeriesRepository: EventSeriesRepository? get() = null

    /** Récit 49; null in « Voir comme », where nobody else's secret link shows. */
    val calendarFeedRepository: CalendarFeedRepository? get() = null
    /** « Où est … » (récit 135): the calendar of custody and the choice of the day. */
    val custodyRepository: CustodyRepository? get() = null
    val treeRepository: TreeRepository?

    /** Les défis du mois (récit 35 ter): the list of Administration. */
    val defiRepository: DefiRepository? get() = null

    /** « L'image du jour » et « Ce jour-là » (récit 139): read only, written by the server. */
    val thisDayRepository: ThisDayRepository? get() = null
    val photoStorage: PhotoStorage?
    val photoUploader: PhotoUploader?

    /** Another member signs in on this phone: their predecessor's photo links and caches go. */
    val localTraces: LocalTraces? get() = null

    /** The creations sent without network, checked after sign-in (note C de #331). */
    val sendJournal: SendJournal? get() = null
    val albumPhotoRepository: AlbumPhotoRepository?

    /** Albums v2 (récit 130): the albums and the photos the server indexes, read only. */
    val albumIndexRepository: AlbumIndexRepository? get() = null
    val filmMaker: PhotoFilmMaker
    val appConfigRepository: AppConfigRepository?
    val giftRepository: GiftRepository?
    val notebookRepository: NotebookRepository?
    val usageRepository: UsageRepository?
    val usageTracker: UsageTracker?
    val consumptionRepository: ConsumptionRepository?
    val pollRepository: PollRepository?
    val feedbackRepository: FeedbackRepository?

    /** « Plantages » (récit 6 sexies, rév. 220). Null in the fakes of the tests. */
    val crashRepository: CrashRepository? get() = null

    /** « Envoyer une notification » (récit 69). Null in the fakes of the tests. */
    val announcementRepository: AnnouncementRepository? get() = null
    val joinMeRepository: JoinMeRepository?
    val placeLocator: AndroidPlaceLocator
    val exportRepository: ExportRepository?
    val notificationRepository: NotificationRepository?
    val googleCredentialProvider: GoogleCredentialProvider?
}

/** The real container, on Firebase. */
class FirebaseAppContainer(context: Context) : AppContainer {

    private val appContext: Context = context.applicationContext

    private val firebaseReady: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    private val firestore: FirebaseFirestore? by lazy {
        if (!firebaseReady) return@lazy null
        FirebaseFirestore.getInstance().apply {
            // Keeps the planning readable offline and queues writes until the network is back.
            firestoreSettings = firestoreSettings { setLocalCacheSettings(persistentCacheSettings {}) }
            // A shared phone: another member signed in since the last start. Their cache goes before
            // anything is read (Firestore runs it first). If it fails, the next start tries again.
            if (firestoreCacheReset.pending()) clearPersistence().addOnSuccessListener { firestoreCacheReset.done() }
        }
    }

    private val firestoreCacheReset: FirestoreCacheReset by lazy {
        FirestoreCacheReset(appContext.getSharedPreferences("local-traces", Context.MODE_PRIVATE))
    }

    override val authRepository: AuthRepository? by lazy {
        if (firebaseReady) FirebaseAuthRepository(FirebaseAuth.getInstance()) else null
    }

    override val memberRepository: MemberRepository? by lazy { firestore?.let { FirestoreMemberRepository(it) } }

    /** Reads the preview of a link shared to « Mes envies » (récit 8 bis), from the phone. */
    override val linkPreviewRepository: LinkPreviewRepository by lazy { HttpLinkPreviewRepository() }

    override val memberPhotoRepository: MemberPhotoRepository? by lazy { firestore?.let { FirestoreMemberPhotoRepository(it) } }

    override val memberCardRepository: MemberCardRepository? by lazy { firestore?.let { FirestoreMemberCardRepository(it) } }

    override val eventRepository: EventRepository? by lazy { firestore?.let { FirestoreEventRepository(it) } }

    override val rsvpRepository: RsvpRepository? by lazy { firestore?.let { FirestoreRsvpRepository(it) } }

    /** « Qui apporte quoi » of an event (PRD, récit 4 bis). */
    override val bringRepository: BringRepository? by lazy { firestore?.let { FirestoreBringRepository(it) } }
    override val packingRepository: PackingRepository? by lazy { firestore?.let { FirestorePackingRepository(it) } }
    override val surpriseRepository: SurpriseRepository? by lazy { firestore?.let { FirestoreSurpriseRepository(it) } }

    /** The comments of an event (PRD, récit 28). */
    override val eventCommentRepository: EventCommentRepository? by lazy { firestore?.let { FirestoreEventCommentRepository(it) } }
    override val goodNewsCommentRepository: EventCommentRepository? by lazy {
        firestore?.let { FirestoreEventCommentRepository(it, parent = "goodNews", expires = false) }
    }
    override val gazetteThreadRepository: GazetteThreadRepository? by lazy { firestore?.let { FirestoreGazetteThreadRepository(it) } }
    override val gazetteCommentRepository: EventCommentRepository? by lazy {
        firestore?.let { FirestoreEventCommentRepository(it, parent = "gazetteThreads", expires = false, mutes = false) }
    }
    override val gazettePostRepository: GazettePostRepository? by lazy { firestore?.let { FirestoreGazettePostRepository(it) } }

    override val tripRepository: TripRepository? by lazy { firestore?.let { FirestoreTripRepository(it) } }
    override val tripWordRepository: TripWordRepository? by lazy { firestore?.let { FirestoreTripWordRepository(it) } }
    override val tripPlaceRepository: TripPlaceRepository? by lazy { firestore?.let { FirestoreTripPlaceRepository(it) } }
    override val travelPlaceRepository: TravelPlaceRepository? by lazy { firestore?.let { FirestoreTravelPlaceRepository(it) } }

    /** The accounts of a trip (récit 16 bis). */
    override val expenseRepository: ExpenseRepository? by lazy { firestore?.let { FirestoreExpenseRepository(it) } }

    /** The recipe book (récit 38). */
    override val recipeRepository: RecipeRepository? by lazy { firestore?.let { FirestoreRecipeRepository(it) } }

    /** The time capsules (récit 39). */
    override val capsuleRepository: CapsuleRepository? by lazy { firestore?.let { FirestoreCapsuleRepository(it) } }

    override val goodNewsRepository: GoodNewsRepository? by lazy { firestore?.let { FirestoreGoodNewsRepository(it, sendJournal) } }

    /** L'arbre généalogique (récit 40). */
    override val genealogyRepository: GenealogyRepository? by lazy { firestore?.let { FirestoreGenealogyRepository(it) } }

    override val whoIsItRepository: WhoIsItRepository? by lazy { firestore?.let { FirestoreWhoIsItRepository(it) } }

    override val souvenirRepository: SouvenirRepository? by lazy { firestore?.let { FirestoreSouvenirRepository(it) } }
    override val birthdayCardRepository: BirthdayCardRepository? by lazy { firestore?.let { FirestoreBirthdayCardRepository(it) } }
    override val calendarFeedRepository: CalendarFeedRepository? by lazy { firestore?.let { FirestoreCalendarFeedRepository(it) } }
    override val custodyRepository: CustodyRepository? by lazy { firestore?.let { FirestoreCustodyRepository(it) } }
    override val carpoolRepository: CarpoolRepository? by lazy { firestore?.let { FirestoreCarpoolRepository(it) } }
    override val eventReminderRepository: EventReminderRepository? by lazy { firestore?.let { FirestoreEventReminderRepository(it) } }
    override val memberNoteRepository: MemberNoteRepository? by lazy { firestore?.let { FirestoreMemberNoteRepository(it) } }
    override val eventSeriesRepository: EventSeriesRepository? by lazy { firestore?.let { FirestoreEventSeriesRepository(it) } }
    override val treeRepository: TreeRepository? by lazy { firestore?.let { FirestoreTreeRepository(it) } }
    override val defiRepository: DefiRepository? by lazy { firestore?.let { FirestoreDefiRepository(it) } }
    override val thisDayRepository: ThisDayRepository? by lazy { firestore?.let { FirestoreThisDayRepository(it) } }

    /** Photos of the good news and the trips, in Cloud Storage (firebase/storage.rules). */
    override val photoStorage: PhotoStorage? by lazy {
        if (firebaseReady) {
            FirebasePhotoStorage(FirebaseStorage.getInstance(), photoLinks, CoilSentPhotoCache(appContext))
        } else {
            null
        }
    }

    override val tripDocumentRepository: TripDocumentRepository? by lazy {
        firestore?.let { FirestoreTripDocumentRepository(it, FirebaseStorage.getInstance()) }
    }

    override val tripVoiceNoteRepository: TripVoiceNoteRepository? by lazy {
        firestore?.let { FirestoreTripVoiceNoteRepository(it, FirebaseStorage.getInstance()) }
    }

    override val tripFilmRepository: TripFilmRepository? by lazy {
        firestore?.let { FirestoreTripFilmRepository(it, FirebaseStorage.getInstance()) }
    }

    override val tripStoryRepository: TripStoryRepository? by lazy {
        firestore?.let { FirestoreTripStoryRepository(it) }
    }

    override val tripEndFilmRepository: TripEndFilmRepository? by lazy {
        firestore?.let { FirestoreTripEndFilmRepository(it, FirebaseStorage.getInstance()) }
    }

    private val photoLinks: PhotoLinks by lazy {
        PhotoLinks(PreferencesLinks(appContext.getSharedPreferences("photo-links", Context.MODE_PRIVATE)))
    }

    override val sendJournal: SendJournal? by lazy {
        firestore?.let { db ->
            SendJournal(PreferencesSendStore(appContext.getSharedPreferences("send-journal", Context.MODE_PRIVATE))) { paths ->
                missingOnServer(db, paths)
            }
        }
    }

    override val localTraces: LocalTraces by lazy {
        LocalTraces(PreferencesTraceOwner(appContext.getSharedPreferences("local-traces", Context.MODE_PRIVATE))) {
            photoLinks.forgetAll()
            val images = appContext.imageLoader
            images.memoryCache?.clear()
            @OptIn(ExperimentalCoilApi::class)
            images.diskCache?.clear()
            // The last PDF shared (recipe book, photo book…) and the photos of a book.
            File(appContext.cacheDir, "shares").deleteRecursively()
            File(appContext.cacheDir, "photo-book").deleteRecursively()
            // The videos seen by the member before (lot « appli plus rapide »).
            VideoCache.clear(appContext)
            // The documents of the member before: at the next start of the app (note C de #306).
            firestoreCacheReset.ask()
        }
    }

    override val photoUploader: PhotoUploader? by lazy {
        photoStorage?.let { storage ->
            StoragePhotoUploader(PhotoEncoder(appContext), storage) { source ->
                // The picture taken with the camera, full size, is no use once sent (lot « appli plus rapide »).
                CacheSweep.forgetTakenPhoto(source, appContext.packageName, File(appContext.cacheDir, "photos"))
            }
        }
    }

    /** The photo records of the albums: the trips, and later the events. */
    override val albumPhotoRepository: AlbumPhotoRepository? by lazy { firestore?.let { FirestoreAlbumPhotoRepository(it) } }
    override val albumIndexRepository: AlbumIndexRepository? by lazy { firestore?.let { FirestoreAlbumIndexRepository(it) } }

    /** The films of the albums (récit 16), made on the phone with Media3. */
    override val filmMaker: PhotoFilmMaker by lazy { Media3PhotoFilmMaker(appContext) }

    override val appConfigRepository: AppConfigRepository? by lazy { firestore?.let { FirestoreAppConfigRepository(it) } }

    override val giftRepository: GiftRepository? by lazy { firestore?.let { FirestoreGiftRepository(it) } }
    override val notebookRepository: NotebookRepository? by lazy { firestore?.let { FirestoreNotebookRepository(it) } }

    /** Time spent in the app (PRD, récit 1 nonies). */
    override val usageRepository: UsageRepository? by lazy { firestore?.let { FirestoreUsageRepository(it) } }

    /** One counter for the whole app, so a rotation is not a new opening. */
    override val usageTracker: UsageTracker? by lazy { usageRepository?.let { UsageTracker(appContext, it) } }

    /** The daily use of the database, for the admin principal (PRD, récit 1 sexies). */
    override val consumptionRepository: ConsumptionRepository? by lazy { firestore?.let { FirestoreConsumptionRepository(it) } }

    /** Sondages (PRD, récits 2 bis et 2 ter). */
    override val pollRepository: PollRepository? by lazy { firestore?.let { FirestorePollRepository(it) } }

    /** « Une idée ? Un souci ? » (PRD, récit 6 sexies). */
    override val feedbackRepository: FeedbackRepository? by lazy { firestore?.let { FirestoreFeedbackRepository(it, photoStorage) } }
    override val crashRepository: CrashRepository? by lazy { firestore?.let { FirestoreCrashRepository(it) } }

    /** Annonces de l'admin (PRD, récit 69). */
    override val announcementRepository: AnnouncementRepository? by lazy { firestore?.let { FirestoreAnnouncementRepository(it) } }

    /** « Rejoignez-moi » (PRD, récit 33). */
    override val joinMeRepository: JoinMeRepository? by lazy { firestore?.let { FirestoreJoinMeRepository(it) } }

    /** The position of the moment and the geocoder of the phone, for every place (récit 33). */
    override val placeLocator: AndroidPlaceLocator by lazy { AndroidPlaceLocator(appContext) }
    override val placeArticles: PlaceArticles? by lazy { WikimediaPlaceArticles() }
    override val placeAnecdotes: PlaceArticles? by lazy { WikimediaPlaceArticles(WIKIPEDIA_HOST) }
    override val placeWeather: PlaceWeather? by lazy { OpenMeteoWeather() }
    override val placePhotos: PlacePhotos? by lazy {
        WikimediaPlacePhotos(
            onRefused = { fr.familia.app.core.place.PhotoFailureLog.record(appContext, it) },
            // Retour du 03/12: the photos found stay on the phone, a trip opened again shows them at once.
            store = fr.familia.app.core.place.PreferencesPlacePhotoStore(appContext.getSharedPreferences("place-photos", Context.MODE_PRIVATE)),
        )
    }
    override val nearbyPlaces: NearbyPlaces? by lazy { OverpassNearbyPlaces() }
    override val placeSearch: PlaceSearch? by lazy { OverpassPlaceSearch() }
    override val exchangeRates: ExchangeRates? by lazy { OpenExchangeRates(appContext.getSharedPreferences("exchange-rates", Context.MODE_PRIVATE)) }

    override val exportRepository: ExportRepository? by lazy { firestore?.let { FirestoreExportRepository(it) } }

    override val notificationRepository: NotificationRepository? by lazy {
        firestore?.let { FirestoreNotificationRepository(it, FirebaseMessaging.getInstance()) }
    }

    /** The web client id is generated from google-services.json by the Google services plugin. */
    override val googleCredentialProvider: GoogleCredentialProvider? by lazy {
        @Suppress("DiscouragedApi") // The resource only exists once google-services.json is added.
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (firebaseReady && resId != 0) GoogleCredentialProvider(context.getString(resId)) else null
    }
}
